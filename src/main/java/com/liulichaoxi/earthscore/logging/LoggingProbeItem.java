package com.liulichaoxi.earthscore.logging;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import java.util.*;

/** Future-engineering logging tool; its identity survives normal item movement and machine saves. */
public final class LoggingProbeItem extends Item {
    public static final int DURABILITY=128;
    public static final String ID_TAG="earths_core_logging_probe";
    public LoggingProbeItem(){super(new Properties().durability(DURABILITY));}
    public static boolean usable(ItemStack stack){
        return !stack.isEmpty()&&stack.getCount()==1&&stack.getItem() instanceof LoggingProbeItem
                &&stack.getMaxDamage()>0&&stack.getDamageValue()<stack.getMaxDamage()
                &&!stack.has(DataComponents.UNBREAKABLE);
    }
    /** Reading a candidate never assigns an identity or changes any item component. */
    public static Optional<UUID> identity(ItemStack stack){
        if(stack.isEmpty()||!(stack.getItem() instanceof LoggingProbeItem))return Optional.empty();
        var tag=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        return tag.hasUUID(ID_TAG)?Optional.of(tag.getUUID(ID_TAG)):Optional.empty();
    }
    /** Call only in the successful start transaction; unrelated custom data and every other component survive. */
    static void identify(ItemStack stack,UUID id){
        if(!usable(stack)||identity(stack).filter(value->!value.equals(id)).isPresent())throw new IllegalArgumentException("Logging tool identity changed");
        var tag=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();tag.putUUID(ID_TAG,id);stack.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));
    }
    /** Exact instrument wear, with no random unbreaking roll or creative-player exemption. */
    static void wear(ItemStack stack){
        if(!usable(stack))throw new IllegalStateException("Logging tool became unusable after preflight");
        int damage=stack.getDamageValue()+WellLogRun.POINT_WEAR;
        if(damage>=stack.getMaxDamage())stack.shrink(1);else stack.set(DataComponents.DAMAGE,damage);
    }
}
