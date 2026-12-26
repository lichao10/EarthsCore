package com.liulichaoxi.earthscore.machine;

import net.minecraft.core.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.neoforge.capabilities.Capabilities;
import java.util.*;

/** Connections, collision and selection all use the same six-direction state. */
public final class ConduitBlock extends MachineBlock {
    public static final BooleanProperty OBSERVABLE = BooleanProperty.create("observable");
    public static final Map<Direction, BooleanProperty> CONNECTIONS = new EnumMap<>(Direction.class);
    private static final VoxelShape[] SHAPES = new VoxelShape[64];
    static {
        for (Direction d : Direction.values()) CONNECTIONS.put(d, BooleanProperty.create(d.getName()));
        for (int mask = 0; mask < 64; mask++) {
            VoxelShape shape = Block.box(5,5,5,11,11,11);
            for (Direction d : Direction.values()) if ((mask & (1 << d.ordinal())) != 0) {
                shape = Shapes.or(shape, switch (d) {
                    case DOWN -> Block.box(5,0,5,11,5,11); case UP -> Block.box(5,11,5,11,16,11);
                    case NORTH -> Block.box(5,5,0,11,11,5); case SOUTH -> Block.box(5,5,11,11,11,16);
                    case WEST -> Block.box(0,5,5,5,11,11); case EAST -> Block.box(11,5,5,16,11,11);
                });
            }
            SHAPES[mask] = shape.optimize();
        }
    }
    public ConduitBlock(MachineKind kind, Properties properties) {
        super(kind, properties);
        BlockState state = defaultBlockState().setValue(OBSERVABLE,false);
        for (BooleanProperty connection : CONNECTIONS.values()) state = state.setValue(connection,false);
        registerDefaultState(state);
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        super.createBlockStateDefinition(builder); builder.add(OBSERVABLE); builder.add(CONNECTIONS.values().toArray(BooleanProperty[]::new));
    }
    @Override protected net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack stack,BlockState state,Level level,BlockPos pos,net.minecraft.world.entity.player.Player player,net.minecraft.world.InteractionHand hand,net.minecraft.world.phys.BlockHitResult hit){
        if(kind()==MachineKind.FLUID_PIPE && stack.is(com.liulichaoxi.earthscore.registry.ModContent.ENGINEERING_WRENCH)){
            if(!level.isClientSide){
                level.setBlock(pos,state.cycle(OBSERVABLE),Block.UPDATE_CLIENTS);
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable(state.getValue(OBSERVABLE)?"message.earths_core.pipe_closed":"message.earths_core.pipe_observable"),true);
            }
            return net.minecraft.world.ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.useItemOn(stack,state,level,pos,player,hand,hit);
    }
    public boolean connects(LevelAccessor world, BlockPos neighbor, Direction side) {
        if (!(world instanceof Level level) || !level.isLoaded(neighbor)) return false;
        BlockState state = world.getBlockState(neighbor);
        if (state.getBlock() instanceof ConduitBlock pipe) return pipe.kind() == kind();
        return switch (kind()) {
            case FE_CABLE -> level.getCapability(Capabilities.EnergyStorage.BLOCK,neighbor,side) != null;
            case FLUID_PIPE -> level.getCapability(Capabilities.FluidHandler.BLOCK,neighbor,side) != null;
            case ITEM_PIPE -> level.getCapability(Capabilities.ItemHandler.BLOCK,neighbor,side) != null;
            default -> false;
        };
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        for (Direction d : Direction.values()) state = state.setValue(CONNECTIONS.get(d),connects(context.getLevel(),context.getClickedPos().relative(d),d.getOpposite()));
        return state;
    }
    @Override protected BlockState updateShape(BlockState state, Direction d, BlockState neighbor, LevelAccessor world, BlockPos pos, BlockPos other) {
        return state.setValue(CONNECTIONS.get(d),connects(world,other,d.getOpposite()));
    }
    /** Also initializes states placed by commands, structures and other mods. */
    @Override public void onPlace(BlockState state, Level world, BlockPos pos, BlockState old, boolean moved) {
        if (old.getBlock() == this) return;
        if(world instanceof net.minecraft.server.level.ServerLevel server)com.liulichaoxi.earthscore.logistics.PipeNetworks.invalidateTopology(server);
        BlockState connected = state;
        for (Direction d : Direction.values()) connected = connected.setValue(CONNECTIONS.get(d),connects(world,pos.relative(d),d.getOpposite()));
        if (connected != state) world.setBlock(pos,connected,Block.UPDATE_CLIENTS);
        super.onPlace(state,world,pos,old,moved);
    }
    @Override protected void onRemove(BlockState state,Level world,BlockPos pos,BlockState replacement,boolean moved){
        if(state.getBlock()!=replacement.getBlock()&&world instanceof net.minecraft.server.level.ServerLevel server)com.liulichaoxi.earthscore.logistics.PipeNetworks.invalidateTopology(server);
        super.onRemove(state,world,pos,replacement,moved);
    }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        int mask = 0; for (Direction d : Direction.values()) if (state.getValue(CONNECTIONS.get(d))) mask |= 1 << d.ordinal();
        return SHAPES[mask];
    }
}
