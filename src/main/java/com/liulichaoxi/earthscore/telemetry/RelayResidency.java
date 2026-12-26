package com.liulichaoxi.earthscore.telemetry;

import com.liulichaoxi.earthscore.EarthsCore;
import com.liulichaoxi.earthscore.machine.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.common.world.chunk.*;
import java.util.*;

/** Explicit prepaid player operation. Network queries never create tickets or load remote nodes. */
public final class RelayResidency {
    public static final int SECONDS=600,MAX_PER_LEVEL=32;
    public static final TicketController TICKETS=new TicketController(ResourceLocation.fromNamespaceAndPath(EarthsCore.MODID,"paid_relay_residency"),RelayResidency::validate);
    private static final Map<ServerLevel,Set<BlockPos>> OWNERS=new WeakHashMap<>();
    public static void register(RegisterTicketControllersEvent event){event.register(TICKETS);}
    public static boolean available(MachineKind kind){return kind==MachineKind.DEEP_RELAY||kind==MachineKind.MISSION_CONTROL||kind==MachineKind.HABITAT_CONTROLLER||kind==MachineKind.ROVER_DOCK||kind==MachineKind.DEEP_CARGO_PORT;}
    public static int fee(){return MachineBlockEntity.powerCost(12000);}
    private static Set<BlockPos> owners(ServerLevel level){return OWNERS.computeIfAbsent(level,k->new HashSet<>());}
    public static boolean active(MachineBlockEntity m){return owners(m.serverLevel()).contains(m.getBlockPos());}
    public static boolean room(MachineBlockEntity m){return active(m)||owners(m.serverLevel()).size()<MAX_PER_LEVEL;}
    public static boolean claim(MachineBlockEntity m){if(!room(m))return false;var p=m.getBlockPos().immutable();if(!owners(m.serverLevel()).add(p))return true;var chunk=new ChunkPos(p);for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)TICKETS.forceChunk(m.serverLevel(),p,chunk.x+x,chunk.z+z,true,true);return true;}
    public static void release(MachineBlockEntity m){var p=m.getBlockPos();if(!owners(m.serverLevel()).remove(p))return;var chunk=new ChunkPos(p);for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)TICKETS.forceChunk(m.serverLevel(),p,chunk.x+x,chunk.z+z,false,true);}
    private static void validate(ServerLevel level,TicketHelper helper){
        helper.getEntityTickets().keySet().forEach(helper::removeAllTickets);
        for(var entry:helper.getBlockTickets().entrySet()){
            var p=entry.getKey();var own=new ChunkPos(p);
            // Only explicitly saved ticket owners are loaded for validation, never arbitrary network neighbors.
            level.getChunk(p);
            if(!(level.getBlockEntity(p) instanceof MachineBlockEntity m)||!available(m.kind())||m.telemetry.leaseSeconds<=0||m.telemetry.leaseSeconds>SECONDS||m.telemetry.channel==null||!m.enabled()||m.telemetry.integrity<50||!m.telemetry.ratingSafe()||m.energy.getEnergyStored()<m.telemetry.powerCost()||m.tank.getFluidAmount()<m.telemetry.waterCost()||m.telemetry.waterCost()>0&&m.tank.getFluid().getFluid()!=net.minecraft.world.level.material.Fluids.WATER||owners(level).size()>=MAX_PER_LEVEL){helper.removeAllTickets(p);continue;}
            owners(level).add(p.immutable());for(long chunk:entry.getValue().ticking()){var c=new ChunkPos(chunk);if(Math.abs(c.x-own.x)>1||Math.abs(c.z-own.z)>1)helper.removeTicket(p,chunk,true);}for(long chunk:entry.getValue().nonTicking())helper.removeTicket(p,chunk,false);
        }
        if(!helper.getBlockTickets().isEmpty())EarthsCore.LOGGER.info("PAID_RESIDENCY_RELOAD_VALIDATED: {} valid player-paid owners in {}",owners(level).size(),level.dimension().location());
    }
    private RelayResidency(){}
}
