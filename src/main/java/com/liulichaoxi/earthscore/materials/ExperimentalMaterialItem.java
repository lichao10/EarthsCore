package com.liulichaoxi.earthscore.materials;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import java.util.List;

public final class ExperimentalMaterialItem extends Item {
    public ExperimentalMaterialItem(){super(new Properties());}
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> lines,TooltipFlag flag){
        lines.add(Component.translatable("item.earths_core.transition_assemblage.description"));
        var t=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getCompound("earths_core_experiment");
        if(t.getInt("version")==1&&t.hasUUID("analysis")){
            lines.add(Component.translatable("item.earths_core.transition_assemblage.conditions",t.getInt("temperature"),String.format(java.util.Locale.ROOT,"%.1f",t.getInt("pressure")/1000.0)));
            lines.add(Component.translatable("item.earths_core.transition_assemblage.source",t.getCompound("source").getInt("depth"),t.getUUID("analysis").toString().substring(0,8)));
        }
    }
}
