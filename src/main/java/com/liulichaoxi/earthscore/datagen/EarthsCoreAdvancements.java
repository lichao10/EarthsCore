package com.liulichaoxi.earthscore.datagen;

import com.mojang.serialization.JsonOps;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.*;
import java.util.concurrent.CompletableFuture;

/** Vanilla codecs validate both the authored milestone and the generated resource. */
final class EarthsCoreAdvancements implements DataProvider {
    private final PackOutput.PathProvider paths;
    private final CompletableFuture<HolderLookup.Provider> lookup;
    private final DefinitionCatalog definitions;
    EarthsCoreAdvancements(PackOutput output,CompletableFuture<HolderLookup.Provider> lookup,DefinitionCatalog definitions){
        paths=output.createPathProvider(PackOutput.Target.DATA_PACK,"advancement");this.lookup=lookup;this.definitions=definitions;
    }
    @Override public CompletableFuture<?> run(CachedOutput cache){return lookup.thenCompose(registries->{
        // Vanilla ItemPredicate.Builder.of(tag) creates these named references too.
        // Bind only authored item-tag identities; their members remain validated by the native tag provider.
        definitions.entries("item_tags").keySet().forEach(id->net.minecraft.core.registries.BuiltInRegistries.ITEM.getOrCreateTag(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,id)));
        var ops=registries.createSerializationContext(JsonOps.INSTANCE);
        return CompletableFuture.allOf(definitions.entries("advancements").entrySet().stream().map(row->{
            var value=Advancement.CODEC.parse(ops,row.getValue()).getOrThrow();
            return DataProvider.saveStable(cache,registries,Advancement.CODEC,value,paths.json(row.getKey()));
        }).toArray(CompletableFuture[]::new));
    });}
    @Override public String getName(){return "Earth's Core certified expedition milestones";}
}
