package com.liulichaoxi.earthscore.client;

import com.liulichaoxi.earthscore.registry.ModContent;
import com.liulichaoxi.earthscore.robotics.PressureRoverEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;

/** Render the exact editable volumetric vehicle mesh used by its physical packed item. */
public final class PressureRoverRenderer extends EntityRenderer<PressureRoverEntity> {
    private final net.minecraft.client.renderer.entity.ItemRenderer items;
    public PressureRoverRenderer(EntityRendererProvider.Context c){super(c);items=c.getItemRenderer();shadowRadius=.45F;}
    @Override public void render(PressureRoverEntity rover,float yaw,float partial,PoseStack p,MultiBufferSource b,int light){
        p.pushPose();p.translate(0,.5,0);p.mulPose(Axis.YP.rotationDegrees(180-yaw));var stack=new ItemStack(rover.vehicleItem());var model=items.getModel(stack,rover.level(),null,rover.getId());items.render(stack,ItemDisplayContext.NONE,false,p,b,light,OverlayTexture.NO_OVERLAY,model);p.popPose();
        if(rover.displayLiner()){p.pushPose();p.mulPose(Axis.YP.rotationDegrees(180-yaw));p.translate(.367,.47,-.10);p.mulPose(Axis.ZP.rotationDegrees(90));p.scale(.30F,.30F,.30F);var liner=new ItemStack(ModContent.PHASE_INSULATION_LINER.get());items.render(liner,ItemDisplayContext.NONE,false,p,b,light,OverlayTexture.NO_OVERLAY,items.getModel(liner,rover.level(),null,rover.getId()));p.popPose();}
        super.render(rover,yaw,partial,p,b,light);
    }
    @Override public ResourceLocation getTextureLocation(PressureRoverEntity rover){return net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS;}
}
