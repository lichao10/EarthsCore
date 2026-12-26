package com.liulichaoxi.earthscore.world;

import com.liulichaoxi.earthscore.geology.*;
import com.liulichaoxi.earthscore.machine.*;
import com.liulichaoxi.earthscore.registry.ModContent;
import com.liulichaoxi.earthscore.research.*;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Server-authoritative adjacent-layer transit. Existing chunks and construction are never regenerated. */
public final class DeepRealms {
    public static final ResourceKey<Level> MANTLE=DeepLayer.MANTLE.dimension(),LOWER_MANTLE=DeepLayer.LOWER_MANTLE.dimension(),OUTER_CORE=DeepLayer.OUTER_CORE.dimension(),INNER_CORE=DeepLayer.INNER_CORE.dimension();
    public static boolean deep(ResourceKey<Level> dimension){var layer=DeepLayer.at(dimension);return layer!=null&&layer!=DeepLayer.SURFACE;}
    public static boolean protectedGear(ServerPlayer p){return p.getItemBySlot(EquipmentSlot.HEAD).is(ModContent.PRESSURE_HELMET)&&p.getItemBySlot(EquipmentSlot.CHEST).is(ModContent.PRESSURE_SUIT);}
    public static boolean hasOxygen(ServerPlayer p){for(ItemStack stack:p.getInventory().items)if(stack.is(ModContent.DEEP_MATERIALS.get("oxygen_cell")))return true;return false;}
    public static int boundary(ServerLevel level,BlockPos pos){
        if(DeepLayer.at(level.dimension())==null||pos.getY()<level.getMinBuildHeight()||pos.getY()>=level.getMaxBuildHeight())return 0;
        if(pos.getY()<=level.getMinBuildHeight()+7){
            if(level.dimension().equals(Level.OVERWORLD)){
                for(BlockPos p:BlockPos.betweenClosed(pos.offset(-2,level.getMinBuildHeight()-pos.getY(),-2),pos.offset(2,level.getMinBuildHeight()+6-pos.getY(),2)))if(level.getBlockState(p).is(Blocks.BEDROCK))return 3;
                return 0;
            }
            return 2;
        }
        return deep(level.dimension())&&pos.getY()>=level.getMaxBuildHeight()-8?1:0;
    }
    public static int adjacentTarget(ResourceKey<Level> dimension,boolean down){var layer=DeepLayer.at(dimension);var next=layer==null?null:down?layer.below():layer.above();return next==null?-1:next.savedId();}
    public static boolean travel(ServerPlayer player,int destination,MachineBlockEntity capsule){
        var current=DeepLayer.at(player.level().dimension());var targetLayer=DeepLayer.fromId(destination);
        if(current==null||targetLayer==null||capsule.kind()!=MachineKind.DESCENT_CAPSULE||capsule.getLevel()!=player.level()||player.serverLevel().getBlockEntity(capsule.getBlockPos())!=capsule||player.blockPosition().distSqr(capsule.getBlockPos())>64)return false;
        if(Math.abs(current.order()-targetLayer.order())!=1)return reject(player,"adjacent_layers");
        boolean down=targetLayer.order()>current.order();int edge=boundary(player.serverLevel(),capsule.getBlockPos());
        if(down&&edge!=2&&edge!=3||!down&&edge!=1)return reject(player,down?"bottom_required":"top_required");
        int playerEdge=boundary(player.serverLevel(),player.blockPosition());
        if(down&&playerEdge!=2&&playerEdge!=3||!down&&playerEdge!=1)return reject(player,down?"bottom_required":"top_required");
        var progress=DeepProgressData.get(player.serverLevel());
        if(down&&!player.isCreative()&&!progress.unlocked(targetLayer.discovery())){player.displayClientMessage(Component.translatable("message.earths_core.research_required",Component.translatable(targetLayer.discovery().key())),true);return false;}
        if(down&&!player.isCreative()&&(!protectedGear(player)||!hasOxygen(player)))return reject(player,"suit_required");
        int cost=down?MachineBlockEntity.powerCost(12000):0;
        if(capsule.energy.getEnergyStored()<cost){player.displayClientMessage(Component.translatable("well.earths_core.status.power_required"),true);return false;}
        ServerLevel target=player.getServer().getLevel(targetLayer.dimension());if(target==null)return reject(player,"realm_unavailable");
        var departure=player.blockPosition();
        BlockPos arrival=progress.departure(player.getUUID(),target.dimension().location(),current.savedId())
            .filter(a->Math.abs(a.pos().getX()-departure.getX())<=8&&Math.abs(a.pos().getZ()-departure.getZ())<=8)
            .map(DeepProgressData.Anchor::pos).filter(p->arrivalBoundary(target,p,down)&&safeStanding(target,p)).orElse(null);
        if(arrival==null&&targetLayer==DeepLayer.SURFACE)arrival=progress.anchor(player.getUUID()).filter(a->a.dimension().equals(target.dimension().location())).map(DeepProgressData.Anchor::pos).filter(p->arrivalBoundary(target,p,false)&&Math.abs(p.getX()-departure.getX())<=8&&Math.abs(p.getZ()-departure.getZ())<=8&&safeStanding(target,p)).orElse(null);
        if(arrival==null){int y=down?target.getMaxBuildHeight()-6:target.getMinBuildHeight()+2;arrival=findArrival(target,new BlockPos(departure.getX(),y,departure.getZ()));}
        if(arrival==null)return reject(player,"arrival_obstructed");
        progress.departure(player.getUUID(),player.serverLevel(),destination,departure);if(current==DeepLayer.SURFACE)progress.anchor(player.getUUID(),player.serverLevel(),departure);
        if(down&&!player.isCreative())consumeOxygen(player);capsule.energy.consume(cost);
        player.teleportTo(target,arrival.getX()+.5,arrival.getY(),arrival.getZ()+.5,player.getYRot(),player.getXRot());if(down)player.getPersistentData().putInt("earths_core_oxygen",1200);
        var column=GeologySavedData.get(target).column(target.getSeed(),arrival.getX(),arrival.getZ());progress.recordDepth(column,targetLayer.depth(column,arrival.getY(),target));return true;
    }
    private static boolean arrivalBoundary(ServerLevel level,BlockPos p,boolean down){return down?p.getY()>=level.getMaxBuildHeight()-8:p.getY()<=level.getMinBuildHeight()+7;}
    private static BlockPos findArrival(ServerLevel level,BlockPos preferred){
        for(int radius=0;radius<=32;radius+=8)for(int dx=-radius;dx<=radius;dx+=8)for(int dz=-radius;dz<=radius;dz+=8){
            if(Math.max(Math.abs(dx),Math.abs(dz))!=radius)continue;var center=preferred.offset(dx,0,dz);
            if(!level.getWorldBorder().isWithinBounds(center.offset(-3,0,-3))||!level.getWorldBorder().isWithinBounds(center.offset(3,0,3)))continue;
            if(DeepProgressData.get(level).shelter(level,center)){for(BlockPos p:BlockPos.betweenClosed(center.offset(-1,0,-1),center.offset(1,2,1)))if(safeStanding(level,p))return p.immutable();continue;}
            if(prepareArrival(level,center)&&safeStanding(level,center))return center;
        }
        return null;
    }
    private static boolean safeStanding(ServerLevel level,BlockPos p){return p.getY()>level.getMinBuildHeight()&&p.getY()+2<=level.getMaxBuildHeight()&&level.getWorldBorder().isWithinBounds(p)&&level.getBlockState(p).getCollisionShape(level,p).isEmpty()&&level.getBlockState(p.above()).getCollisionShape(level,p.above()).isEmpty()&&level.getFluidState(p).isEmpty()&&level.getFluidState(p.above()).isEmpty()&&!level.getBlockState(p.below()).getCollisionShape(level,p.below()).isEmpty();}
    /** A single room is constructed only by explicit travel; saved markers prevent re-creation. */
    public static boolean prepareArrival(ServerLevel level,BlockPos center){
        var data=DeepProgressData.get(level);if(data.shelter(level,center))return true;
        if(center.getY()-1<level.getMinBuildHeight()||center.getY()+4>=level.getMaxBuildHeight()||!level.getWorldBorder().isWithinBounds(center.offset(-3,0,-3))||!level.getWorldBorder().isWithinBounds(center.offset(3,0,3)))return false;
        var generator=level.getChunkSource().getGenerator();
        for(BlockPos p:BlockPos.betweenClosed(center.offset(-3,-1,-3),center.offset(3,4,3))){
            if(level.getBlockEntity(p)!=null)return false;var state=level.getBlockState(p);
            if(generator instanceof DeepSliceChunkGenerator slices){if(!state.equals(slices.generatedState(p.getX(),p.getY(),p.getZ(),level)))return false;}
            else if(!state.is(Blocks.BEDROCK)&&!state.is(Blocks.STONE)&&!state.is(Blocks.DEEPSLATE)&&!state.is(Blocks.TUFF)&&!state.is(Blocks.GRANITE)&&!state.is(Blocks.DIRT))return false;
        }
        for(BlockPos p:BlockPos.betweenClosed(center.offset(-3,-1,-3),center.offset(3,4,3))){
            boolean wall=p.getX()==center.getX()-3||p.getX()==center.getX()+3||p.getZ()==center.getZ()-3||p.getZ()==center.getZ()+3||p.getY()==center.getY()-1||p.getY()==center.getY()+4;
            level.setBlock(p,wall?(p.getY()==center.getY()-1?Blocks.IRON_BLOCK:Blocks.GLASS).defaultBlockState():Blocks.AIR.defaultBlockState(),3);
        }
        var terminal=center.offset(2,0,0);level.setBlockAndUpdate(terminal,ModContent.MACHINES.get(MachineKind.DESCENT_CAPSULE).get().defaultBlockState());
        if(level.getBlockEntity(terminal)instanceof MachineBlockEntity machine){int adjacent=adjacentTarget(level.dimension(),center.getY()<=level.getMinBuildHeight()+7);if(adjacent>=0)machine.setRealmTarget(adjacent);machine.energy.set(64000);}
        level.setBlockAndUpdate(center.offset(-2,0,0),Blocks.SEA_LANTERN.defaultBlockState());data.rememberShelter(level,center);return true;
    }
    /** Compatibility command name: now follows the top-boundary adjacent ascent through a nearby terminal. */
    public static boolean returnSurface(ServerPlayer p){
        int target=adjacentTarget(p.level().dimension(),false);if(target<0)return false;
        for(BlockPos pos:BlockPos.betweenClosed(p.blockPosition().offset(-8,-8,-8),p.blockPosition().offset(8,8,8)))if(p.serverLevel().getBlockEntity(pos)instanceof MachineBlockEntity capsule&&capsule.kind()==MachineKind.DESCENT_CAPSULE&&p.blockPosition().distSqr(pos)<=64&&boundary(p.serverLevel(),pos)==1)return travel(p,target,capsule);
        return reject(p,"top_capsule_required");
    }
    private static boolean reject(ServerPlayer p,String key){p.displayClientMessage(Component.translatable("message.earths_core."+key),true);return false;}
    private static boolean consumeOxygen(ServerPlayer player){for(ItemStack stack:player.getInventory().items)if(stack.is(ModContent.DEEP_MATERIALS.get("oxygen_cell"))){stack.shrink(1);ItemStack empty=new ItemStack(ModContent.EMPTY_CAN.get());if(!player.getInventory().add(empty))player.drop(empty,false);return true;}return false;}
    public static double depth(ServerLevel level,BlockPos p){var layer=DeepLayer.at(level.dimension());return layer==null?0:layer.depth(GeologySavedData.get(level).column(level.getSeed(),p.getX(),p.getZ()),p.getY(),level);}
    public static void hazardTick(PlayerTickEvent.Post event){
        if(!(event.getEntity()instanceof ServerPlayer player)||!deep(player.level().dimension())||player.isCreative()||player.isSpectator()||player.tickCount%20!=0)return;
        if(com.liulichaoxi.earthscore.habitat.HabitatNetwork.protects(player)){com.liulichaoxi.earthscore.research.ScientificData.get(player.serverLevel()).visit(player,(int)Math.round(depth(player.serverLevel(),player.blockPosition())));return;}
        int oxygen=Math.max(0,player.getPersistentData().getInt("earths_core_oxygen")-20);if(protectedGear(player)&&oxygen==0&&consumeOxygen(player))oxygen=1200;player.getPersistentData().putInt("earths_core_oxygen",oxygen);
        if(protectedGear(player)&&oxygen>0&&oxygen<=100)player.displayClientMessage(Component.translatable("message.earths_core.oxygen_low",oxygen/20),true);
        if(!protectedGear(player)||oxygen==0){player.displayClientMessage(Component.translatable("message.earths_core.environment_warning"),true);player.hurt(player.damageSources().magic(),4);}
        else com.liulichaoxi.earthscore.research.ScientificData.get(player.serverLevel()).visit(player,(int)Math.round(depth(player.serverLevel(),player.blockPosition())));
        var column=GeologySavedData.get(player.serverLevel()).column(player.serverLevel().getSeed(),player.getBlockX(),player.getBlockZ());DeepProgressData.get(player.serverLevel()).recordDepth(column,depth(player.serverLevel(),player.blockPosition()));
    }
    private DeepRealms(){}
}
