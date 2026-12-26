package com.liulichaoxi.earthscore.logging;

import com.liulichaoxi.earthscore.drilling.Borehole;
import com.liulichaoxi.earthscore.geology.GeologySavedData;
import com.liulichaoxi.earthscore.machine.MachineBlockEntity;
import com.liulichaoxi.earthscore.machine.MachineKind;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import java.util.*;
import java.util.function.*;

/**
 * Server acquisition controller for a real logger with standard machine supplies and persistent identity.
 * Only identities and selection are saved in the host; the unique paid ledger lives in WellLogSavedData.
 * Slots: 0 probe, 1 paper, 2-5 report outputs. Call tick() on the server; it never catches up offline work.
 */
public final class WellLoggingRuntime {
    public static final int START_CANCEL=60,SELECT_WELL=61,SELECT_TARGET=62,PRINT=63;
    public static final String REPORT_TAG="earths_core_well_log_report";
    public enum Status { IDLE,ACQUIRING,COMPLETE,PRINTED,CANCELLED,NO_OPERATOR,SURFACE_ONLY,
        UNLOADED,FOUNDATION,NO_WELL,WELL_CHANGED,WELL_BUSY,WELL_UNSAFE,TARGET,NO_PROBE,
        TOOL_CHANGED,NO_POWER,NO_WATER,LOCKED,CAPACITY,DISABLED,VERSION,NO_PAPER,OUTPUT_FULL,INVALID_RECORD }
    public record WellTarget(UUID id,BlockPos pos,int drilledDepth){
        public WellTarget{Objects.requireNonNull(id);pos=Objects.requireNonNull(pos).immutable();}
    }
    private final MachineBlockEntity host;
    private final Supplier<? extends Item> reportItem;
    private UUID device=UUID.randomUUID(),run,selectedWell;
    private BlockPos selectedPos;
    private int targetDepth=WellLogRun.DEFAULT_TARGET;
    private Status status=Status.IDLE;
    private long lastToggleAt=Long.MIN_VALUE;

    public WellLoggingRuntime(MachineBlockEntity host,Supplier<? extends Item> reportItem){this.host=Objects.requireNonNull(host);this.reportItem=Objects.requireNonNull(reportItem);}
    public WellLoggingRuntime(MachineBlockEntity host,Item reportItem){this(host,()->reportItem);}
    public UUID deviceId(){return device;}
    public Optional<UUID> runId(){return Optional.ofNullable(run);}
    public Optional<UUID> selectedWellId(){return Optional.ofNullable(selectedWell);}
    public Optional<BlockPos> selectedWellPos(){return Optional.ofNullable(selectedPos);}
    public int targetDepth(){return targetDepth;}
    public Status status(){return status;}
    public int state(){return status.ordinal();}
    public WellLogRun current(){
        if(run==null||!(host.getLevel() instanceof ServerLevel level))return null;
        var value=WellLogSavedData.get(level).run(run).orElse(null);
        return value!=null&&value.device.equals(device)&&value.devicePos.equals(host.getBlockPos())&&value.dimension.equals(level.dimension().location())?value:null;
    }
    public boolean busy(){var value=current();return value!=null&&value.running();}
    public int progress(){var value=current();return value==null?0:value.nextPoint();}
    public int totalPoints(){var value=current();return value==null?0:value.plan().size();}
    public int nextDepth(){var value=current();return value==null?0:Math.max(0,value.nextDepth());}
    public long energyPaid(){var value=current();return value==null?0:value.energyPaid();}
    public int waterPaid(){var value=current();return value==null?0:value.waterPaid();}
    public int wearPaid(){var value=current();return value==null?0:value.wearPaid();}
    public boolean printed(){var value=current();return value!=null&&value.printedReport().isPresent();}
    private long now(){return host.serverLevel().getGameTime();}
    private void changed(){host.setChanged();}
    private boolean fail(Status reason){status=reason;changed();return false;}
    private boolean hostPresent(){
        return host.getLevel() instanceof ServerLevel level&&!host.isRemoved()&&level.isLoaded(host.getBlockPos())&&level.getBlockEntity(host.getBlockPos())==host;
    }
    private boolean permitted(Player player){
        return hostPresent()&&player instanceof ServerPlayer&&player.level()==host.getLevel()&&!player.isSpectator()&&player.isAlive()
                &&player.distanceToSqr(host.getBlockPos().getX()+.5,host.getBlockPos().getY()+.5,host.getBlockPos().getZ()+.5)<=64;
    }
    private static boolean foundation(ServerLevel level,BlockPos pos){
        var below=pos.below();return !level.isOutsideBuildHeight(below)&&level.isLoaded(below)&&level.getFluidState(below).isEmpty()
                &&level.getBlockState(below).isFaceSturdy(level,below,Direction.UP);
    }
    private boolean surface(){return host.getLevel() instanceof ServerLevel level&&level.dimension().equals(Level.OVERWORLD);}
    private boolean close(BlockPos pos){return host.getBlockPos().distSqr(pos)<=16;}
    /** Bounded real-world search; absent chunks and absent geology records are never created by selection. */
    public List<WellTarget> candidates(){
        if(!hostPresent()||!surface())return List.of();var level=host.serverLevel();var geology=GeologySavedData.get(level);var choices=new ArrayList<WellTarget>();
        for(var cursor:BlockPos.betweenClosed(host.getBlockPos().offset(-4,-4,-4),host.getBlockPos().offset(4,4,4))){
            if(cursor.equals(host.getBlockPos())||!close(cursor)||level.isOutsideBuildHeight(cursor)||!level.getWorldBorder().isWithinBounds(cursor)||!level.isLoaded(cursor))continue;
            if(!(level.getBlockEntity(cursor) instanceof MachineBlockEntity head)||!head.kind().wellhead())continue;
            var well=geology.existingWell(cursor.getX(),cursor.getZ()).orElse(null);
            if(well!=null&&Double.isFinite(well.depth)&&well.depth>=WellLogRun.MIN_TARGET)choices.add(new WellTarget(well.id,cursor,(int)Math.min(WellLogRun.MAX_TARGET,Math.floor(well.depth))));
        }
        choices.sort(Comparator.comparingLong((WellTarget value)->(long)value.pos().distSqr(host.getBlockPos())).thenComparing(WellTarget::id));return List.copyOf(choices);
    }
    public WellTarget selected(){
        if(selectedWell==null||selectedPos==null||!hostPresent()||!surface()||!close(selectedPos))return null;
        var level=host.serverLevel();if(level.isOutsideBuildHeight(selectedPos)||!level.getWorldBorder().isWithinBounds(selectedPos)||!level.isLoaded(selectedPos))return null;
        if(!(level.getBlockEntity(selectedPos) instanceof MachineBlockEntity head)||!head.kind().wellhead())return null;
        var value=GeologySavedData.get(level).existingWell(selectedPos.getX(),selectedPos.getZ()).orElse(null);
        return value!=null&&value.id.equals(selectedWell)&&Double.isFinite(value.depth)&&value.depth>=WellLogRun.MIN_TARGET?new WellTarget(value.id,selectedPos,(int)Math.min(WellLogRun.MAX_TARGET,Math.floor(value.depth))):null;
    }
    private Borehole well(BlockPos pos,UUID id,int depth){
        var level=host.serverLevel();
        if(!hostPresent()||!level.isLoaded(pos)){fail(Status.UNLOADED);return null;}
        if(!close(pos)||level.isOutsideBuildHeight(pos)||!level.getWorldBorder().isWithinBounds(pos)){fail(Status.TARGET);return null;}
        if(!(level.getBlockEntity(pos) instanceof MachineBlockEntity head)||!head.kind().wellhead()){fail(Status.NO_WELL);return null;}
        var value=GeologySavedData.get(level).existingWell(pos.getX(),pos.getZ()).orElse(null);
        if(value==null||!value.id.equals(id)){fail(Status.WELL_CHANGED);return null;}
        if(value.active){fail(Status.WELL_BUSY);return null;}
        if(value.sealed||value.status.failed()||!Double.isFinite(value.integrity)||value.integrity<50||!Double.isFinite(value.casingDepth)){fail(Status.WELL_UNSAFE);return null;}
        if(!Double.isFinite(value.depth)||depth<WellLogRun.MIN_TARGET||depth>WellLogRun.MAX_TARGET||value.depth<depth){fail(Status.TARGET);return null;}
        return value;
    }
    private boolean setup(){
        if(!hostPresent())return fail(Status.UNLOADED);if(!surface())return fail(Status.SURFACE_ONLY);
        if(!host.enabled())return fail(Status.DISABLED);if(!foundation(host.serverLevel(),host.getBlockPos()))return fail(Status.FOUNDATION);return true;
    }
    private boolean waterReady(){
        var water=host.tank.drain(new FluidStack(Fluids.WATER,WellLogRun.POINT_WATER),FluidAction.SIMULATE);
        return water.getAmount()==WellLogRun.POINT_WATER&&FluidStack.isSameFluidSameComponents(water,new FluidStack(Fluids.WATER,WellLogRun.POINT_WATER));
    }
    private boolean supplies(int power){
        if(!LoggingProbeItem.usable(host.inventory.getStackInSlot(0)))return fail(Status.NO_PROBE);
        if(host.energy.getEnergyStored()<power)return fail(Status.NO_POWER);if(!waterReady())return fail(Status.NO_WATER);return true;
    }
    private static boolean capacity(WellLogSavedData data,WellLogRun candidate){
        var unique=new HashSet<UUID>();for(var old:data.forWell(candidate.well))for(var point:old.points())unique.add(point.id());
        for(int depth:candidate.plan())unique.add(WellLogPoint.stableId(candidate.well,candidate.dimension,depth,candidate.generationVersion,candidate.deepCrustVersion,candidate.measurementVersion));
        return unique.size()<=WellLogRun.MAX_POINTS;
    }
    private boolean start(Player player){
        if(!setup())return false;var old=current();if(old!=null&&old.state()==WellLogRun.State.COMPLETE&&old.printedReport().isEmpty())return fail(Status.COMPLETE);
        if(selectedWell==null||selectedPos==null)return fail(Status.NO_WELL);var well=well(selectedPos,selectedWell,targetDepth);if(well==null)return false;
        int startup=MachineBlockEntity.powerCost(WellLogRun.START_FE),step=MachineBlockEntity.powerCost(WellLogRun.POINT_FE);
        if(!supplies(startup+step))return false;var probe=host.inventory.getStackInSlot(0);var tool=LoggingProbeItem.identity(probe).orElseGet(UUID::randomUUID);
        var level=host.serverLevel();var geology=GeologySavedData.get(level);var data=WellLogSavedData.get(level);
        reconcileLoadedDevices(level);
        if(data.locked(well.id))return fail(Status.LOCKED);
        var candidate=WellLogRun.started(well.id,device,player.getUUID(),tool,level.dimension().location(),selectedPos,host.getBlockPos(),geology.generationVersion(),geology.deepCrustVersion(),targetDepth,(int)Math.floor(well.depth),startup,step,now());
        if(!data.canAdd(candidate)||!capacity(data,candidate))return fail(Status.CAPACITY);
        // No callbacks or other thread intervene between the joint preflight and this transaction.
        if(!data.addStarted(candidate))return fail(Status.CAPACITY);
        LoggingProbeItem.identify(probe,tool);host.energy.consume(startup);run=candidate.id;status=Status.ACQUIRING;changed();return true;
    }
    public boolean cancel(){
        if(!hostPresent())return fail(Status.UNLOADED);if(!host.serverLevel().getServer().isSameThread())return false;var value=current();if(value==null||!WellLogSavedData.get(host.serverLevel()).cancel(value.id,device))return false;
        status=Status.CANCELLED;changed();return true;
    }
    public boolean button(Player player,int action){
        if(!(host.getLevel() instanceof ServerLevel level)||!level.getServer().isSameThread())return false;
        if(!permitted(player))return fail(Status.NO_OPERATOR);
        if(action==START_CANCEL){if(lastToggleAt==now())return false;lastToggleAt=now();return busy()?cancel():start(player);}
        if(action==PRINT)return print();
        if(action!=SELECT_WELL&&action!=SELECT_TARGET)return false;if(busy())return fail(Status.WELL_BUSY);
        if(!setup())return false;
        if(action==SELECT_WELL){
            var choices=candidates();if(choices.isEmpty())return fail(Status.NO_WELL);int index=-1;for(int i=0;i<choices.size();i++)if(choices.get(i).id().equals(selectedWell)&&choices.get(i).pos().equals(selectedPos)){index=i;break;}
            var next=choices.get((index+1)%choices.size());selectedWell=next.id();selectedPos=next.pos();targetDepth=Math.min(WellLogRun.DEFAULT_TARGET,next.drilledDepth());
        }else{
            var selected=selected();if(selected==null)return fail(Status.NO_WELL);int limit=selected.drilledDepth();
            int first=Math.min(WellLogRun.DEFAULT_TARGET,limit);
            targetDepth=targetDepth>=limit?(limit<WellLogRun.DEFAULT_TARGET?WellLogRun.MIN_TARGET:first):Math.min(limit,(Math.floorDiv(targetDepth,1000)+1)*1000);
        }
        status=Status.IDLE;changed();return true;
    }
    /** At most one real paid reading per 20 ticks, irrespective of missed ticks or repeated callers. */
    public void tick(){
        if(!hostPresent()||!host.serverLevel().getServer().isSameThread())return;var value=current();
        reconcileLoadedDevices(host.serverLevel());
        if(value==null){if(run!=null)fail(Status.INVALID_RECORD);return;}
        if(!value.running())return;
        if(!setup()){pause(value);return;}
        if(!Objects.equals(selectedWell,value.well)||!Objects.equals(selectedPos,value.wellPos)){fail(Status.WELL_CHANGED);pause(value);return;}
        var well=well(value.wellPos,value.well,value.targetDepth);if(well==null){pause(value);return;}
        var tool=host.inventory.getStackInSlot(0);if(!LoggingProbeItem.identity(tool).filter(value.tool::equals).isPresent()){fail(Status.TOOL_CHANGED);pause(value);return;}
        var geology=GeologySavedData.get(host.serverLevel());
        if(geology.generationVersion()!=value.generationVersion||geology.deepCrustVersion()!=value.deepCrustVersion){fail(Status.VERSION);pause(value);return;}
        if(!supplies(value.pointEnergy)){pause(value);return;}
        long now=now();if(!value.due(now))return;var data=WellLogSavedData.get(host.serverLevel());if(!capacity(data,value)){fail(Status.CAPACITY);pause(value);return;}
        WellLogPoint point;
        try{point=WellLogMeasurement.acquire(host.serverLevel().getSeed(),value,geology.column(host.serverLevel().getSeed(),value.wellPos.getX(),value.wellPos.getZ()),(int)Math.floor(well.casingDepth),(int)Math.clamp(well.integrity,0,100),now);}
        catch(IllegalArgumentException invalid){fail(Status.INVALID_RECORD);pause(value);return;}
        if(!value.accepts(point,now)){fail(Status.INVALID_RECORD);pause(value);return;}
        host.energy.consume(value.pointEnergy);host.tank.drain(new FluidStack(Fluids.WATER,WellLogRun.POINT_WATER),FluidAction.EXECUTE);LoggingProbeItem.wear(tool);if(tool.isEmpty())host.inventory.setStackInSlot(0,ItemStack.EMPTY);
        if(!value.recordPaidPoint(point,now,value.pointEnergy,WellLogRun.POINT_WATER,WellLogRun.POINT_WEAR))throw new IllegalStateException("Preflighted logging point changed during its server transaction");
        data.setDirty();host.recordGeneration(1);status=value.state()==WellLogRun.State.COMPLETE?Status.COMPLETE:Status.ACQUIRING;changed();
    }
    private void pause(WellLogRun value){value.pause();WellLogSavedData.get(host.serverLevel()).setDirty();changed();}
    private boolean print(){
        if(!hostPresent())return fail(Status.UNLOADED);var value=current();if(value==null||value.state()!=WellLogRun.State.COMPLETE)return fail(Status.INVALID_RECORD);
        if(value.printedReport().isPresent())return fail(Status.PRINTED);
        if(!host.inventory.getStackInSlot(1).is(Items.PAPER))return fail(Status.NO_PAPER);int fee=MachineBlockEntity.powerCost(WellLogRun.PRINT_FE);
        if(host.energy.getEnergyStored()<fee)return fail(Status.NO_POWER);var item=reportItem.get();if(item==null||item==Items.AIR)return fail(Status.INVALID_RECORD);
        UUID result=UUID.randomUUID();var report=new ItemStack(item);var reference=new CompoundTag();reference.putInt("schemaVersion",WellLogRun.SCHEMA);reference.putUUID("run",value.id);reference.putUUID("result",result);reference.putUUID("well",value.well);reference.putString("dimension",value.dimension.toString());
        var root=new CompoundTag();root.put(REPORT_TAG,reference);report.set(DataComponents.CUSTOM_DATA,CustomData.of(root));
        if(!host.canAcceptOutputs(report))return fail(Status.OUTPUT_FULL);
        if(!value.markPrinted(result,fee))return fail(Status.INVALID_RECORD);
        host.energy.consume(fee);host.inventory.extractItem(1,1,false);host.addOutput(report);WellLogSavedData.get(host.serverLevel()).setDirty();status=Status.PRINTED;changed();return true;
    }
    /** Actual block destruction only, never chunk unload/setRemoved: acquired points remain saved. */
    public void removed(){if(host.getLevel() instanceof ServerLevel level&&run!=null&&level.getServer().isSameThread())if(WellLogSavedData.get(level).cancel(run,device)){status=Status.CANCELLED;changed();}}
    /**
     * Integration must supply the actual loaded runtime device UUID, or null only for a proven non-logger.
     * Call on the server before lock checks. Unknown/unloaded positions never count as destroyed devices.
     */
    public static int reconcileLoadedDevices(ServerLevel level,Function<MachineBlockEntity,UUID> identityLookup){
        Objects.requireNonNull(identityLookup);if(!level.getServer().isSameThread())return 0;int cancelled=0;var data=WellLogSavedData.get(level);
        for(var value:data.runs()){
            if(!value.running()||!value.dimension.equals(level.dimension().location())||!level.isLoaded(value.devicePos))continue;
            var block=level.getBlockEntity(value.devicePos);UUID actual=block instanceof MachineBlockEntity machine?identityLookup.apply(machine):null;
            if(!value.device.equals(actual)&&data.cancel(value.id,value.device))cancelled++;
        }
        return cancelled;
    }
    public static int reconcileLoadedDevices(ServerLevel level){return reconcileLoadedDevices(level,machine->machine.kind()==MachineKind.WELL_LOGGER?machine.logger.deviceId():null);}
    /** The report component is only a reference. Every use must call this server-backed resolver. */
    public static Optional<WellLogRun> resolveReport(ServerLevel level,ItemStack report){
        if(!(report.getItem() instanceof WellLogReportItem))return Optional.empty();
        var tag=report.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getCompound(REPORT_TAG);
        if(tag.getInt("schemaVersion")!=WellLogRun.SCHEMA||!tag.hasUUID("run")||!tag.hasUUID("result")||!tag.hasUUID("well")||!tag.getString("dimension").equals(level.dimension().location().toString()))return Optional.empty();
        return WellLogSavedData.get(level).run(tag.getUUID("run")).filter(value->value.state()==WellLogRun.State.COMPLETE&&value.well.equals(tag.getUUID("well"))&&value.printedReport().filter(tag.getUUID("result")::equals).isPresent());
    }
    public CompoundTag save(){
        var tag=new CompoundTag();tag.putUUID("device",device);if(run!=null)tag.putUUID("run",run);if(selectedWell!=null&&selectedPos!=null){tag.putUUID("selectedWell",selectedWell);tag.putLong("selectedPos",selectedPos.asLong());}tag.putInt("targetDepth",targetDepth);tag.putString("status",status.name());return tag;
    }
    public void load(CompoundTag tag){
        if(tag.hasUUID("device"))device=tag.getUUID("device");run=tag.hasUUID("run")?tag.getUUID("run"):null;
        selectedWell=tag.hasUUID("selectedWell")&&tag.contains("selectedPos")?tag.getUUID("selectedWell"):null;selectedPos=selectedWell==null?null:BlockPos.of(tag.getLong("selectedPos"));
        targetDepth=tag.contains("targetDepth",net.minecraft.nbt.Tag.TAG_INT)?Math.clamp(tag.getInt("targetDepth"),WellLogRun.MIN_TARGET,WellLogRun.MAX_TARGET):WellLogRun.DEFAULT_TARGET;lastToggleAt=Long.MIN_VALUE;try{status=Status.valueOf(tag.getString("status"));}catch(IllegalArgumentException ignored){status=Status.IDLE;}
    }
}
