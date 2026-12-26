package com.liulichaoxi.earthscore.energy;

import com.liulichaoxi.earthscore.geology.*;
import com.liulichaoxi.earthscore.registry.ModFluids;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.fluids.FluidStack;

/** Conserved water-equivalent volumes; standard fluid components carry the measured composition. */
public final class ProductionFluids {
    public record Mix(int oil,int gas,boolean brine){
        public Mix{if(oil<0||gas<0||oil+gas>100)throw new IllegalArgumentException("Invalid production composition");}
        public int water(){return 100-oil-gas;}
    }
    public static FluidStack mixture(Reservoir reservoir,double remainingFraction,int amount){
        int water=Math.clamp(20+(int)(40*(1-Math.clamp(remainingFraction,0,1))),20,60),hydrocarbons=100-water;
        int gas=reservoir.fluid()==FluidKind.NATURAL_GAS?hydrocarbons:hydrocarbons*3/16;
        int oil=reservoir.fluid()==FluidKind.OIL?hydrocarbons-gas:0;
        var tag=new CompoundTag();tag.putInt("oil",oil);tag.putInt("gas",gas);tag.putBoolean("brine",reservoir.topMetres()>=1500);
        var fluid=new FluidStack(ModFluids.fluid(FluidKind.WELL_FLUID),amount);fluid.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));return fluid;
    }
    public static Mix composition(FluidStack fluid){
        var custom=fluid.get(DataComponents.CUSTOM_DATA);if(custom==null)return new Mix(65,15,false);var tag=custom.copyTag();
        try{return new Mix(tag.getInt("oil"),tag.getInt("gas"),tag.getBoolean("brine"));}catch(IllegalArgumentException ignored){return new Mix(65,15,false);}
    }
    public static FluidStack[] separate(FluidStack feed,int amount){
        var mix=composition(feed);int oil=amount*mix.oil()/100,gas=amount*mix.gas()/100;
        return new FluidStack[]{new FluidStack(ModFluids.fluid(FluidKind.OIL),oil),new FluidStack(ModFluids.fluid(FluidKind.NATURAL_GAS),gas),new FluidStack(ModFluids.fluid(mix.brine()?FluidKind.BRINE:FluidKind.FORMATION_WATER),amount-oil-gas)};
    }
    private ProductionFluids(){}
}
