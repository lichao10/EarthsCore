package com.liulichaoxi.earthscore.registry;
import com.liulichaoxi.earthscore.EarthsCore;
import com.liulichaoxi.earthscore.materials.ProcessingRecipe;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;
public final class ModProcessing{
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS=DeferredRegister.create(Registries.RECIPE_SERIALIZER,EarthsCore.MODID);
    private static final DeferredRegister<RecipeType<?>> TYPES=DeferredRegister.create(Registries.RECIPE_TYPE,EarthsCore.MODID);
    public static final DeferredHolder<RecipeSerializer<?>,RecipeSerializer<ProcessingRecipe>> SERIALIZER=SERIALIZERS.register("processing",ProcessingRecipe.Serializer::new);
    public static final DeferredHolder<RecipeType<?>,RecipeType<ProcessingRecipe>> TYPE=TYPES.register("processing",()->new RecipeType<>(){public String toString(){return "earths_core:processing";}});
    public static void register(IEventBus bus){SERIALIZERS.register(bus);TYPES.register(bus);}
    private ModProcessing(){}
}
