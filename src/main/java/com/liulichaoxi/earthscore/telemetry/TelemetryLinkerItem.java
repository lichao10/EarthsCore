package com.liulichaoxi.earthscore.telemetry;

import com.liulichaoxi.earthscore.machine.MachineBlockEntity;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import java.util.UUID;

/** A physical server-created channel token, shareable by handing the item to a teammate. */
public final class TelemetryLinkerItem extends Item {
    public TelemetryLinkerItem(){super(new Properties().stacksTo(1));}
    @Override public net.minecraft.world.InteractionResultHolder<ItemStack> use(net.minecraft.world.level.Level world,net.minecraft.world.entity.player.Player player,net.minecraft.world.InteractionHand hand){var stack=player.getItemInHand(hand);if(!player.isShiftKeyDown())return net.minecraft.world.InteractionResultHolder.pass(stack);if(world instanceof ServerLevel level){var id=TelemetryData.get(level).createChannel(player.getUUID());if(id==null)return net.minecraft.world.InteractionResultHolder.fail(stack);var tag=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();tag.putUUID("earths_core_channel",id);stack.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));player.displayClientMessage(Component.translatable("message.earths_core.telemetry_new_channel",id.toString().substring(0,8)),true);}return net.minecraft.world.InteractionResultHolder.sidedSuccess(stack,world.isClientSide);}
    @Override public InteractionResult useOn(UseOnContext context){
        if(context.getLevel().isClientSide)return InteractionResult.SUCCESS;var player=context.getPlayer();if(player==null||!(context.getLevel() instanceof ServerLevel level)||!level.mayInteract(player,context.getClickedPos()))return InteractionResult.PASS;
        if(!(level.getBlockEntity(context.getClickedPos()) instanceof MachineBlockEntity machine)||!machine.kind().telemetry())return InteractionResult.PASS;
        var data=TelemetryData.get(level);var stack=context.getItemInHand();var custom=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();UUID channel=custom.hasUUID("earths_core_channel")?custom.getUUID("earths_core_channel"):null;
        if(channel==null||player.isShiftKeyDown()&&!data.exists(channel)){channel=data.createChannel(player.getUUID());if(channel==null)return InteractionResult.FAIL;custom.putUUID("earths_core_channel",channel);stack.set(DataComponents.CUSTOM_DATA,CustomData.of(custom));}
        // Possessing this channel's physical token is the deliberate sharing operation.
        // A token from another channel cannot grant access to the machine's current channel.
        if(channel.equals(machine.telemetry.channel)&&data.exists(channel)&&!data.grant(channel,player.getUUID()))return InteractionResult.FAIL;
        if(!machine.telemetry.link(player,channel)){player.displayClientMessage(Component.translatable("message.earths_core.telemetry_link_denied"),true);return InteractionResult.FAIL;}
        player.displayClientMessage(Component.translatable("message.earths_core.telemetry_linked",channel.toString().substring(0,8)),true);return InteractionResult.SUCCESS;
    }
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,java.util.List<Component> tooltip,TooltipFlag flag){var tag=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();tooltip.add(Component.translatable(tag.hasUUID("earths_core_channel")?"tooltip.earths_core.telemetry_channel":"tooltip.earths_core.telemetry_new",tag.hasUUID("earths_core_channel")?tag.getUUID("earths_core_channel").toString().substring(0,8):""));}
}
