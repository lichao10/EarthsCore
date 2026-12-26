package com.liulichaoxi.earthscore.client;

import com.liulichaoxi.earthscore.EarthsCore;
import com.liulichaoxi.earthscore.registry.ModContent;
import com.liulichaoxi.earthscore.survey.SampleProvenance;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid=EarthsCore.MODID,value=Dist.CLIENT)
public final class SampleTooltips {
    @SubscribeEvent public static void tooltip(ItemTooltipEvent event){
        var stack=event.getItemStack();if(!stack.is(ModContent.INDUSTRIAL_MATERIALS.get("geological_report"))&&ModContent.CORES.values().stream().noneMatch(stack::is))return;
        var origin=SampleProvenance.origin(stack);
        if(origin.isEmpty()){event.getToolTip().add(Component.translatable("tooltip.earths_core.sample_unknown").withStyle(ChatFormatting.GRAY));return;}
        var o=origin.get();event.getToolTip().add(Component.translatable("tooltip.earths_core.sample_source",Component.translatable("sample.earths_core.source."+o.source())).withStyle(ChatFormatting.AQUA));
        event.getToolTip().add(Component.translatable("tooltip.earths_core.sample_position",o.x(),o.z(),o.depth()).withStyle(ChatFormatting.GRAY));
        var path=o.dimension().getPath();var dimension=o.dimension().equals(net.minecraft.world.level.Level.OVERWORLD.location())?Component.translatable("realm.earths_core.surface"):o.dimension().getNamespace().equals(EarthsCore.MODID)&&java.util.Set.of("mantle","lower_mantle","outer_core","inner_core").contains(path)?Component.translatable("realm.earths_core."+path):Component.literal(o.dimension().toString());
        event.getToolTip().add(dimension.copy().withStyle(ChatFormatting.GRAY));
        if(o.well()!=null)event.getToolTip().add(Component.translatable("tooltip.earths_core.sample_well",o.well().toString().substring(0,8)).withStyle(ChatFormatting.GRAY));
    }
    private SampleTooltips(){}
}
