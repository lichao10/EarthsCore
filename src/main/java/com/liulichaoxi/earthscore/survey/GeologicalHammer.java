package com.liulichaoxi.earthscore.survey;
import com.liulichaoxi.earthscore.geology.*;
import com.liulichaoxi.earthscore.registry.ModContent;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
public final class GeologicalHammer{
    public static void sample(PlayerInteractEvent.RightClickBlock event){
        if(!event.getItemStack().is(ModContent.GEOLOGICAL_HAMMER)||!(event.getLevel()instanceof ServerLevel level)||!(event.getEntity()instanceof ServerPlayer player))return;
        var pos=event.getPos();if(!level.mayInteract(player,pos))return;var state=level.getBlockState(pos);
        RockType rock=state.is(Blocks.SANDSTONE)||state.is(Blocks.RED_SANDSTONE)?RockType.SANDSTONE:state.is(Blocks.DEEPSLATE)||state.is(Blocks.TUFF)?RockType.SHALE:state.is(Blocks.CALCITE)?RockType.LIMESTONE:state.is(Blocks.GRANITE)?RockType.GRANITE:null;
        if(state.is(Blocks.BASALT)||state.is(Blocks.POLISHED_BASALT)||state.is(Blocks.SMOOTH_BASALT))rock=RockType.BASALT;
        for(var entry:ModContent.DEEP_ROCKS.entrySet())if(state.is(entry.getValue()))rock=entry.getKey();
        if(rock==null)return;double depth=com.liulichaoxi.earthscore.world.DeepRealms.deep(level.dimension())?com.liulichaoxi.earthscore.world.DeepRealms.depth(level,pos):Math.max(0,level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,pos.getX(),pos.getZ())-1-pos.getY());if(!level.destroyBlock(pos,false,player))return;ItemStack sample=SampleProvenance.core(rock,level,pos,depth,"geological_hammer",null);if(!player.getInventory().add(sample))player.drop(sample,false);
        event.getItemStack().hurtAndBreak(1,player,player.getEquipmentSlotForItem(event.getItemStack()));event.setCanceled(true);event.setCancellationResult(InteractionResult.SUCCESS);
    }
    private GeologicalHammer(){}
}
