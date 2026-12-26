package com.liulichaoxi.earthscore.registry;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import java.util.List;

/** A craftable blank binder; only paid server certification writes a completed dossier. */
public final class ProjectDossierItem extends Item {
    public ProjectDossierItem(){super(new Properties().stacksTo(1));}
    public static CompoundTag document(ItemStack stack){return stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getCompound("earths_core_dossier");}
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        var item=player.getItemInHand(hand);
        if(player instanceof net.minecraft.server.level.ServerPlayer server){
            var document=document(item);
            if(document.hasUUID("id")&&document.getLong("completed")>0)
                com.liulichaoxi.earthscore.research.ScientificData.get(server.serverLevel()).project(document.getUUID("id"))
                    .filter(p->p.bound()&&p.type.name().equals(document.getString("type"))&&p.completed==document.getLong("completed"))
                    .ifPresent(p->com.liulichaoxi.earthscore.research.ExpeditionMilestones.certified(server,p));
        }
        if(player instanceof net.minecraft.server.level.ServerPlayer server&&item.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().contains(com.liulichaoxi.earthscore.logging.KnownSectionDocuments.ITEM_TAG))
            com.liulichaoxi.earthscore.logging.KnownSectionDocumentNetwork.open(server,item);
        return InteractionResultHolder.sidedSuccess(item,level.isClientSide);
    }
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> tooltip,TooltipFlag flag){var reference=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getCompound(com.liulichaoxi.earthscore.logging.KnownSectionDocuments.ITEM_TAG);if(reference.hasUUID("id")){tooltip.add(Component.translatable("gui.earths_core.section_frozen"));return;}var record=document(stack);if(record.hasUUID("id")&&record.getLong("completed")>0){tooltip.add(Component.translatable("science.earths_core.bound_dossier",record.getLong("completed")/20));tooltip.add(Component.translatable("science.earths_core.open_dossier"));}else tooltip.add(Component.translatable("science.earths_core.blank_dossier"));}
}
