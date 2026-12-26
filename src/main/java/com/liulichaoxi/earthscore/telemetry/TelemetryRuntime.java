package com.liulichaoxi.earthscore.telemetry;

import com.liulichaoxi.earthscore.drilling.*;
import com.liulichaoxi.earthscore.geology.*;
import com.liulichaoxi.earthscore.machine.*;
import com.liulichaoxi.earthscore.registry.ModContent;
import com.liulichaoxi.earthscore.survey.SampleProvenance;
import com.liulichaoxi.earthscore.world.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import java.util.*;

/** Real device power, cooling, rating and cached acquisitions; mission travel is persisted separately. */
public final class TelemetryRuntime {
    private final MachineBlockEntity owner;
    public UUID node=UUID.randomUUID(),channel,mission;
    public int state,linkState,progress,target,routeLength;
    public int leaseSeconds;
    public double integrity=100;
    public CasingGrade protection;
    public long poweredUntil=-1;
    public final List<DeepObservation> observations=new ArrayList<>();
    public TelemetryRuntime(MachineBlockEntity owner){this.owner=owner;}
    public TelemetryData data(){return TelemetryData.get(owner.serverLevel());}
    public int powerCost(){return MachineBlockEntity.powerCost(switch(owner.kind()){case DEEP_RELAY->40;case MISSION_CONTROL->80;case PROBE_LAUNCHER->80;default->160;});}
    public int waterCost(){return DeepRealms.deep(owner.serverLevel().dimension())?(owner.kind()==MachineKind.DEEP_OBSERVATORY?40:10):0;}
    public boolean ratingSafe(){if(!DeepRealms.deep(owner.serverLevel().dimension()))return true;var column=owner.column();double depth=DeepRealms.depth(owner.serverLevel(),owner.getBlockPos());return protection!=null&&column.temperatureAt(depth)<=protection.temperature()&&column.pressureAt(depth)<=protection.pressure();}
    public ProbeMission currentMission(){return mission==null?null:data().mission(mission).orElse(null);}
    private Optional<MachineBlockEntity> well(){return owner.nearbyWells(5).stream().filter(m->m.serverLevel().dimension().equals(Level.OVERWORLD)).findFirst();}
    public boolean link(Player player,UUID value){
        if(owner.kind()==MachineKind.ROVER_DOCK&&owner.rover.rover!=null&&!Objects.equals(channel,value))return false;
        if(owner.kind()==MachineKind.DEEP_CARGO_PORT&&data().busyCargo(node)&&!Objects.equals(channel,value))return false;
        if(channel!=null&&!data().permitted(channel,player.getUUID()))return false;
        if(currentMission()!=null&&currentMission().state!=ProbeMission.State.RETURNED)return false;
        if(!data().exists(value)||!data().grant(value,player.getUUID()))return false;channel=value;state=0;linkState=0;poweredUntil=-1;owner.setChanged();return data().register(owner);
    }
    public void tick(){
        try{tickDevice();}finally{residencyTick();}
    }
    private void tickDevice(){
        if(owner.kind()==MachineKind.PROBE_LAUNCHER&&target==0&&currentMission()==null)well().ifPresent(m->target=(int)m.well().depth);
        long now=owner.serverLevel().getServer().overworld().getGameTime();if(channel==null||!data().register(owner)){state=0;linkState=0;poweredUntil=-1;return;}
        if(!owner.enabled()){state=1;poweredUntil=-1;return;}
        if(integrity<50){state=11;poweredUntil=-1;return;}
        if(!ratingSafe()){state=3;integrity=Math.max(0,integrity-2);poweredUntil=-1;return;}
        if(owner.tank.getFluidAmount()<waterCost()||waterCost()>0&&owner.tank.getFluid().getFluid()!=Fluids.WATER){state=4;integrity=Math.max(0,integrity-.5);poweredUntil=-1;return;}
        if(owner.energy.getEnergyStored()<powerCost()){state=2;poweredUntil=-1;return;}
        owner.energy.consume(powerCost());if(waterCost()>0)owner.tank.drain(waterCost(),FluidAction.EXECUTE);poweredUntil=now+21;owner.recordGeneration(1);
        if(DeepRealms.deep(owner.serverLevel().dimension()))integrity=Math.max(0,integrity-.02);
        state=1;linkState=owner.kind()==MachineKind.MISSION_CONTROL?1:TelemetryNetwork.path(owner,MachineKind.MISSION_CONTROL).isPresent()?1:2;
        if(owner.kind()==MachineKind.DEEP_OBSERVATORY){
            var facing=owner.getBlockState().getValue(MachineBlock.FACING);var contact=owner.getBlockPos().relative(facing);var rock=DeepObservation.material(owner.serverLevel().getBlockState(contact));
            if(!DeepRealms.deep(owner.serverLevel().dimension())||rock==null){state=10;progress=0;return;}
            state=6;if(++progress>=6){int depth=(int)Math.round(DeepRealms.depth(owner.serverLevel(),contact));var value=DeepObservation.measure(null,null,"deep_observatory",owner.serverLevel().dimension().location(),contact,depth,rock,owner.column(),(int)integrity,now,owner.serverLevel().getSeed());observations.add(value);while(observations.size()>16)observations.removeFirst();progress=0;}
        }
        if(owner.kind()==MachineKind.PROBE_LAUNCHER){var current=currentMission();if(current!=null){state=current.state==ProbeMission.State.COMPLETE?7:current.running()?6:1;}}
        if(owner.kind()!=MachineKind.MISSION_CONTROL)transmit(now);
    }
    public void residencyTick(){if(leaseSeconds<=0){RelayResidency.release(owner);return;}if(!TelemetryNetwork.powered(owner)){leaseSeconds=0;RelayResidency.release(owner);owner.setChanged();return;}if(RelayResidency.active(owner)&&--leaseSeconds<=0)RelayResidency.release(owner);owner.setChanged();}
    public void stopResidency(){leaseSeconds=0;RelayResidency.release(owner);owner.setChanged();}
    public boolean residency(net.minecraft.world.entity.player.Player player){
        if(!RelayResidency.available(owner.kind())||!data().permitted(channel,player.getUUID())||player.isSpectator())return false;
        if(leaseSeconds>0){leaseSeconds=0;RelayResidency.release(owner);owner.setChanged();return true;}
        int fee=RelayResidency.fee(),water=waterCost()>0?6000:0;
        if(!TelemetryNetwork.powered(owner)||owner.energy.getEnergyStored()<fee+powerCost()||owner.tank.getFluidAmount()<water+waterCost()||!RelayResidency.room(owner))return false;
        if(!RelayResidency.claim(owner))return false;owner.energy.consume(fee);if(water>0)owner.tank.drain(water,FluidAction.EXECUTE);leaseSeconds=RelayResidency.SECONDS;owner.setChanged();return true;
    }
    private void transmit(long now){
        var route=TelemetryNetwork.path(owner,MachineKind.MISSION_CONTROL);if(route.isEmpty()){linkState=2;routeLength=0;return;}
        linkState=1;routeLength=route.get().size();for(var sample:observations)data().receive(channel,sample,now);
        var task=currentMission();if(task!=null){for(var sample:task.observations)data().receive(channel,sample,now);task.received=task.summary();task.received.putLong("receivedAt",now);data().setDirty();}
    }
    public boolean button(Player player,int id){
        if(channel==null||!data().permitted(channel,player.getUUID()))return false;
        if(id==34){var grade=CasingGrade.of(owner.inventory.getStackInSlot(1));if(grade==null||grade==CasingGrade.LEGACY||protection!=null&&grade.ordinal()<=protection.ordinal())return false;protection=grade;owner.inventory.extractItem(1,1,false);owner.setChanged();return true;}
        if(id==35){var current=currentMission();boolean taskNeedsRepair=current!=null&&current.running()&&(current.integrity<100||current.vehicle.isDamageableItem()&&current.vehicle.getDamageValue()>0);if(integrity>=100&&!taskNeedsRepair||!owner.inventory.getStackInSlot(0).is(ModContent.REPAIR_KIT))return false;owner.inventory.extractItem(0,1,false);integrity=Math.min(100,integrity+60);if(taskNeedsRepair){current.integrity=Math.min(100,current.integrity+60);if(current.vehicle.isDamageableItem())current.vehicle.setDamageValue(Math.max(0,current.vehicle.getDamageValue()-2000));}owner.setChanged();data().setDirty();return true;}
        if(owner.kind()!=MachineKind.PROBE_LAUNCHER)return false;
        if(id==32){if(currentMission()!=null&&currentMission().state!=ProbeMission.State.RETURNED)return false;var candidate=well();if(candidate.isEmpty())return false;var depths=new TreeSet<Integer>();int drilled=(int)candidate.get().well().depth;if(drilled<=0)return false;depths.add(drilled);for(int value:new int[]{420000,660000,2890000,5150000,6371000})if(value<=drilled)depths.add(value);target=depths.stream().filter(d->d>target).findFirst().orElse(depths.getFirst());owner.setChanged();return true;}
        if(id==30)return launch(player);
        var current=currentMission();if(current==null)return false;
        if(id==31&&current.running()){current.state=ProbeMission.State.CANCELLED;data().setDirty();return true;}
        if(id==33)return recover(current);
        return false;
    }
    private boolean launch(Player player){
        if(currentMission()!=null&&currentMission().state!=ProbeMission.State.RETURNED)return false;
        if(!owner.serverLevel().dimension().equals(Level.OVERWORLD)||!TelemetryNetwork.powered(owner)||TelemetryNetwork.path(owner,MachineKind.MISSION_CONTROL).isEmpty()){state=5;return false;}
        var existing=well();if(existing.isEmpty()){state=9;return false;}var head=existing.get();var w=head.well();if(w.active||w.sealed||w.status.failed()||w.depth<=0||CasingSafety.warning(w,head.column())!=null){state=9;return false;}
        if(data().runningWell(w.id)){state=9;return false;}
        var bit=owner.inventory.getStackInSlot(0);var shield=owner.inventory.getStackInSlot(1);var grade=CasingGrade.of(shield);int goal=target>0?target:(int)w.depth;
        if(!bit.is(ModContent.ELECTROMAGNETIC_PROBE)||bit.getDamageValue()>=bit.getMaxDamage()||grade==null||grade==CasingGrade.LEGACY||goal>w.depth||w.casingDepth<goal||w.drillPipeDepth<goal||head.column().temperatureAt(goal)>grade.temperature()||head.column().pressureAt(goal)>grade.pressure()){state=3;return false;}
        int duration=ProbeMission.duration(goal),step=MachineBlockEntity.powerCost(600),fe=MachineBlockEntity.powerCost(2000)+step*duration,water=40*duration;
        if(owner.energy.getEnergyStored()<fe){state=2;return false;}if(owner.tank.getFluid().getFluid()!=Fluids.WATER||owner.tank.getFluidAmount()<water){state=4;return false;}
        var task=new ProbeMission(UUID.randomUUID(),channel,player.getUUID(),w.id,node,owner.serverLevel().dimension().location(),head.getBlockPos(),goal,duration,step,40,owner.data().generationVersion(),owner.data().deepCrustVersion(),bit.copyWithCount(1),shield.copyWithCount(1),owner.serverLevel().getServer().overworld().getGameTime());
        if(!data().addMission(task))return false;owner.inventory.extractItem(0,1,false);owner.inventory.extractItem(1,1,false);owner.energy.consume(fe);owner.tank.drain(water,FluidAction.EXECUTE);mission=task.id;target=goal;state=6;owner.setChanged();return true;
    }
    private boolean recover(ProbeMission task){
        if(task.running()||task.state==ProbeMission.State.RETURNED)return false;
        if(task.samplesClaimed<task.observations.size()){
            var core=task.sampleItem(owner.serverLevel(),task.samplesClaimed);if(core.isEmpty()||!owner.canAcceptOutputs(core)){state=8;return false;}owner.addOutput(core);task.samplesClaimed++;data().setDirty();return true;
        }
        if(!owner.canAcceptOutputs(task.vehicle,task.shield)||owner.energy.getMaxEnergyStored()-owner.energy.getEnergyStored()<task.energyRemaining||owner.tank.getSpace()<task.waterRemaining||!owner.tank.isEmpty()&&owner.tank.getFluid().getFluid()!=Fluids.WATER){state=8;return false;}
        if(!task.vehicle.isEmpty())owner.addOutput(task.vehicle);if(!task.shield.isEmpty())owner.addOutput(task.shield);owner.energy.add(task.energyRemaining);if(task.waterRemaining>0)owner.tank.fill(new net.neoforged.neoforge.fluids.FluidStack(Fluids.WATER,task.waterRemaining),FluidAction.EXECUTE);task.vehicle=ItemStack.EMPTY;task.shield=ItemStack.EMPTY;task.energyRemaining=task.waterRemaining=0;task.state=ProbeMission.State.RETURNED;data().setDirty();owner.setChanged();return true;
    }
    public boolean reattach(Player player){if(channel==null||!data().permitted(channel,player.getUUID())||currentMission()!=null&&currentMission().state!=ProbeMission.State.RETURNED)return false;var existing=well();if(existing.isEmpty())return false;var task=data().missions(channel).stream().filter(m->m.well.equals(existing.get().well().id)&&m.state!=ProbeMission.State.RETURNED).findFirst();if(task.isEmpty())return false;mission=task.get().id;task.get().sourceNode=node;owner.setChanged();data().setDirty();return true;}
    public CompoundTag save(){var t=new CompoundTag();t.putUUID("node",node);if(channel!=null)t.putUUID("channel",channel);if(mission!=null)t.putUUID("mission",mission);t.putInt("state",state);t.putInt("leaseSeconds",leaseSeconds);t.putInt("target",target);t.putInt("progress",progress);t.putDouble("integrity",integrity);if(protection!=null)t.putString("protection",protection.name());var list=new ListTag();observations.forEach(o->list.add(o.save()));t.put("observations",list);return t;}
    public void load(CompoundTag t){if(t.hasUUID("node"))node=t.getUUID("node");channel=t.hasUUID("channel")?t.getUUID("channel"):null;mission=t.hasUUID("mission")?t.getUUID("mission"):null;state=Math.clamp(t.getInt("state"),0,11);leaseSeconds=Math.clamp(t.getInt("leaseSeconds"),0,RelayResidency.SECONDS);target=Math.clamp(t.getInt("target"),0,EarthProfile.RADIUS);progress=Math.clamp(t.getInt("progress"),0,5);double stored=t.contains("integrity")?t.getDouble("integrity"):100;integrity=Double.isFinite(stored)?Math.clamp(stored,0,100):0;try{protection=CasingGrade.valueOf(t.getString("protection"));}catch(IllegalArgumentException ignored){protection=null;}observations.clear();for(var value:t.getList("observations",Tag.TAG_COMPOUND)){if(observations.size()>=16)break;DeepObservation.load((CompoundTag)value).ifPresent(observations::add);}poweredUntil=-1;}
}
