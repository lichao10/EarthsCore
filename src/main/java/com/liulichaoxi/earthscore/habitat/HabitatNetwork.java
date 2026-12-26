package com.liulichaoxi.earthscore.habitat;

import com.liulichaoxi.earthscore.machine.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import java.util.*;

/** Loaded controller index, rebuilt by real device ticks, never a chunk-loading service. */
public final class HabitatNetwork {
    private static final Map<ServerLevel,Set<BlockPos>> INDEX=new WeakHashMap<>();
    public static void register(MachineBlockEntity m){var entries=INDEX.computeIfAbsent(m.serverLevel(),k->new HashSet<>());if(entries.size()<4096)entries.add(m.getBlockPos().immutable());}
    public static void remove(MachineBlockEntity m){var entries=INDEX.get(m.serverLevel());if(entries!=null)entries.remove(m.getBlockPos());}
    public static boolean protects(ServerPlayer player) {
        var level=player.serverLevel();var entries=INDEX.get(level);if(entries==null)return false;
        for(var pos:entries) {
            if(Math.abs(pos.getX()-player.getBlockX())>HabitatRoom.RADIUS||Math.abs(pos.getY()-player.getBlockY())>HabitatRoom.RADIUS||Math.abs(pos.getZ()-player.getBlockZ())>HabitatRoom.RADIUS||!level.isLoaded(pos))continue;
            if(level.getBlockEntity(pos) instanceof MachineBlockEntity m&&m.kind()==MachineKind.HABITAT_CONTROLLER&&m.habitat.protects(player))return true;
        }
        return false;
    }
    private HabitatNetwork(){}
}
