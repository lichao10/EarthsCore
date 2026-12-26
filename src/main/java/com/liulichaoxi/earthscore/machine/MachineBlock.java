package com.liulichaoxi.earthscore.machine;

import com.liulichaoxi.earthscore.registry.ModContent;
import com.liulichaoxi.earthscore.menu.EngineeringMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

public class MachineBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty ACTIVE = BlockStateProperties.LIT;
    private final MachineKind kind;
    private static final java.util.Map<MachineKind,VoxelShape[]> MACHINE_SHAPES=new java.util.EnumMap<>(MachineKind.class);
    static {
        for(MachineKind kind:MachineKind.values()) {
            VoxelShape shape=switch(kind) {
                case COMPLETION_MANIFOLD -> boxes(com.liulichaoxi.earthscore.production.ShaleManifoldGeometry.BOXES);
                case CORE_MINER -> boxes(new double[][]{{.5,0,.5,15.5,4.5,15.5},{2.25,4.5,2.55,11.75,11.25,7.25},{2,4.5,7,13.5,16,14.5},{12,4.5,4.5,16,6.5,8.5}});
                case WELLHEAD -> boxes(new double[][]{{2,0,2,14,2,14},{5,2,5,11,12,11},{5,3,0,11,9,7},{3,10,3,6,13,5}});
                case PRODUCTION_WELLHEAD,INJECTION_WELLHEAD->boxes(new double[][]{{1,0,1,15,2,15},{5,2,5,11,15,11},{0,6,6,16,10,10}});
                case HEAT_EXCHANGER->boxes(new double[][]{{0,0,0,16,2,16},{1,2,3,15,14,13},{3,14,5,12,16,11}});
                case STEAM_TURBINE->boxes(new double[][]{{0,0,0,16,2,16},{0,3,3,16,13,13},{4,13,6,8,16,10}});
                case COOLING_TOWER->boxes(new double[][]{{0,0,0,16,3,16},{1,3,1,15,16,15}});
                case DRILL_CONTROLLER -> boxes(new double[][]{{1,0,2,15,2,14},{2,2,4,14,15,14},{3,3,2,15,14,4}});
                case SEISMOMETER -> boxes(new double[][]{{2,0,4,14,6,12},{3,6,3,13,12,12},{4,12,6,11,14,7},{11,12,9,12,16,10}});
                case FUEL_GENERATOR -> boxes(new double[][]{{0,0,1,16,2,15},{1,2,3,15,14,13},{13,10,11,15,16,13}});
                case MUD_PUMP -> boxes(new double[][]{{0,0,1,16,2,15},{1,2,3,7,10,12},{9,2,4,15,10,12},{11,10,6,14,15,9},{12,3,0,15,6,5}});
                case COOLING_UNIT -> boxes(new double[][]{{1,0,1,15,2,15},{1,2,5,15,16,14},{2,3,2,14,14,5},{0,2,10,3,5,13}});
                case GEOTHERMAL_GENERATOR,TURBINE_GENERATOR -> boxes(new double[][]{{0,0,0,16,2,16},{1,3,2,16,12,11},{0,3,12,16,14,15},{3,12,5,6,16,8}});
                case ACTIVE_COOLER -> boxes(new double[][]{{0,0,0,16,2,16},{1,2,2,15,16,15}});
                case WELL_STABILIZER,PLASMA_DRIVE -> boxes(new double[][]{{0,0,0,16,2,16},{2,2,2,14,15,14}});
                case GEOPHYSICAL_SCANNER -> boxes(new double[][]{{1,0,1,15,6,15},{3,6,3,13,16,13}});
                case GRAVIMETER->boxes(new double[][]{{1,0,1,15,2,15},{2,2,3,14,14,14},{2,2,1,14,7,4}});
                case MAGNETOMETER->boxes(new double[][]{{1,0,1,15,2,15},{1,2,2,7,8,8},{10,2,10,12,15,12},{8,12,8,14,16,14}});
                case ELECTROMAGNETIC_SURVEYOR->boxes(new double[][]{{1,0,1,15,2,15},{2,2,2,10,8,10},{1,2,11,15,16,14}});
                case PROBE_LAUNCHER->boxes(new double[][]{{1,0,1,15,3,15},{3,3,4,13,16,13},{1,4,1,6,10,5}});
                case MISSION_CONTROL->boxes(new double[][]{{1,0,1,15,2,15},{2,2,4,14,9,14},{1,8,2,15,12,13},{3,10,9,14,16,14}});
                case DEEP_RELAY->boxes(new double[][]{{1,0,1,15,2,15},{3,2,4,13,15,13},{1,3,1,6,10,5}});
                case DEEP_OBSERVATORY->boxes(new double[][]{{1,0,1,15,2,15},{3,2,4,14,16,14},{1,7,0,9,12,6}});
                case HABITAT_CONTROLLER,PRESSURE_FEEDTHROUGH->Block.box(0,0,0,16,16,16);
                case ROVER_DOCK->boxes(new double[][]{{1,0,1,15,2,15},{1,2,9,15,9,15},{1,2,3,4,12,9},{12,2,3,15,12,9},{4,9,10,12,16,15}});
                case DEEP_CARGO_PORT->boxes(new double[][]{{1,0,1,15,2,15},{1,2,3,15,15,15},{1,3,0,15,14,3}});
                // Same 42 cuboids as the editable logger model: console, winch, frame and stored probe.
                case WELL_LOGGER->boxes(new double[][]{
                    {.6,0,.6,15.4,1.4,15.4},{1.5,1.4,1.9,10.8,6.1,5.4},{2.1,3.2,1.5,7.4,5.7,1.9},{2.45,3.55,1.3,7.05,5.35,1.5},
                    {8,3.6,1.5,10.1,5.6,1.9},{2.5,2,1.65,6.8,2.65,1.9},{2.8,2.1,1.2,6.5,2.45,1.65},{8.25,2.1,1.1,9.5,3,1.9},
                    {1.3,1.4,8.25,2.3,10.4,9.75},{10.7,1.4,8.25,11.7,10.4,9.75},{2.3,8.4,8.4,2.5,9.6,9.6},{10.5,8.4,8.4,10.7,9.6,9.6},
                    {11.7,3.1,6.7,15,9.8,11.8},{12.1,4.1,11.8,14.6,8.8,12.1},{11.4,1.4,3,12.6,14.4,4.2},{8.3,14.4,2.75,13.2,15.2,4.45},
                    {12.7,7,1.65,13.3,14.4,2.6},{14.3,7,1.65,14.9,14.4,2.6},{13.3,13.6,1.65,14.3,14.4,2.6},{13.3,7,1.65,14.3,7.8,2.6},
                    {12.6,12.6,3.25,14.6,13.3,3.95},{13.5,12.6,2.6,14.1,13.3,3.25},{8.6,11.15,4.6,9.1,11.65,7.1},{8.6,11.65,4.6,9.1,15.2,5.1},
                    {8.6,15.2,3.1,14,15.65,3.7},{8.6,15.2,3.7,9.1,15.65,5.1},{13.6,15.2,1.8,14,15.65,3.1},{13.6,3.3,1.8,14,15.2,2.4},
                    {12.8,1.4,1.3,14.9,2.5,2.8},{13.25,2.5,1.55,14.35,3.3,2.55},{.2,2.3,3,1.5,4,4.5},{14,2.2,12.5,15.4,4.5,14.7},
                    {15.4,2.7,13,15.85,4,14.2},{2.5,6.875,5.6,3,11.125,12.4},{2.5,5.6,6.875,3,6.875,11.125},{2.5,11.125,6.875,3,12.4,11.125},
                    {3,7.25,6.2,10,10.75,11.8},{3,6.2,7.25,10,7.25,10.75},{3,10.75,7.25,10,11.8,10.75},{10,6.875,5.6,10.5,11.125,12.4},
                    {10,5.6,6.875,10.5,6.875,11.125},{10,11.125,6.875,10.5,12.4,11.125}});
                case DESCENT_CAPSULE -> boxes(new double[][]{{1,0,1,15,2,15},{2,2,2,14,16,14}});
                case LIFE_SUPPORT_STATION -> boxes(new double[][]{{0,0,1,16,2,15},{1,2,2,15,15,14}});
                case ENGINEERING_CONSOLE -> boxes(new double[][]{{1,0,1,5,2,15},{11,0,1,15,2,15},{2,2,5,4,9,12},{12,2,5,14,9,12},{0,8,2,16,11,15},{2,10,8,14,16,12}});
                default -> kind.conduit()?Block.box(5,5,5,11,11,11):Block.box(1,0,1,15,16,15);
            };
            VoxelShape[] directions=new VoxelShape[4];directions[0]=shape;
            for(int turn=1;turn<4;turn++) {VoxelShape next=Shapes.empty();for(var box:directions[turn-1].toAabbs())next=Shapes.or(next,Shapes.create(1-box.maxZ,box.minY,box.minX,1-box.minZ,box.maxY,box.maxX));directions[turn]=next.optimize();}
            MACHINE_SHAPES.put(kind,directions);
        }
    }
    private static VoxelShape boxes(double[][] boxes) {VoxelShape result=Shapes.empty();for(double[] b:boxes)result=Shapes.or(result,Block.box(b[0],b[1],b[2],b[3],b[4],b[5]));return result.optimize();}
    public MachineBlock(MachineKind kind, Properties properties) {
        super(properties); this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ACTIVE, false));
    }
    public MachineKind kind() { return kind; }
    @Override public void animateTick(BlockState state,Level level,BlockPos pos,net.minecraft.util.RandomSource random){
        if(kind!=MachineKind.FUEL_GENERATOR&&kind!=MachineKind.TURBINE_GENERATOR&&kind!=MachineKind.ALLOY_FURNACE)return;
        if(state.getValue(ACTIVE)&&random.nextInt(4)==0)level.addParticle(net.minecraft.core.particles.ParticleTypes.SMOKE,pos.getX()+.5,pos.getY()+1.05,pos.getZ()+.5,0,.025,0);
    }
    @Override protected VoxelShape getShape(BlockState state,net.minecraft.world.level.BlockGetter level,BlockPos pos,CollisionContext context) {
        int turn=switch(state.getValue(FACING)){case EAST->1;case SOUTH->2;case WEST->3;default->0;};return MACHINE_SHAPES.get(kind)[turn];
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, ACTIVE); }
    @Override protected boolean skipRendering(BlockState state,BlockState adjacent,Direction side){return (kind==MachineKind.HABITAT_CONTROLLER||kind==MachineKind.PRESSURE_FEEDTHROUGH)&&com.liulichaoxi.earthscore.habitat.PressureHullBlock.opaqueBoundary(adjacent)||super.skipRendering(state,adjacent,side);}
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()); }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new MachineBlockEntity(pos, state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || type != ModContent.MACHINE_ENTITY.get() ? null : (world, pos, s, entity) -> MachineBlockEntity.tick(world, pos, s, (MachineBlockEntity) entity);
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof MachineBlockEntity machine) {
            if(kind.conduit()) {
                var directions=new java.util.ArrayList<net.minecraft.network.chat.Component>();
                for(Direction d:Direction.values())if(state.getValue(ConduitBlock.CONNECTIONS.get(d)))directions.add(net.minecraft.network.chat.Component.translatable("direction.earths_core."+d.getName()));
                var joined=net.minecraft.network.chat.Component.empty();
                for(int i=0;i<directions.size();i++){if(i>0)joined.append(" / ");joined.append(directions.get(i));}
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.earths_core.pipe_connections",directions.isEmpty()?net.minecraft.network.chat.Component.translatable("gui.earths_core.disconnected"):joined),true);
                return InteractionResult.CONSUME;
            }
            MachineBlockEntity target = kind==MachineKind.ENGINEERING_CONSOLE&&player.isShiftKeyDown()?machine:machine.menuTarget();
            if (target == null) { player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.earths_core.no_well"), true); return InteractionResult.CONSUME; }
            serverPlayer.openMenu(new SimpleMenuProvider((id, inventory, user) -> new EngineeringMenu(id, inventory, target, pos), machine.getDisplayName()),
                    buf -> { buf.writeBlockPos(target.getBlockPos()); buf.writeBlockPos(pos); });
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if(stack.is(ModContent.ROVER_ROUTE_CARD)&&kind==MachineKind.ROVER_DOCK){var result=stack.getItem().useOn(new net.minecraft.world.item.context.UseOnContext(player,hand,hit));return result.consumesAction()?ItemInteractionResult.sidedSuccess(level.isClientSide):ItemInteractionResult.FAIL;}
        if(stack.is(ModContent.TELEMETRY_LINKER)){var result=stack.getItem().useOn(new net.minecraft.world.item.context.UseOnContext(player,hand,hit));return result.consumesAction()?ItemInteractionResult.sidedSuccess(level.isClientSide):ItemInteractionResult.FAIL;}
        if (level.getBlockEntity(pos) instanceof MachineBlockEntity machine && machine.interactWithCan(player, hand,hit.getDirection())) return ItemInteractionResult.sidedSuccess(level.isClientSide);
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }
    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (state.getBlock() != replacement.getBlock()) {
            if (!level.isClientSide && level.getBlockEntity(pos) instanceof MachineBlockEntity machine) machine.dropContents();
            super.onRemove(state, level, pos, replacement, moving);
        }
    }
}
