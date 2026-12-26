package com.liulichaoxi.earthscore.production;

import com.liulichaoxi.earthscore.Config;
import com.liulichaoxi.earthscore.drilling.CasingSafety;
import com.liulichaoxi.earthscore.energy.ProductionFluids;
import com.liulichaoxi.earthscore.geology.*;
import com.liulichaoxi.earthscore.logging.LocatedAnalysisData;
import com.liulichaoxi.earthscore.machine.MachineBlockEntity;
import com.liulichaoxi.earthscore.machine.MachineKind;
import com.liulichaoxi.earthscore.registry.ModContent;
import com.liulichaoxi.earthscore.registry.ModFluids;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import java.util.*;

/** Server transaction engine. Registered workstation/UI integration is a separate, required development gate. */
public final class ShaleDevelopmentData extends SavedData {
    public static final int SCHEMA=1,MAX_COMPLETIONS=4096,MAX_FIELDS=32768;
    public enum Result {STARTED,DRILLING,FRACTURING,FLOWBACK,PRODUCING,MAINTAINED,WAITING,
        UNSUPPORTED,INVALID_WELL,UNSURVEYED,ANALYSIS_REQUIRED,NO_RESOURCE,ALREADY_STARTED,CAPACITY,
        POWER_REQUIRED,WATER_REQUIRED,SUPPLIES_REQUIRED,BIT_REQUIRED,PATH_BLOCKED,OUTPUT_FULL,MAINTENANCE_REQUIRED,DEPLETED}
    /** This is an acquired-work view. It contains no unmeasured resource coordinates, reserves or oil/gas prediction. */
    public record Snapshot(UUID well,int steps,int fractures,int flowback,int wear,long paidFE,long drillingWater,
                           long injectedWater,long returnedWater,long produced,long maintenance,Direction direction,int depth){}
    /** The trusted server controller owns these real buffers; this API is never called directly from a packet. */
    public record Worksite(MachineBlockEntity actuator,FluidTank output){
        public Worksite{Objects.requireNonNull(actuator);Objects.requireNonNull(output);if(output==actuator.tank)throw new IllegalArgumentException("Separate water and produced-fluid circuits required");}
    }
    private final Map<UUID,ShaleCompletion> completions=new LinkedHashMap<>();
    private final Map<String,Long> depletion=new LinkedHashMap<>();
    private final Map<String,CompoundTag> depletionOriginal=new HashMap<>();
    private CompoundTag original=new CompoundTag();
    private boolean readOnly;
    public static ShaleDevelopmentData get(ServerLevel level){
        if(!level.dimension().equals(Level.OVERWORLD))throw new IllegalArgumentException("Shale development is a surface-well project");
        return level.getDataStorage().computeIfAbsent(new Factory<>(ShaleDevelopmentData::new,ShaleDevelopmentData::load),"earths_core_shale_v1");
    }
    public boolean readOnly(){return readOnly;}
    public int completionCount(){return completions.size();}
    public Optional<Snapshot> snapshot(UUID well){return Optional.ofNullable(completions.get(well)).map(c->new Snapshot(c.well,c.steps,c.fractures,c.flowback,c.wear,c.paidFE,c.drillingWater,c.injectedWater,c.returnedWater,c.produced,c.maintenance,c.direction,c.depth));}
    /** An uninterpretable ledger has no available budget in this executable, rather than an invented full reserve. */
    public long remaining(ShaleResource resource){return readOnly?0:Math.max(0,resource.initialVolume()-depletion.getOrDefault(resource.id(),0L));}

    private static boolean actualSite(MachineBlockEntity head,Worksite site){
        if(!(head.getLevel() instanceof ServerLevel level)||!level.getServer().isSameThread())throw new IllegalStateException("Shale transactions require the actual server thread");
        var p=site.actuator();return level.dimension().equals(Level.OVERWORLD)&&(head.kind()==MachineKind.WELLHEAD||head.kind()==MachineKind.PRODUCTION_WELLHEAD)
            &&p!=head&&p.getLevel()==level&&level.isLoaded(head.getBlockPos())&&level.isLoaded(p.getBlockPos())
            &&level.getBlockEntity(head.getBlockPos())==head&&level.getBlockEntity(p.getBlockPos())==p
            &&head.getBlockPos().distSqr(p.getBlockPos())<=64&&site.output()!=head.tank;
    }
    private static boolean safe(MachineBlockEntity head){
        var w=head.well();double supported=0;
        for(var section:w.sections){if(Math.abs(section.top()-supported)>.00001)return false;supported=section.bottom();}
        return !w.active&&!w.sealed&&!w.status.failed()&&w.logged&&w.integrity>=80
            &&Double.isFinite(w.depth)&&w.depth==Math.rint(w.depth)&&w.casingDepth>=w.depth
            &&supported>=w.depth&&!w.sections.isEmpty()&&CasingSafety.warning(w,head.column())==null&&head.tappedReservoir().isEmpty();
    }
    private static boolean power(Worksite site,int base){return site.actuator().energy.getEnergyStored()>=MachineBlockEntity.powerCost(base);}
    private static void pay(ShaleCompletion c,Worksite site,int base){int amount=MachineBlockEntity.powerCost(base);site.actuator().energy.consume(amount);c.paidFE+=amount;}
    private Optional<ShaleResource> resource(ServerLevel level,ShaleCompletion c,int metres){return ShaleResource.at(level.getSeed(),c.pathX(metres),c.pathZ(metres),c.depth,c.generation,c.deep,c.catalog);}
    private static boolean input(Worksite site,net.minecraft.world.item.Item item,int amount){var stack=site.actuator().inventory.getStackInSlot(0);return stack.is(item)&&stack.getCount()>=amount;}
    private static boolean water(Worksite site,int amount){var available=site.actuator().tank.drain(new FluidStack(Fluids.WATER,amount),FluidAction.SIMULATE);return available.getAmount()==amount;}

    public Result begin(MachineBlockEntity head,Direction direction,Worksite site){
        if(readOnly)return Result.UNSUPPORTED;
        if(!actualSite(head,site)||direction==null||direction.getAxis()==Direction.Axis.Y||!safe(head))return Result.INVALID_WELL;
        var level=head.serverLevel();var geology=head.data();var w=head.well();var pos=head.getBlockPos();
        if(Math.abs((long)pos.getX())>29_999_700||Math.abs((long)pos.getZ())>29_999_700)return Result.INVALID_WELL;
        if(completions.containsKey(w.id))return Result.ALREADY_STARTED;
        if(completions.size()>=MAX_COMPLETIONS)return Result.CAPACITY;
        if(geology.confidence(pos.getX(),pos.getZ())<42)return Result.UNSURVEYED;
        if(LocatedAnalysisData.get(level).forWell(level.dimension().location(),w.id).stream().noneMatch(a->a.supported()
                &&a.x()==pos.getX()&&a.z()==pos.getZ()&&a.depth()==(int)w.depth&&a.rock()==RockType.SHALE
                &&a.generationVersion()==geology.generationVersion()&&a.deepCrustVersion()==geology.deepCrustVersion()))return Result.ANALYSIS_REQUIRED;
        var c=new ShaleCompletion(w.id,pos.getX(),pos.getZ(),(int)w.depth,direction,geology.generationVersion(),geology.deepCrustVersion(),level.getGameTime());
        if(resource(level,c,0).isEmpty())return Result.NO_RESOURCE;
        if(!power(site,1000))return Result.POWER_REQUIRED;
        pay(c,site,1000);completions.put(w.id,c);setDirty();return Result.STARTED;
    }
    /** At most one paid work step every twenty online ticks; elapsed offline time is never multiplied into work. */
    public Result advance(MachineBlockEntity head,Worksite site){
        if(readOnly)return Result.UNSUPPORTED;
        if(!actualSite(head,site)||!safe(head))return Result.INVALID_WELL;
        var c=completions.get(head.well().id);var geology=head.data();var level=head.serverLevel();
        if(c==null||c.x!=head.getBlockPos().getX()||c.z!=head.getBlockPos().getZ()||c.depth!=head.well().depth
                ||c.generation!=geology.generationVersion()||c.deep!=geology.deepCrustVersion())return Result.INVALID_WELL;
        if(!site.actuator().enabled())return Result.WAITING;
        if(c.paidFE>Long.MAX_VALUE-64000||c.produced>Long.MAX_VALUE-1000)return Result.CAPACITY;
        long now=level.getGameTime();if(now<c.lastTick||now-c.lastTick<20)return Result.WAITING;
        Result result;
        if(c.steps<ShaleCompletion.MAX_STEPS)result=drill(level,c,site);
        else if(c.fractures<ShaleCompletion.STAGES)result=fracture(c,site);
        else if(c.flowback>0)result=flowback(c,site);
        else result=produce(level,c,site);
        if(EnumSet.of(Result.DRILLING,Result.FRACTURING,Result.FLOWBACK,Result.PRODUCING).contains(result)){
            c.lastTick=now;setDirty();
        }
        return result;
    }
    private Result drill(ServerLevel level,ShaleCompletion c,Worksite site){
        int start=c.steps*ShaleCompletion.STEP_METRES;
        for(int metre=1;metre<=ShaleCompletion.STEP_METRES;metre++)if(resource(level,c,start+metre).isEmpty())return Result.PATH_BLOCKED;
        var bit=site.actuator().inventory.getStackInSlot(1);
        if(!MachineBlockEntity.isBit(bit)||!bit.isDamageableItem()||bit.getDamageValue()>=bit.getMaxDamage())return Result.BIT_REQUIRED;
        if(!input(site,ModContent.INDUSTRIAL_MATERIALS.get("drill_pipe").get(),1))return Result.SUPPLIES_REQUIRED;
        if(!water(site,25))return Result.WATER_REQUIRED;
        if(!power(site,400))return Result.POWER_REQUIRED;
        pay(c,site,400);site.actuator().tank.drain(25,FluidAction.EXECUTE);
        site.actuator().inventory.extractItem(0,1,false);var worn=bit.copy();worn.setDamageValue(worn.getDamageValue()+1);
        if(worn.getDamageValue()>=worn.getMaxDamage())worn.shrink(1);site.actuator().inventory.setStackInSlot(1,worn);
        c.steps++;c.drillingWater+=25;return Result.DRILLING;
    }
    private Result fracture(ShaleCompletion c,Worksite site){
        if(!input(site,Items.GRAVEL,4))return Result.SUPPLIES_REQUIRED;
        if(!water(site,1000))return Result.WATER_REQUIRED;
        if(!power(site,2000))return Result.POWER_REQUIRED;
        pay(c,site,2000);site.actuator().tank.drain(1000,FluidAction.EXECUTE);site.actuator().inventory.extractItem(0,4,false);
        c.fractures++;c.injectedWater+=1000;c.flowback+=500;return Result.FRACTURING;
    }
    private Result flowback(ShaleCompletion c,Worksite site){
        int amount=Math.min(100,c.flowback);var fluid=new FluidStack(ModFluids.fluid(FluidKind.BRINE),amount);
        if(site.output().fill(fluid,FluidAction.SIMULATE)!=amount)return Result.OUTPUT_FULL;
        if(!power(site,80))return Result.POWER_REQUIRED;
        pay(c,site,80);site.output().fill(fluid,FluidAction.EXECUTE);c.flowback-=amount;c.returnedWater+=amount;return Result.FLOWBACK;
    }
    private Result produce(ServerLevel level,ShaleCompletion c,Worksite site){
        if(c.wear>=ShaleCompletion.MAX_WEAR)return Result.MAINTENANCE_REQUIRED;
        boolean infinite=Config.INFINITE_RESERVOIRS.get();
        for(int n=0;n<ShaleCompletion.MAX_STEPS;n++){
            int index=(c.nextSource+n)%ShaleCompletion.MAX_STEPS;
            var found=resource(level,c,(index+1)*ShaleCompletion.STEP_METRES);
            if(found.isEmpty())return Result.PATH_BLOCKED; // Never substitute another catalogue after a reload.
            var r=found.get();long available=remaining(r);if(!infinite&&available==0)continue;
            if(!infinite&&!depletion.containsKey(r.id())&&depletion.size()>=MAX_FIELDS)return Result.CAPACITY;
            double fraction=infinite?1:(double)available/r.initialVolume();
            int amount=(int)Math.min(infinite?Integer.MAX_VALUE:available,30+(int)Math.floor(90*fraction));
            var reservoir=new Reservoir(r.id(),r.product(),c.depth,c.depth,r.initialVolume());
            var fluid=ProductionFluids.mixture(reservoir,fraction,amount);
            var custom=fluid.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();custom.putString("source","shale");
            custom.putInt("shaleCatalogVersion",c.catalog);fluid.set(DataComponents.CUSTOM_DATA,CustomData.of(custom));
            // A changing water cut is a new measured composition. It must not silently relabel older fluid in a buffer.
            if(site.output().fill(fluid,FluidAction.SIMULATE)!=amount)return Result.OUTPUT_FULL;
            if(!power(site,80))return Result.POWER_REQUIRED;
            pay(c,site,80);site.output().fill(fluid,FluidAction.EXECUTE);
            if(!infinite)depletion.merge(r.id(),(long)amount,Long::sum);
            c.produced+=amount;c.wear++;c.nextSource=(index+1)%ShaleCompletion.MAX_STEPS;return Result.PRODUCING;
        }
        return Result.DEPLETED;
    }
    public Result maintain(MachineBlockEntity head,Worksite site){
        if(readOnly)return Result.UNSUPPORTED;
        if(!actualSite(head,site)||!safe(head))return Result.INVALID_WELL;
        var c=completions.get(head.well().id);
        if(c==null||c.wear==0||c.x!=head.getBlockPos().getX()||c.z!=head.getBlockPos().getZ()||c.depth!=head.well().depth
                ||c.generation!=head.data().generationVersion()||c.deep!=head.data().deepCrustVersion())return Result.INVALID_WELL;
        if(c.paidFE>Long.MAX_VALUE-64000||c.maintenance==Long.MAX_VALUE)return Result.CAPACITY;
        if(head.serverLevel().getGameTime()<c.lastTick||head.serverLevel().getGameTime()-c.lastTick<20)return Result.WAITING;
        if(!input(site,ModContent.REPAIR_KIT.get(),1))return Result.SUPPLIES_REQUIRED;
        if(!power(site,500))return Result.POWER_REQUIRED;
        pay(c,site,500);site.actuator().inventory.extractItem(0,1,false);c.wear=0;c.maintenance++;c.lastTick=head.serverLevel().getGameTime();setDirty();return Result.MAINTAINED;
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider registries){
        if(readOnly)return original.copy();
        tag.merge(original.copy());tag.putInt("schemaVersion",SCHEMA);
        var wells=new ListTag();completions.values().forEach(c->wells.add(c.save()));tag.put("completions",wells);
        var used=new ListTag();depletion.forEach((id,amount)->{var row=depletionOriginal.getOrDefault(id,new CompoundTag()).copy();row.putString("resource",id);row.putLong("used",amount);used.add(row);});tag.put("depletion",used);return tag;
    }
    public static ShaleDevelopmentData load(CompoundTag tag,HolderLookup.Provider registries){
        var data=new ShaleDevelopmentData();data.original=tag.copy();
        if(tag.isEmpty())return data;
        if(!tag.contains("schemaVersion",Tag.TAG_INT)||tag.getInt("schemaVersion")!=SCHEMA){data.readOnly=true;return data;}
        try{
            if(!tag.contains("completions",Tag.TAG_LIST)||!tag.contains("depletion",Tag.TAG_LIST))throw new IllegalArgumentException("Missing shale ledgers");
            for(String key:List.of("completions","depletion")){
                var list=(ListTag)tag.get(key);if(!list.isEmpty()&&list.getElementType()!=Tag.TAG_COMPOUND)throw new IllegalArgumentException("Wrong ledger row type");
            }
            var wells=tag.getList("completions",Tag.TAG_COMPOUND);var fields=tag.getList("depletion",Tag.TAG_COMPOUND);
            if(wells.size()>MAX_COMPLETIONS||fields.size()>MAX_FIELDS)throw new IllegalArgumentException("Oversize shale ledgers");
            for(Tag row:wells){var c=ShaleCompletion.load((CompoundTag)row);if(data.completions.putIfAbsent(c.well,c)!=null)throw new IllegalArgumentException("Duplicate completion");}
            for(Tag row:fields){var t=(CompoundTag)row;String id=t.getString("resource");long used=t.getLong("used");
                if(!ShaleResource.validId(id)||!t.contains("used",Tag.TAG_LONG)||used<0||data.depletion.putIfAbsent(id,used)!=null)throw new IllegalArgumentException("Invalid depletion ledger");data.depletionOriginal.put(id,t.copy());}
        }catch(RuntimeException invalid){data.completions.clear();data.depletion.clear();data.depletionOriginal.clear();data.readOnly=true;}
        return data;
    }
}
