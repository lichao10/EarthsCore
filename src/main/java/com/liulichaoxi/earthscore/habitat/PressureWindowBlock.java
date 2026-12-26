package com.liulichaoxi.earthscore.habitat;

import com.liulichaoxi.earthscore.drilling.CasingGrade;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;

/** The optical opening follows the wall, floor or ceiling face while collision remains a full seal. */
public final class PressureWindowBlock extends PressureHullBlock {
    public static final DirectionProperty FACING=BlockStateProperties.FACING;
    public PressureWindowBlock(Properties properties){super(CasingGrade.CORE,properties);registerDefaultState(stateDefinition.any().setValue(FACING,Direction.NORTH));}
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){builder.add(FACING);}
    @Override public BlockState getStateForPlacement(BlockPlaceContext context){return defaultBlockState().setValue(FACING,context.getClickedFace());}
}
