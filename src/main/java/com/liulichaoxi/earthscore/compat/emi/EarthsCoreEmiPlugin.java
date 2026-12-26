package com.liulichaoxi.earthscore.compat.emi;

import com.liulichaoxi.earthscore.EarthsCore;
import com.liulichaoxi.earthscore.client.UiText;
import com.liulichaoxi.earthscore.client.UiTheme;
import com.liulichaoxi.earthscore.machine.MachineKind;
import com.liulichaoxi.earthscore.materials.ManufacturingCatalogue;
import com.liulichaoxi.earthscore.materials.ProcessingRecipe;
import com.liulichaoxi.earthscore.registry.ModContent;
import com.liulichaoxi.earthscore.registry.ModProcessing;
import dev.emi.emi.api.*;
import dev.emi.emi.api.recipe.*;
import dev.emi.emi.api.stack.*;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import java.util.*;

/** EMI discovers this optional client entrypoint; common mod bootstrap never references EMI types. */
@EmiEntrypoint
public final class EarthsCoreEmiPlugin implements EmiPlugin {
    public static final Map<MachineKind,EmiRecipeCategory> CATEGORIES;
    static {
        var categories=new EnumMap<MachineKind,EmiRecipeCategory>(MachineKind.class);
        for(var kind:MachineKind.values())if(kind.processing())categories.put(kind,new Category(kind));
        CATEGORIES=Collections.unmodifiableMap(categories);
    }
    private static ResourceLocation id(String path){return ResourceLocation.fromNamespaceAndPath(EarthsCore.MODID,path);}
    private static final class Category extends EmiRecipeCategory {
        private final MachineKind machine;
        Category(MachineKind machine){super(id(machine.id()),EmiStack.of(ModContent.MACHINES.get(machine).get()));this.machine=machine;}
        @Override public Component getName(){return Component.translatable("block.earths_core."+machine.id());}
    }
    @Override public void register(EmiRegistry registry){
        CATEGORIES.forEach((machine,category)->{
            registry.addCategory(category);
            registry.addWorkstation(category,EmiStack.of(ModContent.MACHINES.get(machine).get()));
        });
        registry.addWorkstation(VanillaEmiRecipeCategories.SMELTING,EmiStack.of(ModContent.MACHINES.get(MachineKind.ELECTRIC_FURNACE).get()));
        for(var holder:registry.getRecipeManager().getAllRecipesFor(ModProcessing.TYPE.get())){
            var recipe=holder.value();
            CATEGORIES.entrySet().stream().filter(e->e.getKey().id().equals(recipe.machine())).findFirst()
                    .ifPresent(e->registry.addRecipe(new Display(holder.id(),recipe,e.getValue())));
        }
        ModContent.CORES.values().forEach(core->info(registry,core.get()));
        info(registry,ModContent.INDUSTRIAL_MATERIALS.get("geological_report").get());
        info(registry,ModContent.DEEP_MATERIALS.get("oxygen_cell").get());
    }
    private static void info(EmiRegistry registry,Item item){
        registry.addRecipe(new EmiInfoRecipe(List.of(EmiStack.of(item)),List.of(ManufacturingCatalogue.acquisition(item)),id("/acquisition/"+BuiltInRegistries.ITEM.getKey(item).getPath())));
    }
    public record Display(ResourceLocation id,ProcessingRecipe recipe,EmiRecipeCategory category) implements EmiRecipe {
        public static final int WIDTH=144,HEIGHT=136;
        @Override public EmiRecipeCategory getCategory(){return category;}
        @Override public ResourceLocation getId(){return id;}
        @Override public List<EmiIngredient> getInputs(){return recipe.ingredients().stream().map(EmiIngredient::of).toList();}
        @Override public List<EmiStack> getOutputs(){return List.of(EmiStack.of(recipe.result()));}
        @Override public int getDisplayWidth(){return WIDTH;}
        @Override public int getDisplayHeight(){return HEIGHT;}
        public static List<Component> conditions(ProcessingRecipe recipe){
            var text=new ArrayList<Component>();
            text.add(Component.translatable("gui.earths_core.ledger_process_cost",recipe.energy(),recipe.time()));
            text.add(Component.translatable("gui.earths_core.ledger_fe_multiplier"));
            if(recipe.temperature()>0)text.add(Component.literal(recipe.temperature()+" °C / "+String.format(Locale.ROOT,"%.1f GPa",recipe.pressure()/1000.0)));
            if(recipe.fieldAnalysis())text.add(Component.translatable("gui.earths_core.recipe_field_analysis"));
            return List.copyOf(text);
        }
        public static List<FormattedCharSequence> lines(ProcessingRecipe recipe){
            var result=new ArrayList<FormattedCharSequence>();
            for(var text:conditions(recipe))result.addAll(UiText.lines(Minecraft.getInstance().font,text.getString(),WIDTH-16));
            return List.copyOf(result);
        }
        @Override public void addWidgets(WidgetHolder widgets){
            int height=widgets.getHeight();
            widgets.addDrawable(0,0,WIDTH,height,(g,x,y,delta)->{
                g.fill(0,0,WIDTH,height,0xff343c3b);g.fill(2,2,WIDTH-2,height-2,UiTheme.PAPER);g.fill(2,2,WIDTH-2,5,UiTheme.AMBER);
                g.drawString(Minecraft.getInstance().font,"→",91,18,UiTheme.INK,false);
            });
            var inputs=getInputs();for(int i=0;i<inputs.size();i++)widgets.addSlot(inputs.get(i),6+i*25,13);
            widgets.addSlot(getOutputs().getFirst(),116,13).recipeContext(this);
            int y=43;for(var line:lines(recipe)){if(y+9>height-4)break;widgets.addText(line,8,y,UiTheme.INK,false);y+=10;}
            widgets.addTooltipText(conditions(recipe),2,40,WIDTH-4,Math.max(0,height-42));
        }
    }
}
