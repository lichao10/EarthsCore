package com.liulichaoxi.earthscore.research;

import com.liulichaoxi.earthscore.EarthsCore;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Vanilla milestones mirror earned certificates; they never replace scientific evidence. */
@EventBusSubscriber(modid=EarthsCore.MODID)
public final class ExpeditionMilestones {
    private static void award(ServerPlayer player,String name){
        var advancement=player.getServer().getAdvancements().get(ResourceLocation.fromNamespaceAndPath(EarthsCore.MODID,"expedition/"+name));
        if(advancement!=null)player.getAdvancements().award(advancement,"certified");
    }
    public static void certified(ServerPlayer player,ScientificData.Project project){
        if(!project.bound()||!project.type.supportsRequirements(project.requirementsVersion))return;
        // Resolve the actual server record, never a client claim or an item's editable tag.
        var actual=ScientificData.get(player.serverLevel()).project(project.id);
        if(actual.isEmpty()||actual.get()!=project)return;
        award(player,"root");award(player,project.type.id());
    }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event){
        if(event.getEntity() instanceof ServerPlayer player)
            for(var project:ScientificData.get(player.serverLevel()).completed())
                if(project.creator.equals(player.getUUID()))certified(player,project);
    }
    private ExpeditionMilestones(){}
}
