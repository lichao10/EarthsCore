package com.liulichaoxi.earthscore.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import java.util.*;

/** Read-only, portable evidence captured at certification; no client-side gameplay changes. */
public final class ScientificDossierScreen extends Screen {
    private final CompoundTag document;
    private UiViewport viewport;private int left,top,page,scroll;
    public ScientificDossierScreen(CompoundTag document){super(Component.translatable("science.earths_core.document"));this.document=document.copy();}
    @Override protected void init(){viewport=UiViewport.fit(width,height);width=viewport.width();height=viewport.height();left=(width-400)/2;top=(height-232)/2;
        addRenderableWidget(UiTheme.button(Component.translatable("gui.earths_core.previous"),left+13,top+208,45,18,b->{page=Math.max(0,page-1);scroll=0;}));
        addRenderableWidget(UiTheme.button(Component.translatable("gui.earths_core.next"),left+62,top+208,45,18,b->{page=Math.min(document.getList("proofs",Tag.TAG_COMPOUND).size(),page+1);scroll=0;}));
        addRenderableWidget(UiTheme.button(Component.translatable("gui.done"),left+337,top+208,49,18,b->onClose()));
    }
    public int proofPages(){return document.getList("proofs",Tag.TAG_COMPOUND).size();}
    public int page(){return page;}
    public int scrollOffset(){return scroll;}
    public int maxScroll(){return Math.max(0,UiText.lines(font,text().getString(),174).size()-16);}
    public boolean completedEarthArchive(){return document.getString("type").equals("EARTH_ARCHIVE")&&document.getLong("completed")>0&&proofPages()==7;}
    private void rightPage(GuiGraphics g){
        if(!completedEarthArchive()||page!=0){UiText.bounded(g,font,Component.translatable("science.earths_core.document_note"),left+208,top+35,173,162,UiTheme.INK);return;}
        g.fill(left+204,top+29,left+386,top+193,0xffd4c9a4);
        g.fill(left+204,top+29,left+386,top+32,UiTheme.AMBER);
        UiText.bounded(g,font,Component.translatable("science.earths_core.expedition_complete"),left+211,top+39,166,34,UiTheme.INK);
        UiText.bounded(g,font,Component.translatable("science.earths_core.expedition_epilogue"),left+211,top+78,166,82,UiTheme.INK);
        var rocks=new com.liulichaoxi.earthscore.geology.RockType[]{com.liulichaoxi.earthscore.geology.RockType.PERIDOTITE,com.liulichaoxi.earthscore.geology.RockType.BRIDGMANITE,com.liulichaoxi.earthscore.geology.RockType.LIQUID_IRON_NICKEL,com.liulichaoxi.earthscore.geology.RockType.IRON_NICKEL};
        for(int i=0;i<rocks.length;i++){g.pose().pushPose();g.pose().translate(left+215+i*42,top+165,0);g.pose().scale(1.5f,1.5f,1.5f);g.renderItem(new net.minecraft.world.item.ItemStack(com.liulichaoxi.earthscore.registry.ModContent.CORES.get(rocks[i]).get()),0,0);g.pose().popPose();}
    }
    private String heading(){return document.getString("name").isBlank()?Component.translatable("science.earths_core.type."+document.getString("type").toLowerCase(Locale.ROOT)).getString():document.getString("name");}
    private Component text(){if(page==0)return Component.translatable("science.earths_core.document_summary",heading(),document.getInt("x"),document.getInt("z"),document.getLong("started")/20,document.getLong("completed")/20,proofPages());var proof=document.getList("proofs",Tag.TAG_COMPOUND).getCompound(page-1);var value=Component.translatable("science.earths_core.goal."+proof.getString("key")).copy().append("\n\n"+proof.getInt("value")+" / "+proof.getInt("required")+"\n\n");for(var source:proof.getList("sources",Tag.TAG_COMPOUND))value.append(ScientificEvidenceText.describe((CompoundTag)source)).append("\n\n");return value;}
    @Override public void render(GuiGraphics g,int mx,int my,float partial){mx=viewport.x(mx);my=viewport.x(my);g.pose().pushPose();g.pose().scale(viewport.scale(),viewport.scale(),1);try{renderBackground(g,mx,my,partial);UiTheme.panel(g,"field_guide",left,top,400,232);g.drawString(font,UiText.ellipsize(font,heading(),362),left+18,top+9,UiTheme.TITLE,false);var lines=UiText.lines(font,text().getString(),174);int maximum=Math.max(0,lines.size()-16);scroll=Math.clamp(scroll,0,maximum);UiText.draw(g,font,lines,scroll,left+14,top+31,162,UiTheme.INK);if(maximum>0){g.fill(left+190,top+31,left+192,top+191,0xffb4aa87);int y=top+31+scroll*140/maximum;g.fill(left+190,y,left+192,y+20,0xffa8744c);}rightPage(g);g.drawString(font,(page+1)+" / "+(proofPages()+1),left+124,top+212,UiTheme.TITLE,false);for(var widget:renderables)widget.render(g,mx,my,partial);}finally{g.pose().popPose();}}
    @Override public boolean mouseScrolled(double x,double y,double sx,double sy){scroll=Math.max(0,scroll-(int)Math.signum(sy)*3);return true;}
    @Override public boolean mouseClicked(double x,double y,int button){return super.mouseClicked(viewport.x(x),viewport.x(y),button);}
    @Override public boolean mouseReleased(double x,double y,int button){return super.mouseReleased(viewport.x(x),viewport.x(y),button);}
    @Override public void mouseMoved(double x,double y){super.mouseMoved(viewport.x(x),viewport.x(y));}
    @Override public boolean isPauseScreen(){return false;}
}
