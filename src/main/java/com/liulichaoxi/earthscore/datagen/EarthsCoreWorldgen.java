package com.liulichaoxi.earthscore.datagen;

import com.mojang.serialization.*;
import java.util.Optional;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.dimension.*;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Actual dynamic registry bootstraps resolve cross-references before native datapack serialization. */
final class EarthsCoreWorldgen {
    static RegistrySetBuilder builder(DefinitionCatalog definitions){
        var builder=new RegistrySetBuilder();
        add(builder,Registries.BIOME,Biome.DIRECT_CODEC,"biomes",definitions);
        add(builder,Registries.CONFIGURED_FEATURE,ConfiguredFeature.DIRECT_CODEC,"configured_features",definitions);
        add(builder,Registries.PLACED_FEATURE,PlacedFeature.DIRECT_CODEC,"placed_features",definitions);
        add(builder,Registries.NOISE_SETTINGS,NoiseGeneratorSettings.DIRECT_CODEC,"noise_settings",definitions);
        add(builder,Registries.DIMENSION_TYPE,DimensionType.DIRECT_CODEC,"dimension_types",definitions);
        add(builder,Registries.LEVEL_STEM,LevelStem.CODEC,"dimensions",definitions);
        add(builder,NeoForgeRegistries.Keys.BIOME_MODIFIERS,BiomeModifier.DIRECT_CODEC,"biome_modifiers",definitions);
        return builder;
    }
    private static <T> void add(RegistrySetBuilder builder,ResourceKey<? extends Registry<T>> key,Codec<T> codec,String category,DefinitionCatalog definitions){
        builder.add(key,context->{
            // Decoding must use this bootstrap's lazy getters, including references to another
            // registry in the same batch. Encoding later uses the completed native registry lookup.
            var ops=RegistryOps.create(JsonOps.INSTANCE,new RegistryOps.RegistryInfoLookup(){
                @Override public <E> Optional<RegistryOps.RegistryInfo<E>> lookup(ResourceKey<? extends Registry<? extends E>> requested){
                    return Optional.of(new RegistryOps.RegistryInfo<>(new HolderOwner<>(){},context.lookup(requested),Lifecycle.stable()));
                }
            });
            definitions.entries(category).forEach((id,json)->{
                var value=codec.parse(ops,json).getOrThrow(message->new IllegalArgumentException("Invalid "+category+" "+id+": "+message));
                context.register(ResourceKey.create(key,id),value);
            });
        });
    }
    private EarthsCoreWorldgen(){}
}
