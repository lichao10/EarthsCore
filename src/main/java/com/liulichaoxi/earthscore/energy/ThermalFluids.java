package com.liulichaoxi.earthscore.energy;

import com.liulichaoxi.earthscore.geology.FluidKind;
import com.liulichaoxi.earthscore.registry.ModFluids;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import java.util.OptionalInt;
import java.util.Optional;

/** Explicit heat density in ordinary NeoForge fluid components. Unknown/corrupt carriers are never promoted to legacy heat. */
public final class ThermalFluids {
    public static final String KEY="earths_core_thermal";
    public static FluidStack hotWater(String source,int amount,int heatPerMb){
        if(source==null||source.isBlank()||source.length()>256||amount<=0||heatPerMb<1||heatPerMb>ThermalPlant.HOT_HEAT_PER_MB)throw new IllegalArgumentException("Invalid thermal carrier");
        var t=new CompoundTag();t.putInt("schemaVersion",1);t.putString("source",source);t.putInt("heatPerMb",heatPerMb);
        var root=new CompoundTag();root.put(KEY,t);var fluid=new FluidStack(ModFluids.fluid(FluidKind.HOT_WATER),amount);
        fluid.set(DataComponents.CUSTOM_DATA,CustomData.of(root));return fluid;
    }
    public static OptionalInt heatPerMb(FluidStack fluid){
        if(fluid.isEmpty()||fluid.getFluid()!=ModFluids.fluid(FluidKind.HOT_WATER))return OptionalInt.empty();
        var root=fluid.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        if(!root.contains(KEY))return OptionalInt.of((int)ThermalPlant.HOT_HEAT_PER_MB);
        if(!root.contains(KEY,Tag.TAG_COMPOUND))return OptionalInt.empty();var t=root.getCompound(KEY);
        if(!t.contains("schemaVersion",Tag.TAG_INT)||t.getInt("schemaVersion")!=1||!t.contains("source",Tag.TAG_STRING)
                ||t.getString("source").isBlank()||t.getString("source").length()>256||!t.contains("heatPerMb",Tag.TAG_INT)
                ||t.getInt("heatPerMb")<1||t.getInt("heatPerMb")>ThermalPlant.HOT_HEAT_PER_MB)return OptionalInt.empty();
        return OptionalInt.of(t.getInt("heatPerMb"));
    }
    public static Optional<String> source(FluidStack fluid){
        if(heatPerMb(fluid).isEmpty())return Optional.empty();var t=fluid.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        return t.contains(KEY,Tag.TAG_COMPOUND)?Optional.of(t.getCompound(KEY).getString("source")):Optional.empty();
    }
    /** A can preserves even unknown carrier payloads, rather than laundering them into untagged legacy heat. */
    public static void preserveInCan(FluidStack fluid,ItemStack can){
        if(fluid.getFluid()!=ModFluids.fluid(FluidKind.HOT_WATER))return;
        var source=fluid.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();if(!source.contains(KEY))return;
        var target=can.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();target.put(KEY,source.get(KEY).copy());can.set(DataComponents.CUSTOM_DATA,CustomData.of(target));
    }
    public static void restoreFromCan(ItemStack can,FluidStack fluid){
        if(fluid.getFluid()!=ModFluids.fluid(FluidKind.HOT_WATER))return;
        var source=can.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();if(!source.contains(KEY))return;
        var target=fluid.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();target.put(KEY,source.get(KEY).copy());fluid.set(DataComponents.CUSTOM_DATA,CustomData.of(target));
    }
    private ThermalFluids(){}
}
