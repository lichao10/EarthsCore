package com.liulichaoxi.earthscore.robotics;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;

/** The single physical packed vehicle retains its UUID, actual budget, protection, bit and cargo. */
public final class PressureRoverItem extends Item {
    public PressureRoverItem(){super(new Properties().stacksTo(1));}
    public static CompoundTag contents(ItemStack stack){return stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getCompound("earths_core_rover");}
    public static int coolantAmount(ItemStack stack){return Math.clamp(contents(stack).getCompound("coolant").getCompound("Fluid").getInt("amount"),0,8000);}
    @Override public void appendHoverText(ItemStack stack,TooltipContext c,java.util.List<Component> lines,TooltipFlag flags){lines.add(Component.translatable(stack.is(com.liulichaoxi.earthscore.registry.ModContent.CORE_SUBMERSIBLE)?"tooltip.earths_core.submersible":"tooltip.earths_core.rover"));var t=contents(stack);if(t.hasUUID("identity"))lines.add(Component.translatable("tooltip.earths_core.rover_packed",t.getInt("energy"),coolantAmount(stack),Math.round(t.getDouble("integrity"))));if(t.getBoolean("phaseLiner"))lines.add(Component.translatable("tooltip.earths_core.phase_liner"));}
}
