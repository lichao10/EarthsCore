package com.liulichaoxi.earthscore.logistics;

import com.liulichaoxi.earthscore.machine.*;
import com.liulichaoxi.earthscore.telemetry.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import java.util.*;

/** The shared ledger alone owns every in-flight item, water amount and unspent prepaid budget. */
public final class CargoJob {
    public static final int DURATION=6;
    public static final int IDLE=0,TRANSIT=1,DELIVERED=2,NO_DESTINATION=3,UNLOADED=4,SOURCE_CHANGED=5,DESTINATION_CHANGED=6,BOUNDARY=7,
        ENDPOINT_OFFLINE=8,DESTINATION_FULL=9,BUDGET_REQUIRED=10,REFUND_PENDING=11,REFUND_FULL=12,UNAUTHORIZED=13,LIMIT_REACHED=14;
    public enum Phase { IN_TRANSIT,REFUND_PENDING,DELIVERED,RETURNED }
    public final UUID id,channel,owner,sourceNode,destinationNode;
    public UUID refundNode;
    public final ResourceLocation sourceDimension,destinationDimension;
    public final BlockPos sourcePos,destinationPos;
    public final int energyPerCycle,coolingPerCycle;
    private Integer receiveEnergy;
    public ItemStack cargo;
    public int progress,energyRemaining,coolingRemaining,waterMb,reason=TRANSIT;
    public Phase phase=Phase.IN_TRANSIT;
    public long lastTick;
    public CargoJob(UUID id,UUID channel,UUID owner,MachineBlockEntity source,MachineBlockEntity destination,ItemStack cargo,int waterMb,int energyPerCycle,int coolingPerCycle,long now){
        this(id,channel,owner,source.telemetry.node,destination.telemetry.node,source.serverLevel().dimension().location(),source.getBlockPos(),destination.serverLevel().dimension().location(),destination.getBlockPos(),cargo,waterMb,energyPerCycle,coolingPerCycle,now);
    }
    public CargoJob(UUID id,UUID channel,UUID owner,MachineBlockEntity source,MachineBlockEntity destination,ItemStack cargo,int waterMb,int energyPerCycle,int coolingPerCycle,long now,Integer receiveEnergy){
        this(id,channel,owner,source,destination,cargo,waterMb,energyPerCycle,coolingPerCycle,now);this.receiveEnergy=receiveEnergy;
    }
    private CargoJob(UUID id,UUID channel,UUID owner,UUID sourceNode,UUID destinationNode,ResourceLocation sourceDimension,BlockPos sourcePos,ResourceLocation destinationDimension,BlockPos destinationPos,ItemStack cargo,int waterMb,int energyPerCycle,int coolingPerCycle,long now){
        this.id=id;this.channel=channel;this.owner=owner;this.sourceNode=sourceNode;this.destinationNode=destinationNode;refundNode=sourceNode;this.sourceDimension=sourceDimension;this.destinationDimension=destinationDimension;this.sourcePos=sourcePos.immutable();this.destinationPos=destinationPos.immutable();this.cargo=cargo.copy();this.waterMb=waterMb;this.energyPerCycle=energyPerCycle;this.coolingPerCycle=coolingPerCycle;energyRemaining=energyPerCycle*DURATION;coolingRemaining=coolingPerCycle*DURATION;lastTick=now;
    }
    public boolean holdsResources(){return !cargo.isEmpty()||waterMb>0||energyRemaining>0||coolingRemaining>0;}
    public boolean terminal(){return (phase==Phase.DELIVERED||phase==Phase.RETURNED)&&!holdsResources();}
    public boolean active(){return !terminal();}
    public boolean touches(UUID node){return active()&&(sourceNode.equals(node)||destinationNode.equals(node)||refundNode.equals(node));}
    public boolean cancel(){if(terminal())return false;phase=Phase.REFUND_PENDING;reason=REFUND_PENDING;return true;}
    public void tick(MinecraftServer server,long now){
        if(terminal()||now-lastTick<20)return;lastTick=now;
        if(phase==Phase.REFUND_PENDING){attemptRefund(server);return;}
        var data=TelemetryData.get(server.overworld());if(!data.permitted(channel,owner)){reason=UNAUTHORIZED;return;}
        if(!CargoRoute.isLoaded(server,sourceDimension,sourcePos)||!CargoRoute.isLoaded(server,destinationDimension,destinationPos)){reason=UNLOADED;return;}
        var source=CargoRoute.loaded(server,sourceDimension,sourcePos,sourceNode,channel);if(source==null){reason=SOURCE_CHANGED;return;}
        var destination=CargoRoute.loaded(server,destinationDimension,destinationPos,destinationNode,channel);if(destination==null){reason=DESTINATION_CHANGED;return;}
        int route=CargoRoute.reason(source,destination);if(route!=IDLE){reason=route;return;}
        if(!TelemetryNetwork.powered(source)||!TelemetryNetwork.powered(destination)){reason=ENDPOINT_OFFLINE;return;}
        if(progress<DURATION){
            if(energyRemaining<energyPerCycle||coolingRemaining<coolingPerCycle){reason=BUDGET_REQUIRED;return;}
            energyRemaining-=energyPerCycle;coolingRemaining-=coolingPerCycle;progress++;reason=TRANSIT;
            if(progress<DURATION)return;
        }
        if(!destination.canAcceptOutputs(cargo)||!waterFits(destination,waterMb)){reason=DESTINATION_FULL;return;}
        int fee=receiveEnergy==null?MachineBlockEntity.powerCost(800):receiveEnergy;if(destination.energy.getEnergyStored()<fee){reason=BUDGET_REQUIRED;return;}
        destination.energy.consume(fee);if(!cargo.isEmpty())destination.addOutput(cargo);if(waterMb>0)destination.tank.fill(new FluidStack(Fluids.WATER,waterMb),FluidAction.EXECUTE);
        cargo=ItemStack.EMPTY;waterMb=energyRemaining=coolingRemaining=0;phase=Phase.DELIVERED;reason=DELIVERED;source.cargo.delivered=source.cargo.delivered==Integer.MAX_VALUE?Integer.MAX_VALUE:source.cargo.delivered+1;source.setChanged();destination.setChanged();
    }
    private static boolean waterFits(MachineBlockEntity host,int amount){return amount<=0||host.tank.fill(new FluidStack(Fluids.WATER,amount),FluidAction.SIMULATE)==amount;}
    public boolean attemptRefund(MinecraftServer server){
        if(phase!=Phase.REFUND_PENDING||terminal())return false;
        if(!CargoRoute.isLoaded(server,sourceDimension,sourcePos)){reason=UNLOADED;return false;}
        var source=CargoRoute.loaded(server,sourceDimension,sourcePos,refundNode,channel);if(source==null){reason=SOURCE_CHANGED;return false;}
        int water=waterMb+coolingRemaining;
        if(!source.canAcceptOutputs(cargo)||source.energy.getMaxEnergyStored()-source.energy.getEnergyStored()<energyRemaining||!waterFits(source,water)){reason=REFUND_FULL;return false;}
        if(!cargo.isEmpty())source.addOutput(cargo);source.energy.add(energyRemaining);if(water>0)source.tank.fill(new FluidStack(Fluids.WATER,water),FluidAction.EXECUTE);
        cargo=ItemStack.EMPTY;waterMb=energyRemaining=coolingRemaining=0;phase=Phase.RETURNED;reason=IDLE;source.setChanged();return true;
    }
    public CompoundTag summary(){var t=new CompoundTag();t.putUUID("id",id);t.putUUID("sourceNode",sourceNode);t.putUUID("destinationNode",destinationNode);t.putString("sourceDimension",sourceDimension.toString());t.putString("destinationDimension",destinationDimension.toString());t.putLong("sourcePos",sourcePos.asLong());t.putLong("destinationPos",destinationPos.asLong());t.putInt("phase",phase.ordinal());t.putInt("reason",reason);t.putInt("progress",progress);t.putInt("energyRemaining",energyRemaining);t.putInt("coolingRemaining",coolingRemaining);t.putInt("waterMb",waterMb);t.putInt("count",cargo.getCount());return t;}
    public CompoundTag save(HolderLookup.Provider lookup){var t=summary();if(receiveEnergy!=null)t.putInt("receiveEnergy",receiveEnergy);t.putUUID("channel",channel);t.putUUID("owner",owner);t.putUUID("refundNode",refundNode);t.putInt("energyPerCycle",energyPerCycle);t.putInt("coolingPerCycle",coolingPerCycle);t.putLong("lastTick",lastTick);if(!cargo.isEmpty())t.put("cargo",cargo.save(lookup));return t;}
    public static Optional<CargoJob> load(CompoundTag t,HolderLookup.Provider lookup){
        if(!t.hasUUID("id")||!t.hasUUID("channel")||!t.hasUUID("owner")||!t.hasUUID("sourceNode")||!t.hasUUID("destinationNode"))return Optional.empty();
        var source=ResourceLocation.tryParse(t.getString("sourceDimension"));var destination=ResourceLocation.tryParse(t.getString("destinationDimension"));int power=t.getInt("energyPerCycle"),cooling=t.getInt("coolingPerCycle");
        if(source==null||destination==null||power<1||power>64000||cooling<0||cooling>1000)return Optional.empty();
        var job=new CargoJob(t.getUUID("id"),t.getUUID("channel"),t.getUUID("owner"),t.getUUID("sourceNode"),t.getUUID("destinationNode"),source,BlockPos.of(t.getLong("sourcePos")),destination,BlockPos.of(t.getLong("destinationPos")),ItemStack.parseOptional(lookup,t.getCompound("cargo")),Math.clamp(t.getInt("waterMb"),0,4000),power,cooling,t.getLong("lastTick"));
        if(t.contains("receiveEnergy"))job.receiveEnergy=t.getInt("receiveEnergy");
        job.refundNode=t.hasUUID("refundNode")?t.getUUID("refundNode"):job.sourceNode;job.progress=Math.clamp(t.getInt("progress"),0,DURATION);job.energyRemaining=Math.clamp(t.getInt("energyRemaining"),0,power*(DURATION-job.progress));job.coolingRemaining=Math.clamp(t.getInt("coolingRemaining"),0,cooling*(DURATION-job.progress));job.phase=Phase.values()[Math.clamp(t.getInt("phase"),0,Phase.values().length-1)];job.reason=Math.clamp(t.getInt("reason"),0,LIMIT_REACHED);
        // Keep recoverable physical contents if a saved phase is inconsistent; never treat it as disposable history.
        if((job.phase==Phase.DELIVERED||job.phase==Phase.RETURNED)&&job.holdsResources()){job.phase=Phase.REFUND_PENDING;job.reason=REFUND_PENDING;}
        return Optional.of(job);
    }
}
