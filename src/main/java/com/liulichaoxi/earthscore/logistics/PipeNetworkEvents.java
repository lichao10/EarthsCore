package com.liulichaoxi.earthscore.logistics;
import com.liulichaoxi.earthscore.EarthsCore;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
/** Chunk transitions invalidate only ephemeral topology; no chunks or block entities are retained. */
@EventBusSubscriber(modid=EarthsCore.MODID)
public final class PipeNetworkEvents {
    @SubscribeEvent public static void load(ChunkEvent.Load event){if(event.getLevel() instanceof ServerLevel level)PipeNetworks.invalidateTopology(level);}
    @SubscribeEvent public static void unload(ChunkEvent.Unload event){if(event.getLevel() instanceof ServerLevel level)PipeNetworks.invalidateTopology(level);}
    private PipeNetworkEvents(){}
}
