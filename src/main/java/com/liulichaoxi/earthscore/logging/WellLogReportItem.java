package com.liulichaoxi.earthscore.logging;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import java.util.List;

/** The item carries a reference; the server supplies the acquired, paid record on every reading. */
public final class WellLogReportItem extends Item {
    public WellLogReportItem(){super(new Properties().stacksTo(1));}
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        var stack=player.getItemInHand(hand);
        if(player instanceof ServerPlayer server){
            var run=WellLoggingRuntime.resolveReport(server.serverLevel(),stack);
            if(run.isEmpty())server.displayClientMessage(Component.translatable("gui.earths_core.logging_state_24"),true);
            else WellLogReportNetwork.open(server,run.get());
        }
        return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
    }
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> tooltip,TooltipFlag flag){
        tooltip.add(Component.translatable("tooltip.earths_core.well_log_report"));
    }
}
