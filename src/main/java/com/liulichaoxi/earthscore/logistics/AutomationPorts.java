package com.liulichaoxi.earthscore.logistics;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import java.util.Arrays;

/** Per-world-face limits over the existing capability roles; legacy zero settings keep the original handlers. */
public final class AutomationPorts {
    public static final int FE=0,FLUID=1,ITEM=2,COUNT=18,DATA_START=224,ACTION_START=100;
    public static final int BOTH=0,INPUT=1,OUTPUT=2,CLOSED=3;
    private final int[] modes=new int[COUNT];
    public int value(int index){return index>=0&&index<COUNT?modes[index]:BOTH;}
    public int mode(int resource,Direction side){return side==null?BOTH:value(resource*6+side.ordinal());}
    public void cycle(int index){if(index>=0&&index<COUNT)modes[index]=(modes[index]+1)%4;}
    public void save(CompoundTag tag){if(Arrays.stream(modes).anyMatch(i->i!=BOTH))tag.putIntArray("automationPorts",modes);else tag.remove("automationPorts");}
    public void load(CompoundTag tag){Arrays.fill(modes,BOTH);int[] saved=tag.getIntArray("automationPorts");for(int i=0;i<Math.min(saved.length,COUNT);i++)if(saved[i]>=BOTH&&saved[i]<=CLOSED)modes[i]=saved[i];}
    private boolean input(int resource,Direction side){int mode=mode(resource,side);return mode==BOTH||mode==INPUT;}
    private boolean output(int resource,Direction side){int mode=mode(resource,side);return mode==BOTH||mode==OUTPUT;}
    public IEnergyStorage energy(IEnergyStorage original,Direction side){
        if(original==null||mode(FE,side)==CLOSED)return null;if(mode(FE,side)==BOTH)return original;
        return new IEnergyStorage(){
            public int receiveEnergy(int n,boolean simulate){return input(FE,side)?original.receiveEnergy(n,simulate):0;}
            public int extractEnergy(int n,boolean simulate){return output(FE,side)?original.extractEnergy(n,simulate):0;}
            public int getEnergyStored(){return original.getEnergyStored();}public int getMaxEnergyStored(){return original.getMaxEnergyStored();}
            public boolean canExtract(){return output(FE,side)&&original.canExtract();}public boolean canReceive(){return input(FE,side)&&original.canReceive();}
        };
    }
    public IItemHandler items(IItemHandler original,Direction side){
        if(original==null||mode(ITEM,side)==CLOSED)return null;if(mode(ITEM,side)==BOTH)return original;
        return new IItemHandler(){
            public int getSlots(){return original.getSlots();}public ItemStack getStackInSlot(int slot){return original.getStackInSlot(slot);}
            public ItemStack insertItem(int slot,ItemStack stack,boolean simulate){return input(ITEM,side)?original.insertItem(slot,stack,simulate):stack;}
            public ItemStack extractItem(int slot,int n,boolean simulate){return output(ITEM,side)?original.extractItem(slot,n,simulate):ItemStack.EMPTY;}
            public int getSlotLimit(int slot){return original.getSlotLimit(slot);}public boolean isItemValid(int slot,ItemStack stack){return input(ITEM,side)&&original.isItemValid(slot,stack);}
        };
    }
    public IFluidHandler fluids(IFluidHandler original,Direction side){
        if(original==null||mode(FLUID,side)==CLOSED)return null;if(mode(FLUID,side)==BOTH)return original;
        return new PipeNetworks.FluidBuffer(){
            public boolean balancesStorage(){return original instanceof PipeNetworks.FluidBuffer buffer&&buffer.balancesStorage();}
            public int protectedAmount(){return original instanceof PipeNetworks.FluidBuffer buffer?buffer.protectedAmount():0;}
            public int pipeFillTarget(){return original instanceof PipeNetworks.FluidBuffer buffer?buffer.pipeFillTarget():Integer.MAX_VALUE;}
            public int getTanks(){return original.getTanks();}public FluidStack getFluidInTank(int tank){return original.getFluidInTank(tank);}
            public int getTankCapacity(int tank){return original.getTankCapacity(tank);}public boolean isFluidValid(int tank,FluidStack stack){return input(FLUID,side)&&original.isFluidValid(tank,stack);}
            public int fill(FluidStack stack,FluidAction action){return input(FLUID,side)?original.fill(stack,action):0;}
            public FluidStack drain(FluidStack stack,FluidAction action){return output(FLUID,side)?original.drain(stack,action):FluidStack.EMPTY;}
            public FluidStack drain(int n,FluidAction action){return output(FLUID,side)?original.drain(n,action):FluidStack.EMPTY;}
        };
    }
}
