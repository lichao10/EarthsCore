package com.liulichaoxi.earthscore.energy;

import com.liulichaoxi.earthscore.Config;
import com.liulichaoxi.earthscore.drilling.*;
import com.liulichaoxi.earthscore.geology.*;
import com.liulichaoxi.earthscore.logging.*;
import com.liulichaoxi.earthscore.machine.*;
import com.liulichaoxi.earthscore.registry.ModContent;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import java.util.*;

/** Player work embedded in the original geology SavedData: water, heat and the field revision share one save transaction. */
public final class ThermalFieldLedger {
    public static final int SCHEMA=1,MAX_FIELDS=4096,MAX_WELLS=64,COMMISSION_FE=2000;
    public enum Result {LEGACY,COMMISSIONED,ALREADY_COMMISSIONED,PRODUCING,INJECTING,STIMULATED,WAITING,
        UNSUPPORTED,INVALID_WELL,UNSAFE,UNSURVEYED,ANALYSIS_REQUIRED,LOG_REQUIRED,BINDER_REQUIRED,
        POWER_REQUIRED,WATER_REQUIRED,OUTPUT_FULL,MATERIAL_REQUIRED,CAPACITY,HEAT_DEPLETED,BUDGET_MISMATCH,CONFIG_CONFLICT}
    public record Snapshot(int temperatureDeciC,int heatPerMb,int connectivityPpm,int flowLimit,long producedWater,
                           long acceptedWater,long lostWater,long deliveredHeat,long paidFE,long operations,UUID originalWell){}
    private static final class Field {
        final CompoundTag original;
        final String source;
        final UUID originalWell,operator;
        final int x,z,depth,generation,deep;
        final ThermalReservoirState state;
        final Map<UUID,Long> lastActions=new LinkedHashMap<>();
        final Map<UUID,CompoundTag> originalActions=new HashMap<>();
        long paidFE,commissionFE,operations;
        Field(String source,MachineBlockEntity head,ServerPlayer actor,ThermalReservoirState state){
            original=new CompoundTag();this.source=source;originalWell=head.well().id;operator=actor.getUUID();x=head.getBlockPos().getX();z=head.getBlockPos().getZ();depth=(int)head.well().depth;
            generation=head.data().generationVersion();deep=head.data().deepCrustVersion();this.state=state;paidFE=commissionFE=MachineBlockEntity.powerCost(COMMISSION_FE);
            lastActions.put(originalWell,head.serverLevel().getGameTime());
        }
        Field(CompoundTag t){
            original=t.copy();for(String key:List.of("x","z","depth","generationVersion","deepCrustVersion"))if(!t.contains(key,Tag.TAG_INT))throw new IllegalArgumentException("Missing field context");
            for(String key:List.of("paidFE","commissionFE","operations"))if(!t.contains(key,Tag.TAG_LONG)||t.getLong(key)<0)throw new IllegalArgumentException("Invalid field account");
            if(!t.contains("source",Tag.TAG_STRING)||!t.hasUUID("originalWell")||!t.hasUUID("operator")||!t.contains("model",Tag.TAG_COMPOUND)||!t.contains("lastActions",Tag.TAG_LIST))throw new IllegalArgumentException("Missing field identity");
            source=t.getString("source");originalWell=t.getUUID("originalWell");operator=t.getUUID("operator");x=t.getInt("x");z=t.getInt("z");depth=t.getInt("depth");generation=t.getInt("generationVersion");deep=t.getInt("deepCrustVersion");
            state=ThermalReservoirState.load(t.getCompound("model"));paidFE=t.getLong("paidFE");commissionFE=t.getLong("commissionFE");operations=t.getLong("operations");
            if(source.isBlank()||source.length()>256||!source.equals(state.source())||state.readOnly()||Math.abs((long)x)>29_999_700||Math.abs((long)z)>29_999_700
                    ||depth<1||depth>60_000||generation<1||generation>2||deep<1||deep>2||generation==1&&deep!=1||commissionFE<1||paidFE-commissionFE<operations)throw new IllegalArgumentException("Unsupported field");
            var list=(ListTag)t.get("lastActions");if(list.size()>MAX_WELLS||!list.isEmpty()&&list.getElementType()!=Tag.TAG_COMPOUND)throw new IllegalArgumentException("Invalid head account list");
            for(Tag row:list){var r=(CompoundTag)row;if(!r.hasUUID("well")||!r.contains("tick",Tag.TAG_LONG)||r.getLong("tick")<0||lastActions.putIfAbsent(r.getUUID("well"),r.getLong("tick"))!=null)throw new IllegalArgumentException("Invalid head account");originalActions.put(r.getUUID("well"),r.copy());}
            if(!lastActions.containsKey(originalWell))throw new IllegalArgumentException("Missing original well account");
        }
        CompoundTag save(){
            var t=original.copy();t.putString("source",source);t.putUUID("originalWell",originalWell);t.putUUID("operator",operator);t.putInt("x",x);t.putInt("z",z);t.putInt("depth",depth);
            t.putInt("generationVersion",generation);t.putInt("deepCrustVersion",deep);t.put("model",state.save());t.putLong("paidFE",paidFE);t.putLong("commissionFE",commissionFE);t.putLong("operations",operations);
            var rows=new ListTag();lastActions.forEach((id,tick)->{var row=originalActions.getOrDefault(id,new CompoundTag()).copy();row.putUUID("well",id);row.putLong("tick",tick);rows.add(row);});t.put("lastActions",rows);return t;
        }
    }
    private final GeologySavedData owner;
    private final Map<String,Field> fields=new LinkedHashMap<>();
    private CompoundTag original=new CompoundTag();
    private boolean readOnly;
    public ThermalFieldLedger(GeologySavedData owner){this.owner=Objects.requireNonNull(owner);}
    public boolean readOnly(){return readOnly;}
    public int size(){return fields.size();}
    public boolean persistent(){return readOnly||!original.isEmpty()||!fields.isEmpty();}
    public boolean handles(Reservoir r){return r.fluid()==FluidKind.HOT_WATER&&(readOnly||fields.containsKey(r.id()));}
    public boolean validBudget(Reservoir r){
        if(readOnly)return false;var f=fields.get(r.id());return f!=null&&f.generation==owner.generationVersion()&&f.deep==owner.deepCrustVersion()
            &&f.state.heatCapacity()==r.initialVolumeMb()*ThermalPlant.HOT_HEAT_PER_MB
            &&f.state.heatRemaining()==owner.thermalBudget(r)&&f.state.waterCapacity()-f.state.waterDeficit()==owner.remaining(r);
    }
    /** Acquired field only; never creates a model or exposes uncommissioned source potential. */
    public Optional<Snapshot> snapshot(String source){
        if(readOnly)return Optional.empty();var f=fields.get(source);if(f==null)return Optional.empty();var s=f.state;
        return Optional.of(new Snapshot(s.temperatureDeciC(),s.heatPerMb(),s.effectiveConnectivity(),s.flowLimit(),s.producedWater(),s.returnedWater(),s.lostWater(),s.deliveredHeat(),f.paidFE,f.operations,f.originalWell));
    }
    /** Reuses fields unused by wellhead menus; no unlogged or uncommissioned source truth is sent. */
    public int menuValue(MachineBlockEntity head,int index){
        if(index==110)return head.thermalResult.ordinal();
        if(!head.well().logged)return 0;var source=head.tappedReservoir().filter(r->r.fluid()==FluidKind.HOT_WATER);if(source.isEmpty())return 0;var r=source.get();
        if(index==109)return !handles(r)?0:readOnly?2:!validBudget(r)?3:Config.INFINITE_RESERVOIRS.get()?4:1;
        if(!handles(r)||!validBudget(r))return 0;var s=snapshot(r.id()).orElse(null);if(s==null)return 0;
        if(index==111)return s.temperatureDeciC();if(index==112)return s.heatPerMb();if(index==113)return s.connectivityPpm()/100;if(index==114)return s.flowLimit();
        long value=switch((index-115)/4){case 0->s.producedWater();case 1->s.acceptedWater();case 2->s.lostWater();case 3->s.deliveredHeat();case 4->s.paidFE();case 5->s.operations();default->0;};
        return index>=115&&index<=138?(int)((value>>>((index-115)%4*16))&65535):0;
    }
    private boolean actual(MachineBlockEntity head){
        if(!(head.getLevel() instanceof ServerLevel l)||!l.getServer().isSameThread())throw new IllegalStateException("Thermal transactions require the actual server thread");
        return l.dimension().equals(Level.OVERWORLD)&&head.kind().wellhead()&&!head.isRemoved()&&l.isLoaded(head.getBlockPos())&&l.getBlockEntity(head.getBlockPos())==head
            &&head.data()==owner&&owner.existingWell(head.getBlockPos().getX(),head.getBlockPos().getZ()).isPresent();
    }
    private static boolean safe(MachineBlockEntity head){
        var w=head.well();if(w.sealed||w.status.failed()||!w.logged||w.integrity<80||w.depth!=Math.rint(w.depth)||w.depth<1||w.depth>60_000||w.casingDepth<w.depth||w.sections.isEmpty()||CasingSafety.warning(w,head.column())!=null)return false;
        double covered=0;for(var segment:w.sections){if(Math.abs(segment.top()-covered)>.00001)return false;covered=segment.bottom();}if(covered<w.depth)return false;
        var level=head.serverLevel();var floor=head.getBlockPos().below();return level.isLoaded(floor)&&level.getFluidState(floor).isEmpty()&&level.getBlockState(floor).isFaceSturdy(level,floor,Direction.UP)
            &&Arrays.stream(Direction.values()).filter(d->d.getAxis().isHorizontal()).anyMatch(d->{var p=head.getBlockPos().relative(d);return level.isLoaded(p)&&level.getBlockState(p).is(ModContent.BOP.get());});
    }
    private static boolean near(Player actor,MachineBlockEntity head){return actor instanceof ServerPlayer&&actor.level()==head.getLevel()&&actor.isAlive()&&!actor.isSpectator()&&actor.distanceToSqr(head.getBlockPos().getCenter())<=64;}
    public Result commission(MachineBlockEntity head,Player actor){
        if(readOnly)return Result.UNSUPPORTED;if(!actual(head)||!near(actor,head))return Result.INVALID_WELL;if(Config.INFINITE_RESERVOIRS.get())return Result.CONFIG_CONFLICT;
        if(!safe(head)||head.well().active)return Result.UNSAFE;var found=head.tappedReservoir().filter(r->r.fluid()==FluidKind.HOT_WATER);if(found.isEmpty())return Result.INVALID_WELL;var r=found.get();
        if(fields.containsKey(r.id()))return validBudget(r)?Result.ALREADY_COMMISSIONED:Result.BUDGET_MISMATCH;if(fields.size()>=MAX_FIELDS)return Result.CAPACITY;
        var p=head.getBlockPos();var w=head.well();var level=head.serverLevel();if(owner.confidence(p.getX(),p.getZ())<42)return Result.UNSURVEYED;
        boolean analyzed=LocatedAnalysisData.get(level).forWell(level.dimension().location(),w.id).stream().anyMatch(a->a.supported()&&a.x()==p.getX()&&a.z()==p.getZ()&&a.depth()==(int)w.depth&&a.generationVersion()==owner.generationVersion()&&a.deepCrustVersion()==owner.deepCrustVersion());
        if(!analyzed)return Result.ANALYSIS_REQUIRED;
        var points=WellLogSavedData.get(level).forWell(w.id).stream().flatMap(run->run.points().stream()).filter(point->point.dimension().equals(level.dimension().location())&&point.well().equals(w.id)
            &&point.wellPos().getX()==p.getX()&&point.wellPos().getZ()==p.getZ()&&point.depth()<=w.depth&&point.generationVersion()==owner.generationVersion()&&point.deepCrustVersion()==owner.deepCrustVersion()).toList();
        var latest=points.stream().filter(point->point.depth()==(int)w.depth).max(Comparator.comparingLong(WellLogPoint::time));
        if(points.stream().map(WellLogPoint::id).distinct().count()<2||latest.isEmpty())return Result.LOG_REQUIRED;
        var binder=actor.getMainHandItem();if(!binder.is(ModContent.PROJECT_DOSSIER.get())||binder.has(DataComponents.CUSTOM_DATA))return Result.BINDER_REQUIRED;
        if(head.energy.getEnergyStored()<MachineBlockEntity.powerCost(COMMISSION_FE))return Result.POWER_REQUIRED;
        long capacity=r.initialVolumeMb(),heat=owner.thermalBudget(r),water=owner.remaining(r);ThermalReservoirState model;
        try{model=new ThermalReservoirState(r.id(),capacity,capacity*18-heat,capacity-water,(int)Math.round(latest.get().temperature()*10),(int)Math.round(owner.connectivity(r)*1_000_000),level.getGameTime());}
        catch(IllegalArgumentException invalid){return Result.UNSUPPORTED;}
        var field=new Field(r.id(),head,(ServerPlayer)actor,model);head.energy.consume(MachineBlockEntity.powerCost(COMMISSION_FE));binder.shrink(1);fields.put(r.id(),field);owner.setDirty();head.setChanged();return Result.COMMISSIONED;
    }
    private Result readiness(MachineBlockEntity head,Reservoir r,boolean active){
        if(readOnly)return Result.UNSUPPORTED;if(!actual(head))return Result.INVALID_WELL;if(!handles(r))return Result.LEGACY;
        if(Config.INFINITE_RESERVOIRS.get())return Result.CONFIG_CONFLICT;if(!safe(head)||head.well().active!=active||!head.enabled())return Result.UNSAFE;
        if(!validBudget(r))return Result.BUDGET_MISMATCH;var f=fields.get(r.id());long now=head.serverLevel().getGameTime();var previous=f.lastActions.get(head.well().id);
        if(previous!=null&&(now<previous||now-previous<20))return Result.WAITING;
        if(previous==null&&f.lastActions.size()>=MAX_WELLS||f.paidFE>Long.MAX_VALUE-64000||f.operations==Long.MAX_VALUE)return Result.CAPACITY;return null;
    }
    private void record(Field f,MachineBlockEntity head,int fee){f.paidFE+=fee;f.operations++;f.lastActions.put(head.well().id,head.serverLevel().getGameTime());owner.setDirty();head.setChanged();}
    public Result produce(MachineBlockEntity head,Reservoir r,int requested){
        var ready=readiness(head,r,true);if(ready!=null)return ready;if(head.well().mode!=WellMode.PRODUCTION)return Result.INVALID_WELL;var f=fields.get(r.id());
        if(f.state.heatRemaining()==0)return Result.HEAT_DEPLETED;if(owner.remaining(r)==0)return Result.WATER_REQUIRED;
        var quote=f.state.quote(requested,owner.remaining(r),head.serverLevel().getGameTime());if(quote.isEmpty())return Result.WAITING;var q=quote.get();var fluid=ThermalFluids.hotWater(r.id(),q.waterMb(),q.heatPerMb());
        if(head.tank.fill(fluid,FluidAction.SIMULATE)!=q.waterMb())return Result.OUTPUT_FULL;
        int fee=MachineBlockEntity.powerCost(50);if(head.energy.getEnergyStored()<fee)return Result.POWER_REQUIRED;
        if(!owner.withdrawMeasuredThermal(r,q.waterMb(),q.heatPerMb())||!f.state.commit(q))throw new IllegalStateException("Preflighted same-thread thermal transaction changed");
        head.tank.fill(fluid,FluidAction.EXECUTE);head.energy.consume(fee);head.well().temperature=f.state.temperatureDeciC()/10.0;record(f,head,fee);return Result.PRODUCING;
    }
    public Result inject(MachineBlockEntity head,Reservoir r){
        var ready=readiness(head,r,true);if(ready!=null)return ready;if(head.well().mode!=WellMode.INJECTION)return Result.INVALID_WELL;var f=fields.get(r.id());
        if(head.well().injectionIntensity<1||head.well().injectionIntensity>3||Config.INDUCED_SEISMICITY.get()&&head.well().injectionIntensity==3)return Result.UNSAFE;
        if(f.state.waterDeficit()==0)return Result.WAITING;
        int amount=(head.kind()==MachineKind.INJECTION_WELLHEAD?200:100)*head.well().injectionIntensity;
        if(head.tank.getFluid().getFluid()!=Fluids.WATER||head.tank.getFluidAmount()<amount)return Result.WATER_REQUIRED;
        int fee=MachineBlockEntity.powerCost(50);if(head.energy.getEnergyStored()<fee)return Result.POWER_REQUIRED;
        int recovered=amount*(owner.artificial(r)?95:90)/100,accepted=(int)Math.min(recovered,f.state.waterDeficit());
        var supply = head.kind() == MachineKind.INJECTION_WELLHEAD ? head.plant.tank(1) : null;
        int makeup = supply != null && supply.getFluid().getFluid() == Fluids.WATER
                ? (int)Math.min(Math.min(amount - accepted, supply.getFluidAmount()), f.state.waterDeficit() - accepted) : 0;
        int total=accepted+makeup;owner.restoreMeasuredThermalWater(r,amount+makeup,total);
        if(!f.state.recordReturn(amount+makeup,total))throw new IllegalStateException("Preflighted water balance changed");
        head.tank.drain(amount,FluidAction.EXECUTE);if (makeup > 0) supply.drain(makeup,FluidAction.EXECUTE);head.energy.consume(fee);record(f,head,fee);return Result.INJECTING;
    }
    /** A real adjacent stimulation pump works on the stopped selected source well. */
    public Result stimulate(MachineBlockEntity pump,MachineBlockEntity head,Reservoir r){
        var ready=readiness(head,r,false);if(ready!=null)return ready;var level=head.serverLevel();
        if(pump.kind()!=MachineKind.STIMULATION_PUMP||pump.getLevel()!=level||!pump.enabled()||!level.isLoaded(pump.getBlockPos())||level.getBlockEntity(pump.getBlockPos())!=pump||pump.getBlockPos().distSqr(head.getBlockPos())>64)return Result.INVALID_WELL;
        var f=fields.get(r.id());if(f.state.baseConnectivity()>=1_000_000)return Result.CAPACITY;
        if(pump.tank.getFluid().getFluid()!=Fluids.WATER||pump.tank.getFluidAmount()<1000)return Result.WATER_REQUIRED;
        if(!pump.inventory.getStackInSlot(0).is(Items.GRAVEL)||pump.inventory.getStackInSlot(0).getCount()<4)return Result.MATERIAL_REQUIRED;
        int fee=MachineBlockEntity.powerCost(2000);if(pump.energy.getEnergyStored()<fee)return Result.POWER_REQUIRED;
        int accepted=(int)Math.min(1000,f.state.waterDeficit());owner.restoreMeasuredThermalWater(r,1000,accepted);if(!f.state.recordReturn(1000,accepted)||!f.state.recordStimulation())throw new IllegalStateException("Preflighted stimulation changed");
        pump.tank.drain(1000,FluidAction.EXECUTE);pump.inventory.extractItem(0,4,false);pump.energy.consume(fee);record(f,head,fee);pump.setChanged();return Result.STIMULATED;
    }
    public CompoundTag save(){
        if(readOnly)return original.copy();var t=original.copy();t.putInt("schemaVersion",SCHEMA);var rows=new ListTag();fields.values().forEach(f->rows.add(f.save()));t.put("fields",rows);return t;
    }
    public void load(CompoundTag t){
        original=t.copy();fields.clear();readOnly=false;if(t.isEmpty()){readOnly=true;return;}
        try{
            if(!t.contains("schemaVersion",Tag.TAG_INT)||t.getInt("schemaVersion")!=SCHEMA||!t.contains("fields",Tag.TAG_LIST))throw new IllegalArgumentException("Unknown thermal ledger");
            var rows=(ListTag)t.get("fields");if(rows.size()>MAX_FIELDS||!rows.isEmpty()&&rows.getElementType()!=Tag.TAG_COMPOUND)throw new IllegalArgumentException("Invalid thermal field rows");
            for(Tag row:rows){var f=new Field((CompoundTag)row);if(fields.putIfAbsent(f.source,f)!=null)throw new IllegalArgumentException("Duplicate thermal identity");}
        }catch(RuntimeException invalid){fields.clear();readOnly=true;}
    }
}
