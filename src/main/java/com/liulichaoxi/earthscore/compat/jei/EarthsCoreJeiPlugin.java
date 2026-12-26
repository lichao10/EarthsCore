package com.liulichaoxi.earthscore.compat.jei;

import com.liulichaoxi.earthscore.EarthsCore;
import com.liulichaoxi.earthscore.client.UiText;
import com.liulichaoxi.earthscore.client.UiTheme;
import com.liulichaoxi.earthscore.machine.MachineKind;
import com.liulichaoxi.earthscore.materials.ManufacturingCatalogue;
import com.liulichaoxi.earthscore.materials.ProcessingRecipe;
import com.liulichaoxi.earthscore.registry.ModContent;
import com.liulichaoxi.earthscore.registry.ModProcessing;
import mezz.jei.api.*;
import mezz.jei.api.constants.*;
import mezz.jei.api.gui.builder.*;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.*;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import java.util.*;

/** Loaded solely by JEI's optional client plugin discovery; never referenced by the mod bootstrap. */
@JeiPlugin
public final class EarthsCoreJeiPlugin implements IModPlugin {
    public record Display(ResourceLocation id,ProcessingRecipe recipe){}
    public static final Map<MachineKind,RecipeType<Display>> TYPES;
    static {
        var types=new EnumMap<MachineKind,RecipeType<Display>>(MachineKind.class);
        for(var machine:MachineKind.values())if(machine.processing())types.put(machine,RecipeType.create(EarthsCore.MODID,machine.id(),Display.class));
        TYPES=Collections.unmodifiableMap(types);
    }
    @Override public ResourceLocation getPluginUid(){return ResourceLocation.fromNamespaceAndPath(EarthsCore.MODID,"processing");}
    @Override public void registerCategories(IRecipeCategoryRegistration registration){
        TYPES.forEach((machine,type)->registration.addRecipeCategories(new Category(machine,type,registration.getJeiHelpers().getGuiHelper())));
    }
    @Override public void registerRecipes(IRecipeRegistration registration){
        var level=Minecraft.getInstance().level;if(level==null)return;
        var synchronizedRecipes=level.getRecipeManager().getAllRecipesFor(ModProcessing.TYPE.get());
        TYPES.forEach((machine,type)->registration.addRecipes(type,synchronizedRecipes.stream().filter(r->r.value().machine().equals(machine.id())).map(r->new Display(r.id(),r.value())).toList()));
        ModContent.CORES.values().forEach(core->registration.addItemStackInfo(new ItemStack(core.get()),ManufacturingCatalogue.acquisition(core.get())));
        var report=ModContent.INDUSTRIAL_MATERIALS.get("geological_report").get();registration.addItemStackInfo(new ItemStack(report),ManufacturingCatalogue.acquisition(report));
        var oxygen=ModContent.DEEP_MATERIALS.get("oxygen_cell").get();registration.addItemStackInfo(new ItemStack(oxygen),ManufacturingCatalogue.acquisition(oxygen));
    }
    @Override public void registerRecipeCatalysts(IRecipeCatalystRegistration registration){
        TYPES.forEach((machine,type)->registration.addRecipeCatalysts(type,ModContent.MACHINES.get(machine).get()));
        registration.addRecipeCatalysts(RecipeTypes.SMELTING,ModContent.MACHINES.get(MachineKind.ELECTRIC_FURNACE).get());
    }
    public static final class Category implements IRecipeCategory<Display> {
        public static final int WIDTH=166,HEIGHT=136;
        private final MachineKind machine;private final RecipeType<Display> type;private final IDrawable icon;
        Category(MachineKind machine,RecipeType<Display> type,IGuiHelper helper){this.machine=machine;this.type=type;icon=helper.createDrawableItemStack(new ItemStack(ModContent.MACHINES.get(machine).get()));}
        @Override public RecipeType<Display> getRecipeType(){return type;}
        @Override public Component getTitle(){return Component.translatable("block.earths_core."+machine.id());}
        @Override public IDrawable getIcon(){return icon;}
        @Override public int getWidth(){return WIDTH;}
        @Override public int getHeight(){return HEIGHT;}
        @Override public ResourceLocation getRegistryName(Display display){return display.id();}
        @Override public void setRecipe(IRecipeLayoutBuilder builder,Display display,IFocusGroup focuses){
            var r=display.recipe();for(int i=0;i<r.ingredients().size();i++)builder.addSlot(RecipeIngredientRole.INPUT,12+i*25,14).addIngredients(r.ingredients().get(i));
            builder.addSlot(RecipeIngredientRole.OUTPUT,132,14).addItemStack(r.result());
        }
        public static List<net.minecraft.util.FormattedCharSequence> lines(ProcessingRecipe recipe){
            var font=Minecraft.getInstance().font;var lines=new ArrayList<net.minecraft.util.FormattedCharSequence>();
            for(var text:List.of(Component.translatable("gui.earths_core.ledger_process_cost",recipe.energy(),recipe.time()),Component.translatable("gui.earths_core.ledger_fe_multiplier")))lines.addAll(UiText.lines(font,text.getString(),WIDTH-16));
            if(recipe.temperature()>0)lines.addAll(UiText.lines(font,recipe.temperature()+" °C / "+String.format(Locale.ROOT,"%.1f GPa",recipe.pressure()/1000.0),WIDTH-16));
            if(recipe.fieldAnalysis())lines.addAll(UiText.lines(font,Component.translatable("gui.earths_core.recipe_field_analysis").getString(),WIDTH-16));
            return List.copyOf(lines);
        }
        @Override public void draw(Display display,IRecipeSlotsView slots,GuiGraphics g,double mouseX,double mouseY){
            g.fill(0,0,WIDTH,HEIGHT,0xff343c3b);g.fill(2,2,WIDTH-2,HEIGHT-2,UiTheme.PAPER);g.fill(2,2,WIDTH-2,5,UiTheme.AMBER);
            for(int i=0;i<display.recipe().ingredients().size();i++)g.fill(11+i*25,13,29+i*25,31,0xffb4b292);g.fill(131,13,149,31,0xffb4b292);
            g.drawString(Minecraft.getInstance().font,"→",87,18,UiTheme.INK,false);
            int y=43;for(var line:lines(display.recipe())){g.drawString(Minecraft.getInstance().font,line,8,y,UiTheme.INK,false);y+=10;}
        }
        @Override public void getTooltip(ITooltipBuilder tooltip,Display display,IRecipeSlotsView slots,double x,double y){
            if(y>=40){var r=display.recipe();tooltip.add(Component.translatable("gui.earths_core.ledger_process_cost",r.energy(),r.time()));tooltip.add(Component.translatable("gui.earths_core.ledger_fe_multiplier"));if(r.fieldAnalysis())tooltip.add(Component.translatable("gui.earths_core.recipe_field_analysis"));}
        }
    }
}
