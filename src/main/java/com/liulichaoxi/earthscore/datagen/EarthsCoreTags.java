package com.liulichaoxi.earthscore.datagen;

import com.liulichaoxi.earthscore.EarthsCore;
import com.mojang.serialization.JsonOps;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.*;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.TagsProvider;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.*;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

/** Native tag validation resolves required members, optional entries, nested tags and replace/remove semantics. */
final class EarthsCoreTags<T> extends TagsProvider<T> {
    private final DefinitionCatalog definitions;
    private final String category;
    EarthsCoreTags(PackOutput output,ResourceKey<? extends Registry<T>> registry,CompletableFuture<HolderLookup.Provider> lookup,
                  ExistingFileHelper existing,DefinitionCatalog definitions,String category){
        super(output,registry,lookup,EarthsCore.MODID,existing);this.definitions=definitions;this.category=category;
    }
    @Override protected void addTags(HolderLookup.Provider lookup){
        definitions.entries(category).forEach((id,json)->{
            var file=TagFile.CODEC.parse(JsonOps.INSTANCE,json).getOrThrow(message->new IllegalArgumentException("Invalid tag "+id+": "+message));
            var builder=getOrCreateRawBuilder(TagKey.create(registryKey,id)).replace(file.replace());
            file.entries().forEach(builder::add);file.remove().forEach(builder::remove);
        });
    }
}
