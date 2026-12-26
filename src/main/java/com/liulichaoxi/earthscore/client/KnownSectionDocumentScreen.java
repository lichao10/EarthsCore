package com.liulichaoxi.earthscore.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

/** The same measured/error/inferred/unknown notation, fixed to the paid archived snapshot. */
public final class KnownSectionDocumentScreen extends Screen {
    private final CompoundTag snapshot;
    private KnownSectionPanel panel;
    private UiViewport viewport;
    public KnownSectionDocumentScreen(CompoundTag record){
        super(Component.translatable("gui.earths_core.section_document"));snapshot=record.getCompound("snapshot").copy();
        snapshot.getCompound("sources").putUUID("document",record.getUUID("id"));snapshot.getCompound("sources").putLong("sealedAt",record.getLong("sealedAt"));
    }
    public static void open(CompoundTag record){Minecraft.getInstance().setScreen(new KnownSectionDocumentScreen(record));}
    public KnownSectionPanel panel(){return panel;}
    @Override protected void init(){
        viewport=UiViewport.fit(width,height);width=viewport.width();height=viewport.height();
        if(panel==null)panel=new KnownSectionPanel(snapshot,font,this::onClose);panel.init((width-400)/2,(height-254)/2,w->addRenderableWidget(w));
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        mx=viewport.x(mx);my=viewport.x(my);g.pose().pushPose();g.pose().scale(viewport.scale(),viewport.scale(),1);
        try{renderBackground(g,mx,my,partial);panel.render(g,mx,my);for(var widget:renderables)widget.render(g,mx,my,partial);panel.renderTooltip(g,mx,my);}
        finally{g.pose().popPose();}
    }
    @Override public boolean mouseScrolled(double x,double y,double sx,double sy){return panel.scroll(sy);}
    @Override public boolean mouseClicked(double x,double y,int button){return super.mouseClicked(viewport.x(x),viewport.x(y),button);}
    @Override public boolean mouseReleased(double x,double y,int button){return super.mouseReleased(viewport.x(x),viewport.x(y),button);}
    @Override public void mouseMoved(double x,double y){super.mouseMoved(viewport.x(x),viewport.x(y));}
    @Override public boolean isPauseScreen(){return false;}
}
