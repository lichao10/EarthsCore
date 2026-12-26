package com.liulichaoxi.earthscore.energy;

import com.liulichaoxi.earthscore.geology.FluidKind;
import com.liulichaoxi.earthscore.machine.*;
import com.liulichaoxi.earthscore.registry.ModFluids;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import java.util.*;

/** Separate source and working-water circuits. Heat units are an explicit gameplay approximation. */
public final class ThermalPlant {
    public static final long HOT_HEAT_PER_MB=18;
    public static final int STEAM_HEAT_PER_MB=40,EXHAUST_HEAT_PER_MB=20;
    private final MachineBlockEntity host;
    private final FluidTank[] auxiliary;
    public int state,heatInput,heatOutput,heatRejected,processed;
    public long totalHeatInput,totalHeatOutput,totalRejected,totalProcessed,totalElectrical;
    public ThermalPlant(MachineBlockEntity host){this.host=host;auxiliary=new FluidTank[tankCount()-1];for(int i=0;i<auxiliary.length;i++){final int index=i;auxiliary[i]=new FluidTank(MachineBlockEntity.TANK_CAPACITY,f->accepts(index+1,f)){@Override protected void onContentsChanged(){host.setChanged();}};}}
    public FluidTank tank(int index){return index==0?host.tank:auxiliary[index-1];}
    public int tankCount(){return switch(host.kind()){case HEAT_EXCHANGER,GAS_SEPARATOR->4;case COMPLETION_MANIFOLD->3;case STEAM_TURBINE,COOLING_TOWER,INJECTION_WELLHEAD->2;default->1;};}
    public boolean accepts(int index,FluidStack f){
        return switch(host.kind()){
            case COMPLETION_MANIFOLD->index==0?f.getFluid()==Fluids.WATER:index==1?f.getFluid()==ModFluids.fluid(FluidKind.BRINE):index==2&&f.getFluid()==ModFluids.fluid(FluidKind.WELL_FLUID);
            case INJECTION_WELLHEAD->f.getFluid()==Fluids.WATER;
            case HEAT_EXCHANGER->index==0?f.getFluid()==ModFluids.fluid(FluidKind.HOT_WATER):index==1||index==2?f.getFluid()==Fluids.WATER:index==3&&f.getFluid()==ModFluids.fluid(FluidKind.STEAM);
            case STEAM_TURBINE->f.getFluid()==ModFluids.fluid(index==0?FluidKind.STEAM:FluidKind.EXHAUST_STEAM);
            case COOLING_TOWER->index==0?f.getFluid()==ModFluids.fluid(FluidKind.EXHAUST_STEAM):f.getFluid()==Fluids.WATER;
            case GAS_SEPARATOR->index==0?f.getFluid()==ModFluids.fluid(FluidKind.WELL_FLUID)||f.getFluid()==ModFluids.fluid(FluidKind.OIL)||f.getFluid()==ModFluids.fluid(FluidKind.NATURAL_GAS):index==1?f.getFluid()==ModFluids.fluid(FluidKind.OIL):index==2?f.getFluid()==ModFluids.fluid(FluidKind.NATURAL_GAS):f.getFluid()==ModFluids.fluid(FluidKind.FORMATION_WATER)||f.getFluid()==ModFluids.fluid(FluidKind.BRINE);
            default->false;
        };
    }
    public void resetCycle(){heatInput=heatOutput=heatRejected=processed=0;state=0;}
    private boolean power(int amount){if(host.energy.getEnergyStored()<MachineBlockEntity.powerCost(amount)){state=1;return false;}return true;}
    private boolean room(int index,FluidStack fluid){return tank(index).fill(fluid,IFluidHandler.FluidAction.SIMULATE)==fluid.getAmount();}
    public void run(){
        if(!host.enabled())return;
        if(host.kind()==MachineKind.HEAT_EXCHANGER){
            if(!power(40))return;if(tank(0).isEmpty()){state=2;return;}
            var density=ThermalFluids.heatPerMb(tank(0).getFluid());if(density.isEmpty()){state=2;return;}
            int batch=ThermalFluids.source(tank(0).getFluid()).isPresent()?Math.min(200,tank(0).getFluidAmount()):200;
            if(tank(0).getFluidAmount()<batch){state=2;return;}
            int incomingHeat=batch*density.getAsInt(),steamAmount=incomingHeat*8/9/STEAM_HEAT_PER_MB;
            if(tank(1).getFluidAmount()<steamAmount){state=3;return;}
            var sourceReturn=new FluidStack(Fluids.WATER,batch);var steam=new FluidStack(ModFluids.fluid(FluidKind.STEAM),steamAmount);
            if(!room(2,sourceReturn)||!room(3,steam)){state=4;return;}
            tank(0).drain(batch,IFluidHandler.FluidAction.EXECUTE);tank(1).drain(steamAmount,IFluidHandler.FluidAction.EXECUTE);tank(2).fill(sourceReturn,IFluidHandler.FluidAction.EXECUTE);tank(3).fill(steam,IFluidHandler.FluidAction.EXECUTE);
            int power=MachineBlockEntity.powerCost(40);host.energy.consume(power);heatInput=incomingHeat;heatOutput=steamAmount*STEAM_HEAT_PER_MB;heatRejected=heatInput-heatOutput+power;processed=batch;state=5;
        }else if(host.kind()==MachineKind.STEAM_TURBINE){
            int amount=Math.min(100,Math.min(tank(0).getFluidAmount(),(MachineBlockEntity.ENERGY_CAPACITY-host.energy.getEnergyStored())/(STEAM_HEAT_PER_MB-EXHAUST_HEAT_PER_MB)));
            if(amount<=0){state=tank(0).isEmpty()?2:4;return;}var exhaust=new FluidStack(ModFluids.fluid(FluidKind.EXHAUST_STEAM),amount);if(!room(1,exhaust)){state=4;return;}
            tank(0).drain(amount,IFluidHandler.FluidAction.EXECUTE);tank(1).fill(exhaust,IFluidHandler.FluidAction.EXECUTE);int fe=amount*(STEAM_HEAT_PER_MB-EXHAUST_HEAT_PER_MB);host.energy.add(fe);host.recordGeneration(fe);totalElectrical+=fe;heatInput=amount*STEAM_HEAT_PER_MB;heatOutput=amount*EXHAUST_HEAT_PER_MB;processed=amount;state=5;
        }else if(host.kind()==MachineKind.COOLING_TOWER){
            if(!power(20))return;int amount=Math.min(100,tank(0).getFluidAmount());if(amount<=0){state=2;return;}var water=new FluidStack(Fluids.WATER,amount);if(!room(1,water)){state=4;return;}
            tank(0).drain(amount,IFluidHandler.FluidAction.EXECUTE);tank(1).fill(water,IFluidHandler.FluidAction.EXECUTE);int power=MachineBlockEntity.powerCost(20);host.energy.consume(power);heatInput=amount*EXHAUST_HEAT_PER_MB;heatRejected=heatInput+power;processed=amount;state=5;
        }else if(host.kind()==MachineKind.GAS_SEPARATOR&&tank(0).getFluid().getFluid()==ModFluids.fluid(FluidKind.WELL_FLUID)){
            if(!power(80))return;int amount=Math.min(100,tank(0).getFluidAmount());if(amount<=0){state=2;return;}var products=ProductionFluids.separate(tank(0).getFluid(),amount);
            for(int i=0;i<auxiliary.length;i++)if(!room(i+1,products[i])){state=4;return;}
            tank(0).drain(amount,IFluidHandler.FluidAction.EXECUTE);for(int i=0;i<auxiliary.length;i++)tank(i+1).fill(products[i],IFluidHandler.FluidAction.EXECUTE);host.energy.consume(MachineBlockEntity.powerCost(80));processed=amount;state=5;
            com.liulichaoxi.earthscore.research.EngineeringWorkData.get(host.serverLevel()).separation(host,amount,products,MachineBlockEntity.powerCost(80));
        }
        totalHeatInput+=heatInput;totalHeatOutput+=heatOutput;totalRejected+=heatRejected;totalProcessed+=processed;
        if(state==5&&host.kind()!=MachineKind.GAS_SEPARATOR)com.liulichaoxi.earthscore.research.ScientificData.get(host.serverLevel()).plant(host,processed,host.kind()==MachineKind.STEAM_TURBINE?processed*(STEAM_HEAT_PER_MB-EXHAUST_HEAT_PER_MB):0);
    }
    private Direction local(Direction side){
        if(side==null||side.getAxis().isVertical())return side;int turns=switch(host.getBlockState().getValue(MachineBlock.FACING)){case EAST->1;case SOUTH->2;case WEST->3;default->0;};for(int i=0;i<turns;i++)side=side.getCounterClockWise();return side;
    }
    public IFluidHandler capability(Direction side){
        Direction local=local(side);int[] inputs={},outputs={};
        switch(host.kind()){
            case COMPLETION_MANIFOLD->{inputs=local==null||local==Direction.UP?new int[]{0}:new int[]{};outputs=local==null?new int[]{1,2}:local==Direction.SOUTH?new int[]{1}:local==Direction.EAST?new int[]{2}:new int[]{};}
            case HEAT_EXCHANGER->{inputs=local==null?new int[]{0,1}:local==Direction.WEST?new int[]{0}:local==Direction.UP?new int[]{1}:new int[]{};outputs=local==null?new int[]{2,3}:local==Direction.EAST?new int[]{2}:local==Direction.NORTH?new int[]{3}:new int[]{};}
            case STEAM_TURBINE,COOLING_TOWER->{inputs=local==null||local==Direction.WEST?new int[]{0}:new int[]{};outputs=local==null||local==Direction.EAST?new int[]{1}:new int[]{};}
            case GAS_SEPARATOR->{inputs=new int[]{0};outputs=local==null?new int[]{1,2,3}:local==Direction.EAST?new int[]{1}:local==Direction.NORTH?new int[]{2}:local==Direction.SOUTH?new int[]{3}:new int[]{};}
            case PRODUCTION_WELLHEAD->{outputs=local==null||local==Direction.EAST?new int[]{0}:new int[]{};}
            case INJECTION_WELLHEAD->{inputs=local==null?new int[]{0,1}:local==Direction.WEST?new int[]{0}:local==Direction.UP?new int[]{1}:new int[]{};}
            default->{return host.automationFluids;}
        }
        return inputs.length==0&&outputs.length==0?null:handler(inputs,outputs,local);
    }
    private IFluidHandler handler(int[] inputs,int[] outputs,Direction side){
        return new IFluidHandler(){
            public int getTanks(){return tankCount();}
            public FluidStack getFluidInTank(int i){return tank(i).getFluid();}
            public int getTankCapacity(int i){return tank(i).getCapacity();}
            public boolean isFluidValid(int i,FluidStack f){for(int input:inputs)if(input==i)return tank(i).isFluidValid(f);return false;}
            public int fill(FluidStack fluid,FluidAction action){
                if(host.kind()==MachineKind.GAS_SEPARATOR&&side!=null&&side!=Direction.WEST&&fluid.getFluid()==ModFluids.fluid(FluidKind.WELL_FLUID))return 0;
                for(int i:inputs){int accepted=tank(i).fill(fluid,action);if(accepted>0)return accepted;}return 0;
            }
            public FluidStack drain(FluidStack fluid,FluidAction action){for(int i:outputs){var drained=tank(i).drain(fluid,action);if(!drained.isEmpty())return drained;}return FluidStack.EMPTY;}
            public FluidStack drain(int amount,FluidAction action){for(int i:outputs){var drained=tank(i).drain(amount,action);if(!drained.isEmpty())return drained;}return FluidStack.EMPTY;}
        };
    }
    public void save(CompoundTag root,HolderLookup.Provider lookup){var t=new CompoundTag();for(int i=0;i<auxiliary.length;i++)t.put("tank"+(i+1),auxiliary[i].writeToNBT(lookup,new CompoundTag()));t.putLong("heatIn",totalHeatInput);t.putLong("heatOut",totalHeatOutput);t.putLong("rejected",totalRejected);t.putLong("processed",totalProcessed);t.putLong("electricity",totalElectrical);root.put("energyPlant",t);}
    public void load(CompoundTag root,HolderLookup.Provider lookup){var t=root.getCompound("energyPlant");for(int i=0;i<auxiliary.length;i++)auxiliary[i].readFromNBT(lookup,t.getCompound("tank"+(i+1)));totalHeatInput=Math.max(0,t.getLong("heatIn"));totalHeatOutput=Math.max(0,t.getLong("heatOut"));totalRejected=Math.max(0,t.getLong("rejected"));totalProcessed=Math.max(0,t.getLong("processed"));totalElectrical=Math.max(0,t.getLong("electricity"));}
}
