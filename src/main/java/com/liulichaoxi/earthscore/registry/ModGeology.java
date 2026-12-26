package com.liulichaoxi.earthscore.registry;

import com.liulichaoxi.earthscore.geology.MineralPlacement;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;

public final class ModGeology {
    private static final DeferredRegister<com.mojang.serialization.MapCodec<? extends net.minecraft.world.level.chunk.ChunkGenerator>> GENERATORS=DeferredRegister.create(Registries.CHUNK_GENERATOR,"earths_core");
    static{GENERATORS.register("deep_slice",()->com.liulichaoxi.earthscore.world.DeepSliceChunkGenerator.CODEC);}
    private static final DeferredRegister<PlacementModifierType<?>> TYPES=DeferredRegister.create(Registries.PLACEMENT_MODIFIER_TYPE,"earths_core");
    public static final DeferredHolder<PlacementModifierType<?>,PlacementModifierType<MineralPlacement>> MINERAL_PLACEMENT=TYPES.register("mineral_region",()->()->MineralPlacement.CODEC);
    public static void register(IEventBus bus){TYPES.register(bus);GENERATORS.register(bus);}
    private ModGeology(){}
}
