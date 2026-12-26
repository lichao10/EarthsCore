package com.liulichaoxi.earthscore.materials;

import com.liulichaoxi.earthscore.EarthsCore;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import java.util.*;

/** Public synchronized recipes only; no inventory, geology or hidden research queries. */
public final class ManufacturingCatalogue {
    public enum Kind {CRAFTING,COOKING,PROCESSING}
    public record Entry(ResourceLocation id,ItemStack result,List<Ingredient> inputs,int width,int height,Kind kind,String station,int energy,int time,int temperature,int pressure,boolean fieldAnalysis,boolean shapeless){
        public Entry{result=result.copy();inputs=List.copyOf(inputs);}
        public Component stationName(){return Component.translatable((station.startsWith("minecraft:")?"block.minecraft.":"block.earths_core.")+station.substring(station.indexOf(':')+1));}
        public boolean makes(Item item){return result.is(item);}
        public boolean modRecipe(){return id.getNamespace().equals(EarthsCore.MODID)||BuiltInRegistries.ITEM.getKey(result.getItem()).getNamespace().equals(EarthsCore.MODID);}
        public boolean uses(Item item){return inputs.stream().anyMatch(i->i.test(new ItemStack(item)));}
        public String searchText(){var s=new StringBuilder(id.toString()).append(' ').append(result.getHoverName().getString()).append(' ').append(BuiltInRegistries.ITEM.getKey(result.getItem())).append(' ').append(stationName().getString()).append(' ').append(station);for(var in:inputs)for(var stack:in.getItems())s.append(' ').append(stack.getHoverName().getString()).append(' ').append(BuiltInRegistries.ITEM.getKey(stack.getItem()));return s.toString().toLowerCase(Locale.ROOT);}
    }
    public static List<Entry> entries(Level level){
        var result=new ArrayList<Entry>();for(var holder:level.getRecipeManager().getRecipes()){
            var recipe=holder.value();var output=recipe.getResultItem(level.registryAccess());if(output.isEmpty())continue;
            if(recipe instanceof ProcessingRecipe r)result.add(new Entry(holder.id(),output,r.ingredients(),2,1,Kind.PROCESSING,r.machine(),r.energy(),r.time(),r.temperature(),r.pressure(),r.fieldAnalysis(),false));
            else if(recipe instanceof ShapedRecipe r)result.add(new Entry(holder.id(),output,r.getIngredients(),r.getWidth(),r.getHeight(),Kind.CRAFTING,"minecraft:crafting_table",0,0,0,0,false,false));
            else if(recipe instanceof ShapelessRecipe r)result.add(new Entry(holder.id(),output,r.getIngredients(),3,(r.getIngredients().size()+2)/3,Kind.CRAFTING,"minecraft:crafting_table",0,0,0,0,false,true));
            else if(recipe instanceof AbstractCookingRecipe r&&(r.getType()==RecipeType.SMELTING||r.getType()==RecipeType.BLASTING))result.add(new Entry(holder.id(),output,r.getIngredients(),1,1,Kind.COOKING,r.getType()==RecipeType.BLASTING?"minecraft:blast_furnace":"minecraft:furnace",0,r.getCookingTime(),0,0,false,false));
        }
        result.sort(Comparator.comparing(e->e.id.toString()));return List.copyOf(result);
    }
    public static Component acquisition(Item item){
        var c=com.liulichaoxi.earthscore.registry.ModContent.CORES;if(c.values().stream().anyMatch(v->v.get()==item))return Component.translatable("gui.earths_core.ledger_source_core");
        if(item==com.liulichaoxi.earthscore.registry.ModContent.INDUSTRIAL_MATERIALS.get("geological_report").get())return Component.translatable("gui.earths_core.ledger_source_report");
        if(item==com.liulichaoxi.earthscore.registry.ModContent.DEEP_MATERIALS.get("oxygen_cell").get())return Component.translatable("gui.earths_core.ledger_source_oxygen");
        String id=BuiltInRegistries.ITEM.getKey(item).getPath();if(id.endsWith("_can")&&!id.equals("empty_can")&&!id.equals("lubricant_can"))return Component.translatable("gui.earths_core.ledger_source_fluid");
        if(id.endsWith("_raw")||id.startsWith("raw_")||id.endsWith("_ore")||item==Items.COAL||item==Items.REDSTONE||item==Items.DIAMOND)return Component.translatable("gui.earths_core.ledger_source_mining");
        return Component.translatable("gui.earths_core.ledger_source_other");
    }
    private ManufacturingCatalogue(){}
}
