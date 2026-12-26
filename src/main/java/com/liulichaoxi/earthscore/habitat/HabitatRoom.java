package com.liulichaoxi.earthscore.habitat;

import com.liulichaoxi.earthscore.drilling.CasingGrade;
import com.liulichaoxi.earthscore.geology.GeologySavedData;
import com.liulichaoxi.earthscore.machine.*;
import com.liulichaoxi.earthscore.world.DeepRealms;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import java.util.*;

/** Bounded inspection of actual construction. Transient cells are neither geology nor save data. */
public record HabitatRoom(int reason,Set<BlockPos> cells,int boundaryCount) {
    public static final int MAX_CELLS=512,RADIUS=10;
    public boolean sealed(){return reason==0&&!cells.isEmpty();}
    public boolean contains(BlockPos feet){return sealed()&&cells.contains(feet)&&cells.contains(feet.above());}
    public static HabitatRoom inspect(MachineBlockEntity controller) {
        var level=controller.serverLevel();var origin=controller.getBlockPos();
        var start=origin.relative(controller.getBlockState().getValue(MachineBlock.FACING));
        Set<BlockPos> cells=new HashSet<>(),boundaries=new HashSet<>(),visited=new HashSet<>();
        var queue=new ArrayDeque<BlockPos>();queue.add(start);int reason=0;
        while(!queue.isEmpty()) {
            var pos=queue.removeFirst();if(!visited.add(pos))continue;
            if(Math.abs(pos.getX()-origin.getX())>RADIUS||Math.abs(pos.getY()-origin.getY())>RADIUS||Math.abs(pos.getZ()-origin.getZ())>RADIUS||pos.getY()<level.getMinBuildHeight()||pos.getY()>=level.getMaxBuildHeight()||!level.getWorldBorder().isWithinBounds(pos)){reason=3;break;}
            if(!level.isLoaded(pos)){reason=4;break;}
            var state=level.getBlockState(pos);var grade=boundaryGrade(level,pos,state);
            if(grade!=null){
                boundaries.add(pos.immutable());var column=GeologySavedData.get(level).column(level.getSeed(),pos.getX(),pos.getZ());double depth=DeepRealms.depth(level,pos);
                if(column.temperatureAt(depth)>grade.temperature()||column.pressureAt(depth)>grade.pressure()){reason=5;break;}
                continue;
            }
            if(!level.getFluidState(pos).isEmpty()){reason=3;break;}
            if(!interior(level,pos,state)){reason=5;break;}
            cells.add(pos.immutable());if(cells.size()>MAX_CELLS){reason=3;break;}
            for(var direction:Direction.values())queue.add(pos.relative(direction));
        }
        if(reason==0&&cells.isEmpty())reason=2;
        return new HabitatRoom(reason,Set.copyOf(cells),boundaries.size());
    }
    private static CasingGrade boundaryGrade(ServerLevel level,BlockPos pos,BlockState state) {
        if(state.getBlock() instanceof PressureHullBlock hull)return hull.grade;
        if(state.getBlock() instanceof PressureHatchBlock hatch&&!state.getValue(DoorBlock.OPEN)) {
            var other=pos.relative(state.getValue(DoorBlock.HALF)==DoubleBlockHalf.LOWER?Direction.UP:Direction.DOWN);
            if(!level.isLoaded(other))return null;var pair=level.getBlockState(other);
            return pair.is(hatch)&&pair.getValue(DoorBlock.HALF)!=state.getValue(DoorBlock.HALF)&&!pair.getValue(DoorBlock.OPEN)?CasingGrade.CORE:null;
        }
        if(level.getBlockEntity(pos) instanceof MachineBlockEntity machine) {
            if(machine.kind()==MachineKind.PRESSURE_FEEDTHROUGH)return CasingGrade.CORE;
            if(machine.kind()==MachineKind.HABITAT_CONTROLLER)return machine.telemetry.protection;
        }
        return null;
    }
    private static boolean interior(ServerLevel level,BlockPos pos,BlockState state) {
        if(state.isAir())return true;
        if(state.getBlock() instanceof PressureHatchBlock)return state.getValue(DoorBlock.OPEN);
        if(level.getBlockEntity(pos) instanceof MachineBlockEntity machine)return machine.kind()!=MachineKind.HABITAT_CONTROLLER&&machine.kind()!=MachineKind.PRESSURE_FEEDTHROUGH;
        return level.getBlockEntity(pos) instanceof Container||state.getBlock() instanceof BedBlock||state.getBlock() instanceof CraftingTableBlock||state.is(Blocks.TORCH)||state.is(Blocks.WALL_TORCH);
    }
}
