package com.liulichaoxi.earthscore.datagen;

import com.mojang.serialization.JsonOps;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.*;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.loot.*;

/** Decode and validate existing real loot without adding a new random-sequence identity to old tables. */
final class EarthsCoreLoot implements DataProvider {
    private final PackOutput.PathProvider paths;
    private final CompletableFuture<HolderLookup.Provider> lookup;
    private final DefinitionCatalog definitions;
    EarthsCoreLoot(PackOutput output,CompletableFuture<HolderLookup.Provider> lookup,DefinitionCatalog definitions){
        paths=output.createRegistryElementsPathProvider(Registries.LOOT_TABLE);this.lookup=lookup;this.definitions=definitions;
    }
    @Override public CompletableFuture<?> run(CachedOutput output){return lookup.thenCompose(registries->{
        var problems=new ProblemReporter.Collector();
        var context=new ValidationContext(problems,net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.ALL_PARAMS,registries.asGetterLookup());
        var ops=registries.createSerializationContext(JsonOps.INSTANCE);var tables=new TreeMap<net.minecraft.resources.ResourceLocation,LootTable>();
        definitions.entries("loot_tables").forEach((id,json)->{
            var table=LootTable.DIRECT_CODEC.parse(ops,json).getOrThrow(message->new IllegalArgumentException("Invalid loot "+id+": "+message));
            table.validate(context.setParams(table.getParamSet()).enterElement("{"+id+"}",ResourceKey.create(Registries.LOOT_TABLE,id)));tables.put(id,table);
        });
        if(!problems.get().isEmpty())throw new IllegalArgumentException("Loot validation failed: "+problems.get());
        return CompletableFuture.allOf(tables.entrySet().stream().map(e->DataProvider.saveStable(output,registries,LootTable.DIRECT_CODEC,e.getValue(),paths.json(e.getKey()))).toArray(CompletableFuture[]::new));
    });}
    @Override public String getName(){return "Earth's Core validated loot tables";}
}
