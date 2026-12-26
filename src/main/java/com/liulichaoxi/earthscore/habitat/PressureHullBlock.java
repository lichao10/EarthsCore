package com.liulichaoxi.earthscore.habitat;

import com.liulichaoxi.earthscore.drilling.CasingGrade;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** Player-built, rated future engineering enclosure; never generated as natural geology. */
public class PressureHullBlock extends Block {
    public final CasingGrade grade;
    public PressureHullBlock(CasingGrade grade, Properties properties) { super(properties); this.grade=grade; }
    // A pressure window seals gameplay space, but must not erase the solid wall visible through its glass.
    public static boolean opaqueBoundary(BlockState state){return state.getBlock() instanceof PressureHullBlock&&!(state.getBlock() instanceof PressureWindowBlock)||state.getBlock() instanceof com.liulichaoxi.earthscore.machine.MachineBlock machine&&(machine.kind()==com.liulichaoxi.earthscore.machine.MachineKind.HABITAT_CONTROLLER||machine.kind()==com.liulichaoxi.earthscore.machine.MachineKind.PRESSURE_FEEDTHROUGH);}
    @Override protected boolean skipRendering(BlockState state,BlockState adjacent,Direction side){return opaqueBoundary(adjacent)||super.skipRendering(state,adjacent,side);}
}
