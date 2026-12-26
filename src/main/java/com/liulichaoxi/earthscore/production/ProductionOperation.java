package com.liulichaoxi.earthscore.production;

import com.liulichaoxi.earthscore.Config;
import com.liulichaoxi.earthscore.drilling.*;
import com.liulichaoxi.earthscore.energy.ProductionFluids;
import com.liulichaoxi.earthscore.geology.*;
import com.liulichaoxi.earthscore.machine.*;
import com.liulichaoxi.earthscore.registry.ModFluids;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

/** The same loaded-device preflight drives both the on-site display and each real transaction. */
public final class ProductionOperation {
    public record Quote(WellStatus status,FluidStack output,MachineBlockEntity lift,int headFE,int liftFE,int valve,long remaining,int fraction,ProductionPressure.State pressure) {
        public boolean ready(){return status==WellStatus.PRODUCING;}
    }
    public static boolean hydrocarbon(Reservoir r){return r.fluid()==FluidKind.OIL||r.fluid()==FluidKind.NATURAL_GAS;}
    public static boolean supported(MachineBlockEntity h){return h.kind().wellhead()&&h.well().mode==WellMode.PRODUCTION&&h.well().logged&&h.tappedReservoir().filter(ProductionOperation::hydrocarbon).isPresent();}
    public static Quote quote(MachineBlockEntity h,Reservoir r){
        var w=h.well();var settings=ProductionControlData.get(h.serverLevel()).setting(w.id);int fee=MachineBlockEntity.powerCost(50);
        long remaining=h.data().remaining(r);double fraction=Config.INFINITE_RESERVOIRS.get()?1:Math.clamp((double)remaining/r.initialVolumeMb(),0,1);
        var pressure=ProductionPressure.of(r,fraction,settings.backPressureKPa());
        var lift=r.fluid()==FluidKind.OIL&&settings.lift()?h.nearbyAll(MachineKind.PUMPJACK,3).stream().filter(m->m.enabled()&&m.energy.getEnergyStored()>=MachineBlockEntity.powerCost(120)).findFirst().orElse(null):null;
        int liftFE=lift==null?0:MachineBlockEntity.powerCost(120);WellStatus blocked=null;
        if(w.sealed)blocked=WellStatus.SEALED;else if(w.status.failed())blocked=w.status;else if(w.integrity<=0)blocked=WellStatus.COLLAPSE;
        else if(!w.logged)blocked=WellStatus.RESERVOIR_FOUND;else if(settings.valve()==0)blocked=WellStatus.PRODUCTION_VALVE_CLOSED;
        else if(!Config.INFINITE_RESERVOIRS.get()&&remaining==0)blocked=WellStatus.DEPLETED;
        else if(Config.ACCIDENTS.get()&&CasingSafety.warning(w,h.column())!=null)blocked=WellStatus.CASING_WARNING;
        else if(pressure.blocked())blocked=WellStatus.PRODUCTION_PRESSURE_WAITING;
        int request=(int)((50+200*fraction)*(lift==null?1:1.6)*settings.valve()/100.0*pressure.drive());
        if(blocked==null&&request<=0)blocked=WellStatus.PRODUCTION_PRESSURE_WAITING;
        request=Math.min(h.tank.getSpace(),request);if(!Config.INFINITE_RESERVOIRS.get())request=(int)Math.min(request,remaining);
        boolean mixture=h.kind()==MachineKind.PRODUCTION_WELLHEAD;
        var fluid=request<=0?FluidStack.EMPTY:mixture?ProductionFluids.mixture(r,fraction,request):new FluidStack(ModFluids.fluid(r.fluid()),request);
        // Preserve the already-paid, buffered blend, just as older wells do; no invented batch lineage.
        if(mixture&&!fluid.isEmpty()&&!h.tank.isEmpty()&&h.tank.getFluid().getFluid()==ModFluids.fluid(FluidKind.WELL_FLUID))fluid=h.tank.getFluid().copyWithAmount(request);
        int accepted=fluid.isEmpty()?0:h.tank.fill(fluid,FluidAction.SIMULATE);
        if(blocked==null&&accepted<=0)blocked=WellStatus.OUTPUT_FULL;
        if(blocked==null&&h.energy.getEnergyStored()<fee)blocked=WellStatus.POWER_REQUIRED;
        if(accepted>0)fluid.setAmount(accepted);
        return new Quote(blocked==null?WellStatus.PRODUCING:blocked,fluid,lift,fee,liftFE,settings.valve(),remaining,(int)Math.round(fraction*1000),pressure);
    }
    public static void run(MachineBlockEntity h,Reservoir r){
        var q=quote(h,r);var w=h.well();w.status=q.status();if(!q.ready()){if(q.status()==WellStatus.DEPLETED)w.active=false;return;}
        int taken=h.data().extract(r,q.output().getAmount(),Config.INFINITE_RESERVOIRS.get());if(taken<=0){w.status=WellStatus.DEPLETED;w.active=false;return;}
        var output=q.output().copyWithAmount(taken);h.tank.fill(output,FluidAction.EXECUTE);h.energy.consume(q.headFE());
        if(q.lift()!=null){q.lift().energy.consume(q.liftFE());q.lift().recordPumpjackWork();q.lift().setChanged();}
        com.liulichaoxi.earthscore.research.EngineeringWorkData.get(h.serverLevel()).production(h,r,taken,q.headFE(),q.liftFE());h.data().setDirty();h.setChanged();
    }
    public static CompoundTag snapshot(MachineBlockEntity h){
        var t=new CompoundTag();var w=h.well();t.putUUID("well",w.id);t.putBoolean("active",w.active);t.putBoolean("canStart",!w.active&&!w.status.failed()&&!w.sealed&&w.integrity>0);t.putBoolean("supported",supported(h));t.putString("status",w.status.name());t.putInt("tankMb",h.tank.getFluidAmount());t.putInt("tankCapacity",h.tank.getCapacity());
        var d=ProductionControlData.get(h.serverLevel());var s=d.setting(w.id);t.putInt("valve",s.valve());t.putBoolean("allowLift",s.lift());t.putBoolean("readOnly",d.readOnly());
        if(!supported(h))return t;var r=h.tappedReservoir().orElseThrow();var q=quote(h,r);t.putString("reservoir",r.id());t.putString("fluid",r.fluid().name());t.putInt("top",r.topMetres());t.putInt("bottom",r.bottomMetres());t.putLong("remaining",q.remaining());t.putLong("initial",r.initialVolumeMb());t.putBoolean("infinite",Config.INFINITE_RESERVOIRS.get());t.putInt("fraction",q.fraction());t.putString("nextStatus",q.status().name());t.putInt("nextMb",q.ready()?q.output().getAmount():0);t.putInt("headFE",q.headFE());t.putInt("liftFE",q.liftFE());t.putBoolean("liftReady",q.lift()!=null);if(q.lift()!=null)t.putLong("liftPos",q.lift().getBlockPos().asLong());
        t.putInt("referenceKPa",(int)Math.round(q.pressure().referenceKPa()));t.putInt("reservoirKPa",(int)Math.round(q.pressure().reservoirKPa()));t.putInt("backPressureKPa",q.pressure().backPressureKPa());t.putInt("drivePermille",(int)Math.round(q.pressure().drive()*1000));
        if(!q.output().isEmpty()){if(q.output().getFluid()==ModFluids.fluid(FluidKind.WELL_FLUID)){var mix=ProductionFluids.composition(q.output());t.putInt("oil",mix.oil());t.putInt("gas",mix.gas());t.putInt("water",mix.water());}else t.putInt(r.fluid()==FluidKind.OIL?"oil":"gas",100);}
        if(supported(h))t.put("receipt",com.liulichaoxi.earthscore.research.EngineeringWorkData.get(h.serverLevel()).productionReceipt(w.id,h.tappedReservoir().orElseThrow().id()));return t;
    }
    private ProductionOperation(){}
}
