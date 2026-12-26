package com.liulichaoxi.earthscore.habitat;

import com.liulichaoxi.earthscore.drilling.CasingGrade;
import com.liulichaoxi.earthscore.machine.*;
import com.liulichaoxi.earthscore.registry.ModContent;
import com.liulichaoxi.earthscore.telemetry.TelemetryNetwork;
import com.liulichaoxi.earthscore.world.DeepRealms;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import java.util.*;

/** Real enclosure, consumed supplies and online maintenance. No excavation or automatic terrain repair. */
public final class HabitatRuntime {
    public static final int OXYGEN_CAPACITY=12000,CELL_UNITS=1200;
    private final MachineBlockEntity owner;
    public int state,pressure,oxygen,volume,boundaries,occupants,stableSeconds,warningCycles,lastVolume;
    public long poweredSeconds,residentSeconds;
    private long safeUntil=-1;
    private HabitatRoom room=new HabitatRoom(2,Set.of(),0);
    public HabitatRuntime(MachineBlockEntity owner){this.owner=owner;}
    public int powerCost(){return MachineBlockEntity.powerCost(120+4*volume);}
    public int waterCost(){return 10+(volume+15)/16;}
    public int oxygenCost(){return 2*((volume+31)/32)+20*occupants+(pressure<100?volume:0);}
    private void fail(int reason){state=reason;stableSeconds=0;safeUntil=-1;owner.telemetry.poweredUntil=-1;pressure=Math.max(0,pressure-20);if(reason==3||reason==4){oxygen=Math.max(0,oxygen-2*Math.max(1,lastVolume));if(++warningCycles>=3)owner.telemetry.integrity=Math.max(0,owner.telemetry.integrity-.1);}else if(reason==5&&++warningCycles>=3)owner.telemetry.integrity=Math.max(0,owner.telemetry.integrity-2);}
    public void tick(){
        HabitatNetwork.register(owner);var link=owner.telemetry;link.poweredUntil=-1;safeUntil=-1;occupants=0;
        if(!owner.enabled()){fail(0);return;}
        if(!DeepRealms.deep(owner.serverLevel().dimension())){fail(1);return;}
        if(link.integrity<50){fail(11);return;}
        if(link.protection==null||!link.ratingSafe()){fail(5);return;}
        room=HabitatRoom.inspect(owner);volume=room.cells().size();boundaries=room.boundaryCount();
        if(!room.sealed()){fail(room.reason());return;}
        if(lastVolume!=volume){pressure=lastVolume>0?Math.min(pressure,(int)((long)pressure*lastVolume/volume)):0;stableSeconds=0;lastVolume=volume;}
        occupants=(int)owner.serverLevel().players().stream().filter(p->!p.isSpectator()&&room.contains(p.blockPosition())).count();
        if(owner.energy.getEnergyStored()<powerCost()){fail(6);return;}
        if(owner.tank.getFluid().getFluid()!=Fluids.WATER||owner.tank.getFluidAmount()<waterCost()){fail(7);return;}
        int gas=oxygenCost();
        if(oxygen<=OXYGEN_CAPACITY-CELL_UNITS&&owner.inventory.getStackInSlot(0).is(ModContent.DEEP_MATERIALS.get("oxygen_cell"))){
            var empty=new ItemStack(ModContent.EMPTY_CAN.get());
            if(owner.canAcceptOutputs(empty)){owner.inventory.extractItem(0,1,false);owner.addOutput(empty);oxygen+=CELL_UNITS;}
            else if(oxygen<gas){fail(12);return;}
        }
        if(oxygen<gas){fail(8);return;}
        owner.energy.consume(powerCost());owner.tank.drain(waterCost(),FluidAction.EXECUTE);oxygen-=gas;pressure=Math.min(100,pressure+20);warningCycles=0;
        link.integrity=Math.max(0,link.integrity-.01);poweredSeconds++;owner.recordGeneration(1);long now=owner.serverLevel().getServer().overworld().getGameTime();
        state=pressure==100?10:9;if(state==10){safeUntil=now+21;stableSeconds++;residentSeconds+=occupants;if(stableSeconds>=60&&residentSeconds>=20)owner.data().research("habitat_maintenance");}
        if(link.channel!=null&&link.data().register(owner)){
            link.poweredUntil=now+21;var path=TelemetryNetwork.path(owner,MachineKind.MISSION_CONTROL);link.linkState=path.isPresent()?1:2;link.routeLength=path.map(List::size).orElse(0);
            if(path.isPresent())link.data().receiveHabitat(link.channel,link.node,snapshot(now),now);
        }
    }
    public boolean protects(ServerPlayer player){
        if(!owner.enabled()||state!=10||pressure!=100||owner.telemetry.integrity<50||safeUntil<owner.serverLevel().getServer().overworld().getGameTime())return false;
        // An opened hatch or removed wall must be visible even between two device cycles.
        var actual=HabitatRoom.inspect(owner);return actual.sealed()&&actual.cells().size()==lastVolume&&actual.contains(player.blockPosition());
    }
    public boolean button(Player player,int id){
        if(owner.telemetry.channel!=null&&!owner.telemetry.data().permitted(owner.telemetry.channel,player.getUUID()))return false;
        if(id==34){var grade=CasingGrade.of(owner.inventory.getStackInSlot(1));if(grade==null||grade==CasingGrade.LEGACY||owner.telemetry.protection!=null&&grade.ordinal()<=owner.telemetry.protection.ordinal())return false;owner.telemetry.protection=grade;owner.inventory.extractItem(1,1,false);owner.setChanged();return true;}
        if(id==35){if(owner.telemetry.integrity>=100||!owner.inventory.getStackInSlot(0).is(ModContent.REPAIR_KIT))return false;owner.inventory.extractItem(0,1,false);owner.telemetry.integrity=Math.min(100,owner.telemetry.integrity+60);owner.setChanged();return true;}
        return false;
    }
    public CompoundTag snapshot(long now){var t=save();t.putUUID("node",owner.telemetry.node);t.putString("dimension",owner.serverLevel().dimension().location().toString());t.putLong("pos",owner.getBlockPos().asLong());t.putInt("occupants",occupants);t.putInt("integrity",(int)owner.telemetry.integrity);t.putString("grade",owner.telemetry.protection==null?"":owner.telemetry.protection.id());t.putLong("acquiredAt",now);return t;}
    public CompoundTag save(){var t=new CompoundTag();t.putInt("state",state);t.putInt("pressure",pressure);t.putInt("oxygen",oxygen);t.putInt("volume",volume);t.putInt("lastVolume",lastVolume);t.putInt("boundaries",boundaries);t.putInt("stable",stableSeconds);t.putInt("warnings",warningCycles);t.putLong("online",poweredSeconds);t.putLong("residents",residentSeconds);return t;}
    public void load(CompoundTag t){state=Math.clamp(t.getInt("state"),0,12);pressure=Math.clamp(t.getInt("pressure"),0,100);oxygen=Math.clamp(t.getInt("oxygen"),0,OXYGEN_CAPACITY);volume=Math.clamp(t.getInt("volume"),0,HabitatRoom.MAX_CELLS);lastVolume=Math.clamp(t.getInt("lastVolume"),0,HabitatRoom.MAX_CELLS);boundaries=Math.clamp(t.getInt("boundaries"),0,3072);stableSeconds=Math.clamp(t.getInt("stable"),0,1000000);warningCycles=Math.clamp(t.getInt("warnings"),0,3);poweredSeconds=Math.max(0,t.getLong("online"));residentSeconds=Math.max(0,t.getLong("residents"));safeUntil=-1;room=new HabitatRoom(2,Set.of(),0);}
}
