package com.liulichaoxi.earthscore.logistics;

import com.liulichaoxi.earthscore.machine.*;
import com.liulichaoxi.earthscore.telemetry.*;
import com.liulichaoxi.earthscore.world.*;
import net.minecraft.nbt.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import java.util.*;

/** Ports own references only. Every payload and prepaid remainder lives in the shared CargoJob ledger. */
public final class CargoPortRuntime {
    private final MachineBlockEntity host;
    public UUID job,selected,autoOwner;
    public boolean automatic,waterCargo;
    private CompoundTag original=new CompoundTag();
    private Tag reserveForResidency;
    private int waterBatch=1000;
    public int waterBatch(){return waterBatch;}
    public int state,delivered;
    public long lastAutomaticTick=Long.MIN_VALUE;
    public CargoPortRuntime(MachineBlockEntity host){this.host=host;}
    private TelemetryData data(){return TelemetryData.get(host.serverLevel());}
    public CargoJob current(){
        var known=job==null?null:data().cargoJob(job).orElse(null);if(known!=null&&known.channel.equals(host.telemetry.channel)&&(known.sourceNode.equals(host.telemetry.node)||known.refundNode.equals(host.telemetry.node)))return known;
        return data().cargoJobs(host.telemetry.channel).stream().filter(j->j.active()&&(j.sourceNode.equals(host.telemetry.node)||j.refundNode.equals(host.telemetry.node))).findFirst().orElse(null);
    }
    public TelemetryData.Node selected(){return selected==null?null:data().node(selected).filter(n->n.kind()==MachineKind.DEEP_CARGO_PORT&&Objects.equals(n.channel(),host.telemetry.channel)).orElse(null);}
    public int destinationLayerId(){var n=selected();if(n==null)return -1;var layer=DeepLayer.at(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,n.dimension()));return layer==null?-1:layer.savedId();}
    /** Incoming jobs also lock channel changes, while only an outgoing job prevents another launch. */
    public boolean renewalReserve(){return reserveForResidency instanceof ByteTag value&&value.getAsByte()!=0;}
    public int configuredWaterReserve(){return renewalReserve()?6200:200;}
    /** A real local supply target, separate from funded journey escrow and residency fees. */
    public int operatingWaterReserve(){return host.enabled()&&host.getLevel()!=null&&DeepRealms.deep(host.getLevel().dimension())?configuredWaterReserve():0;}
    public int operatingSupplyTarget(){int keep=operatingWaterReserve();return keep==0||!automatic?keep:keep+10+CargoJob.DURATION*10+(waterCargo?waterBatch+60*(waterBatch/1000-1):0);}
    public boolean busy(){return data().busyCargo(host.telemetry.node);}
    public List<CargoJob> incoming(){return data().cargoJobs(host.telemetry.channel).stream().filter(j->j.active()&&j.destinationNode.equals(host.telemetry.node)).toList();}
    private boolean permitted(Player actor){return !actor.isSpectator()&&host.telemetry.channel!=null&&data().permitted(host.telemetry.channel,actor.getUUID());}
    public boolean launch(UUID owner){return launch(owner,false);}
    private boolean launch(UUID owner,boolean automated){
        if(!data().permitted(host.telemetry.channel,owner)){state=CargoJob.UNAUTHORIZED;return false;}
        if(data().outgoingCargo(host.telemetry.node)){state=CargoJob.LIMIT_REACHED;return false;}
        var node=selected();int route=CargoRoute.reason(host,node);if(route!=CargoJob.IDLE){state=route;return false;}
        var destination=CargoRoute.loaded(host.serverLevel().getServer(),node.dimension(),node.pos(),node.id(),node.channel());
        if(!TelemetryNetwork.powered(host)||destination==null||!TelemetryNetwork.powered(destination)){state=CargoJob.ENDPOINT_OFFLINE;return false;}
        int baseCooling=DeepRealms.deep(host.serverLevel().dimension())?10:0;
        int available=host.tank.getFluid().getFluid()==Fluids.WATER?host.tank.getFluidAmount():0,keep=operatingWaterReserve();
        int maximumCooling=baseCooling*CargoJob.DURATION*(waterCargo?waterBatch/1000:1);
        if(available<baseCooling*CargoJob.DURATION+keep||automated&&keep>0&&waterCargo&&available<maximumCooling+keep+waterBatch){state=CargoJob.BUDGET_REQUIRED;return false;}
        int water=waterCargo?Math.min(waterBatch,Math.max(0,available-baseCooling*CargoJob.DURATION-keep)):0;
        while(water>0&&water+baseCooling*CargoJob.DURATION*Math.max(1,(water+999)/1000)>available-keep)
            water=Math.max(0,available-keep-baseCooling*CargoJob.DURATION*Math.max(1,(water+999)/1000));
        if(automated&&keep>0&&water>0){int target=destination.tank.getFluid().getFluid()==Fluids.WATER?destination.tank.getFluidAmount():0;water=Math.min(water,Math.max(0,(available-maximumCooling-keep-target+destination.cargo.operatingWaterReserve())/2));}
        int load=Math.max(1,(water+999)/1000),step=MachineBlockEntity.powerCost(500*load),fee=MachineBlockEntity.powerCost(1000*load),cooling=baseCooling*load;
        int reserve=cooling*CargoJob.DURATION;long total=(long)fee+(long)step*CargoJob.DURATION;
        if(total>host.energy.getEnergyStored()){state=CargoJob.BUDGET_REQUIRED;return false;}
        var goods=host.inventory.getStackInSlot(0).copy();if(goods.isEmpty()&&water==0){state=CargoJob.BUDGET_REQUIRED;return false;}
        var next=new CargoJob(UUID.randomUUID(),host.telemetry.channel,owner,host,destination,goods,water,step,cooling,host.serverLevel().getServer().overworld().getGameTime(),load>1?MachineBlockEntity.powerCost(800*load):null);
        if(!data().addCargoJob(next)){state=CargoJob.LIMIT_REACHED;return false;}
        host.inventory.extractItem(0,goods.getCount(),false);host.energy.consume((int)total);if(reserve+water>0)host.tank.drain(reserve+water,FluidAction.EXECUTE);job=next.id;state=CargoJob.TRANSIT;host.setChanged();return true;
    }
    public boolean button(Player actor,int id){
        if(!permitted(actor)){state=CargoJob.UNAUTHORIZED;return false;}
        if(id==50)return launch(actor.getUUID());
        if(id==51){if(data().outgoingCargo(host.telemetry.node))return false;var choices=CargoRoute.candidates(host);if(choices.isEmpty()){selected=null;state=CargoJob.NO_DESTINATION;host.setChanged();return false;}int index=-1;for(int i=0;i<choices.size();i++)if(choices.get(i).id().equals(selected))index=i;selected=choices.get((index+1)%choices.size()).id();state=CargoJob.IDLE;host.setChanged();return true;}
        if(id==52){var current=current();if(current==null||!current.cancel())return false;current.attemptRefund(host.serverLevel().getServer());state=current.reason;data().setDirty();host.setChanged();return true;}
        if(id==53)return adoptRefund();
        if(id==54){automatic=!automatic;if(automatic)autoOwner=actor.getUUID();host.setChanged();return true;}
        if(id==55){waterCargo=!waterCargo;host.setChanged();return true;}
        if(id==57){waterBatch=waterBatch==1000?2000:waterBatch==2000?4000:1000;host.setChanged();return true;}
        if(id==56){if(!DeepRealms.deep(host.serverLevel().dimension()))return false;reserveForResidency=ByteTag.valueOf(!renewalReserve());host.setChanged();return true;}
        return false;
    }
    private boolean adoptRefund(){
        if(data().outgoingCargo(host.telemetry.node))return false;
        for(var candidate:data().cargoJobs(host.telemetry.channel)){
            if(candidate.terminal()||candidate.sourceNode.equals(host.telemetry.node)||!candidate.sourceDimension.equals(host.serverLevel().dimension().location())||!candidate.sourcePos.equals(host.getBlockPos()))continue;
            var original=data().node(candidate.sourceNode).map(n->TelemetryNetwork.loaded(host.serverLevel().getServer(),n)).orElse(null);
            if(original!=null||CargoRoute.loaded(host.serverLevel().getServer(),candidate.sourceDimension,candidate.sourcePos,candidate.sourceNode,candidate.channel)!=null)return false;
            candidate.cancel();candidate.refundNode=host.telemetry.node;job=candidate.id;candidate.attemptRefund(host.serverLevel().getServer());state=candidate.reason;data().setDirty();host.setChanged();return true;
        }
        return false;
    }
    public void tick(){
        var current=current();if(current!=null)state=current.reason;
        if(!automatic)return;long now=host.serverLevel().getServer().overworld().getGameTime();if(lastAutomaticTick!=Long.MIN_VALUE&&now-lastAutomaticTick<20)return;lastAutomaticTick=now;
        if(!data().permitted(host.telemetry.channel,autoOwner)){state=CargoJob.UNAUTHORIZED;return;}
        if(!data().outgoingCargo(host.telemetry.node))launch(autoOwner,true);
    }
    public CompoundTag save(){var t=original.copy();for(String key:List.of("job","selected","autoOwner","automatic","waterCargo","state","delivered","lastAutomaticTick","reserveForResidency","waterBatch"))t.remove(key);if(reserveForResidency!=null&&!reserveForResidency.equals(ByteTag.valueOf(false)))t.put("reserveForResidency",reserveForResidency.copy());if(waterBatch>1000)t.putInt("waterBatch",waterBatch);if(job!=null)t.putUUID("job",job);if(selected!=null)t.putUUID("selected",selected);if(autoOwner!=null)t.putUUID("autoOwner",autoOwner);t.putBoolean("automatic",automatic);t.putBoolean("waterCargo",waterCargo);t.putInt("state",state);t.putInt("delivered",delivered);t.putLong("lastAutomaticTick",lastAutomaticTick);return t;}
    public void load(CompoundTag t){original=t.copy();waterBatch=t.getInt("waterBatch")==2000?2000:t.getInt("waterBatch")==4000?4000:1000;reserveForResidency=t.contains("reserveForResidency")?t.get("reserveForResidency").copy():null;job=t.hasUUID("job")?t.getUUID("job"):null;selected=t.hasUUID("selected")?t.getUUID("selected"):null;autoOwner=t.hasUUID("autoOwner")?t.getUUID("autoOwner"):null;automatic=t.getBoolean("automatic")&&autoOwner!=null;waterCargo=t.getBoolean("waterCargo");state=Math.clamp(t.getInt("state"),0,CargoJob.LIMIT_REACHED);delivered=Math.max(0,t.getInt("delivered"));lastAutomaticTick=t.contains("lastAutomaticTick")?t.getLong("lastAutomaticTick"):Long.MIN_VALUE;}
}
