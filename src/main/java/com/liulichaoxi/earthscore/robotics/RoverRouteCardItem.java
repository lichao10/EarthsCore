package com.liulichaoxi.earthscore.robotics;

import com.liulichaoxi.earthscore.machine.*;
import com.liulichaoxi.earthscore.telemetry.DeepObservation;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;

/** A physical waypoint made by clicking an actual contact face, never an unobserved map coordinate. */
public final class RoverRouteCardItem extends Item {
    public RoverRouteCardItem(){super(new Properties().stacksTo(1));}
    public static CompoundTag route(ItemStack stack){return stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getCompound("earths_core_rover_route");}
    private static boolean liquid(ServerLevel level,net.minecraft.world.entity.player.Player player,ItemStack stack,net.minecraft.world.phys.BlockHitResult hit){
        var p=hit.getBlockPos();var stand=p.relative(hit.getDirection());
        if(!level.isLoaded(p)||!level.getBlockState(p).is(com.liulichaoxi.earthscore.registry.ModContent.CORE_MELT_BLOCK)||!level.getFluidState(p).isSource()||!level.mayInteract(player,p))return false;
        if(!LoadedCoreNavigation.cell(level,stand,null)){stand=null;for(var direction:Direction.values())if(LoadedCoreNavigation.cell(level,p.relative(direction),null)){stand=p.relative(direction);break;}if(stand==null)return false;}
        var root=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();var t=new CompoundTag();t.putString("dimension",level.dimension().location().toString());t.putLong("target",p.asLong());t.putLong("stand",stand.asLong());t.putString("block",BuiltInRegistries.BLOCK.getKey(level.getBlockState(p).getBlock()).toString());t.putInt("mode",1);t.putBoolean("liquid",true);root.put("earths_core_rover_route",t);stack.set(DataComponents.CUSTOM_DATA,CustomData.of(root));player.displayClientMessage(Component.translatable("message.earths_core.submersible_waypoint",p.getX(),p.getY(),p.getZ()),true);return true;
    }
    @Override public net.minecraft.world.InteractionResultHolder<ItemStack> use(net.minecraft.world.level.Level level,net.minecraft.world.entity.player.Player player,net.minecraft.world.InteractionHand hand){
        var stack=player.getItemInHand(hand);var hit=getPlayerPOVHitResult(level,player,net.minecraft.world.level.ClipContext.Fluid.SOURCE_ONLY);
        if(hit.getType()!=net.minecraft.world.phys.HitResult.Type.BLOCK)return net.minecraft.world.InteractionResultHolder.pass(stack);
        if(level.isClientSide)return net.minecraft.world.InteractionResultHolder.success(stack);
        return !player.isSpectator()&&liquid((ServerLevel)level,player,stack,hit)?net.minecraft.world.InteractionResultHolder.consume(stack):net.minecraft.world.InteractionResultHolder.pass(stack);
    }
    @Override public InteractionResult useOn(UseOnContext c){
        if(c.getLevel().isClientSide)return InteractionResult.SUCCESS;
        if(!(c.getLevel() instanceof ServerLevel level)||c.getPlayer()==null||c.getPlayer().isSpectator()||!level.mayInteract(c.getPlayer(),c.getClickedPos()))return InteractionResult.FAIL;
        if(level.getBlockState(c.getClickedPos()).is(com.liulichaoxi.earthscore.registry.ModContent.CORE_MELT_BLOCK))return liquid(level,c.getPlayer(),c.getItemInHand(),new net.minecraft.world.phys.BlockHitResult(c.getClickLocation(),c.getClickedFace(),c.getClickedPos(),false))?InteractionResult.SUCCESS:InteractionResult.FAIL;
        var p=c.getClickedPos();var stand=p.relative(c.getClickedFace());if(!c.getClickedFace().getAxis().isHorizontal()||!LoadedRoverNavigation.ground(level,stand))return InteractionResult.FAIL;
        boolean destination=level.getBlockEntity(p) instanceof MachineBlockEntity m&&m.kind()==MachineKind.ROVER_DOCK;
        var rock=DeepObservation.material(level.getBlockState(p));if(!destination&&(rock==null||rock==com.liulichaoxi.earthscore.geology.RockType.LIQUID_IRON_NICKEL))return InteractionResult.FAIL;
        var root=c.getItemInHand().getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();var t=new CompoundTag();t.putString("dimension",level.dimension().location().toString());t.putLong("target",p.asLong());t.putLong("stand",stand.asLong());t.putString("block",BuiltInRegistries.BLOCK.getKey(level.getBlockState(p).getBlock()).toString());t.putInt("mode",destination?2:1);if(destination)t.putUUID("destinationNode",((MachineBlockEntity)level.getBlockEntity(p)).telemetry.node);root.put("earths_core_rover_route",t);c.getItemInHand().set(DataComponents.CUSTOM_DATA,CustomData.of(root));c.getPlayer().displayClientMessage(Component.translatable("message.earths_core.rover_waypoint",p.getX(),p.getY(),p.getZ()),true);return InteractionResult.SUCCESS;
    }
    @Override public void appendHoverText(ItemStack stack,TooltipContext c,java.util.List<Component> lines,TooltipFlag flags){var t=route(stack);lines.add(Component.translatable("tooltip.earths_core.rover_card"));if(t.contains("target")){var p=BlockPos.of(t.getLong("target"));lines.add(Component.literal(t.getString("dimension")+" · "+p.getX()+" / "+p.getY()+" / "+p.getZ()));}}
}
