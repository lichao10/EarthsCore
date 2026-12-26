package com.liulichaoxi.earthscore.materials;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;
public record ProcessingInput(String machine,ItemStack first,ItemStack second)implements RecipeInput{
    public ItemStack getItem(int slot){return switch(slot){case 0->first;case 1->second;default->throw new IndexOutOfBoundsException(slot);};}
    public int size(){return 2;}
}
