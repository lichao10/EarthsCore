package com.liulichaoxi.earthscore.datagen;

import com.mojang.serialization.JsonOps;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.*;
import net.minecraft.world.item.crafting.Recipe;

/** Existing crafting, cooking and custom processing recipes pass real registered codecs and RecipeOutput. */
final class EarthsCoreRecipes extends RecipeProvider {
    private final DefinitionCatalog definitions;
    EarthsCoreRecipes(PackOutput output,CompletableFuture<HolderLookup.Provider> registries,DefinitionCatalog definitions){
        super(output,registries);this.definitions=definitions;
    }
    @Override protected void buildRecipes(RecipeOutput output,HolderLookup.Provider registries){
        var ops=registries.createSerializationContext(JsonOps.INSTANCE);
        definitions.entries("recipes").forEach((id,json)->{
            if(json.has("neoforge:conditions"))throw new IllegalArgumentException("Conditional recipe needs an explicit condition-aware definition: "+id);
            var recipe=Recipe.CODEC.parse(ops,json).getOrThrow(message->new IllegalArgumentException("Invalid recipe "+id+": "+message));
            output.accept(id,recipe,null);
        });
    }
}
