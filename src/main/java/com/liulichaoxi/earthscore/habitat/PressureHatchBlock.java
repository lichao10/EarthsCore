package com.liulichaoxi.earthscore.habitat;

import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
import javax.annotation.Nullable;

/** Two-block manual hatch with a physical, collinear vestibule interlock. */
public final class PressureHatchBlock extends DoorBlock {
    public PressureHatchBlock(Properties properties) { super(BlockSetType.IRON,properties); }
    public static BlockPos bottom(BlockState state,BlockPos pos) { return state.getValue(HALF)==DoubleBlockHalf.UPPER?pos.below():pos; }
    public boolean pairedOpen(Level level,BlockState state,BlockPos pos) {
        var base=bottom(state,pos);var facing=state.getValue(FACING);
        for(int distance:new int[]{-3,-2,-1,1,2,3}) {
            var other=base.relative(facing,distance);
            if(!level.isLoaded(other))continue;var s=level.getBlockState(other);
            if(s.is(this)&&s.getValue(HALF)==DoubleBlockHalf.LOWER&&s.getValue(FACING).getAxis()==facing.getAxis()&&s.getValue(OPEN))return true;
        }
        return false;
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var state=super.getStateForPlacement(context);
        return state==null?null:state.setValue(OPEN,false).setValue(POWERED,false);
    }
    @Override public void setOpen(@Nullable Entity entity,Level level,BlockState state,BlockPos pos,boolean open) {
        if(open&&pairedOpen(level,state,pos))return;
        super.setOpen(entity,level,state,pos,open);
    }
    @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit) {
        if(!level.isClientSide){
            if(!state.getValue(OPEN)&&pairedOpen(level,state,pos))player.displayClientMessage(Component.translatable("message.earths_core.hatch_interlock"),true);
            else setOpen(player,level,state,pos,!state.getValue(OPEN));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    // A redstone signal must not bypass the pressure interlock; support/half updates remain vanilla.
    @Override protected void neighborChanged(BlockState state,Level level,BlockPos pos,Block block,BlockPos from,boolean moving) {}
}
