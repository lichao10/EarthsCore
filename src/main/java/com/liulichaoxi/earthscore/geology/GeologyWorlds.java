package com.liulichaoxi.earthscore.geology;

import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.event.level.LevelEvent;

/** Worldgen workers read a fixed version; they never open or mutate SavedData. */
public final class GeologyWorlds {
    private static final ConcurrentHashMap<ServerLevel,Integer> VERSIONS=new ConcurrentHashMap<>();
    public static void load(LevelEvent.Load event){if(event.getLevel() instanceof ServerLevel level){int version=GeologySavedData.get(level).generationVersion();VERSIONS.put(level,version);if(level.getChunkSource().getGenerator() instanceof com.liulichaoxi.earthscore.world.DeepSliceChunkGenerator slices)slices.configureGeology(version);}}
    public static void unload(LevelEvent.Unload event){if(event.getLevel() instanceof ServerLevel level)VERSIONS.remove(level);}
    public static int version(ServerLevel level){return VERSIONS.getOrDefault(level,1);}
    private GeologyWorlds(){}
}
