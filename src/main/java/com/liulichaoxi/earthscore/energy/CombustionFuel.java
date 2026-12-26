package com.liulichaoxi.earthscore.energy;

import com.liulichaoxi.earthscore.geology.FluidKind;
import com.liulichaoxi.earthscore.machine.MachineKind;
import com.liulichaoxi.earthscore.registry.ModContent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;

/** One fuel value shared by fluid intake and its 1000 mB filled can. */
public final class CombustionFuel {
    public static int output(MachineKind machine){return machine==MachineKind.TURBINE_GENERATOR?12000:1200;}
    public static int batch(MachineKind machine){return machine==MachineKind.TURBINE_GENERATOR?150:25;}
    public static long fluidEnergy(FluidKind fluid,int amount,MachineKind machine){
        int perMb=switch(fluid){case OIL->192;case NATURAL_GAS->288;default->0;};
        if(machine==MachineKind.TURBINE_GENERATOR)perMb=perMb*5/3;
        return (long)perMb*amount;
    }
    public static long itemEnergy(ItemStack item,MachineKind machine){
        if(item.is(ModContent.OIL_CAN))return fluidEnergy(FluidKind.OIL,1000,machine);
        if(item.is(ModContent.GAS_CAN))return fluidEnergy(FluidKind.NATURAL_GAS,1000,machine);
        return (long)Math.max(0,item.getBurnTime(RecipeType.SMELTING))*(machine==MachineKind.TURBINE_GENERATOR?100:60);
    }
    private CombustionFuel(){}
}
