package com.liulichaoxi.earthscore.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import java.util.*;

/** Read-only server-resolved field paper, one acquired depth per page. */
public final class WellLogReportScreen extends Screen {
    private final CompoundTag document;
    private UiViewport viewport;
    private int left,top,page,scroll;
    public WellLogReportScreen(CompoundTag record){super(Component.translatable("item.earths_core.well_log_report"));document=record.copy();}
    public static void open(CompoundTag record){Minecraft.getInstance().setScreen(new WellLogReportScreen(record));}
    public int pointPages(){return document.getList("points",Tag.TAG_COMPOUND).size();}
    public int page(){return page;}
    @Override protected void init(){
        viewport=UiViewport.fit(width,height);width=viewport.width();height=viewport.height();left=(width-400)/2;top=(height-232)/2;
        addRenderableWidget(UiTheme.button(Component.translatable("gui.earths_core.previous"),left+13,top+208,45,18,b->{page=Math.max(0,page-1);scroll=0;}));
        addRenderableWidget(UiTheme.button(Component.translatable("gui.earths_core.next"),left+62,top+208,45,18,b->{page=Math.min(pointPages(),page+1);scroll=0;}));
        addRenderableWidget(UiTheme.button(Component.translatable("gui.done"),left+337,top+208,49,18,b->onClose()));
    }
    private Component text(){
        var value=Component.empty();
        if(page==0){
            value.append(Component.translatable("gui.earths_core.logging_selected",net.minecraft.core.BlockPos.of(document.getLong("pos")).getX(),net.minecraft.core.BlockPos.of(document.getLong("pos")).getY(),net.minecraft.core.BlockPos.of(document.getLong("pos")).getZ()));
            value.append("\n\n").append(Component.translatable("gui.earths_core.logging_depth",document.getInt("targetDepth")));
            value.append("\n\n").append(Component.translatable("gui.earths_core.logging_paid",document.getLong("energyPaid"),document.getInt("waterPaid"),document.getInt("wearPaid")));
            value.append("\n\n").append(Component.translatable("gui.earths_core.logging_version",document.getInt("generationVersion"),document.getInt("deepCrustVersion"),document.getInt("measurementVersion")));
            value.append("\n\n").append(Component.translatable("gui.earths_core.logging_run",document.getUUID("run").toString())).append("\n").append(Component.translatable("gui.earths_core.logging_well",document.getUUID("well").toString()));
        }else{
            var point=document.getList("points",Tag.TAG_COMPOUND).getCompound(page-1);
            value.append(Component.translatable("gui.earths_core.logging_depth",point.getInt("depth")));
            for(String key:List.of("temperature","pressure","sonic"))value.append("\n\n").append(Component.translatable("gui.earths_core.logging_"+key,number(point.getDouble(key)),number(point.getDouble(key+"Error"))));
            value.append("\n\n").append(Component.translatable("gui.earths_core.section_point_source",point.getInt("depth"),point.getInt("measurementVersion"),point.getLong("time"),point.getUUID("id").toString()));
        }
        return value;
    }
    private static String number(double value){return String.format(Locale.ROOT,"%.1f",value);}
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        mx=viewport.x(mx);my=viewport.x(my);g.pose().pushPose();g.pose().scale(viewport.scale(),viewport.scale(),1);
        try{
            renderBackground(g,mx,my,partial);UiTheme.panel(g,"field_guide",left,top,400,232);
            g.drawString(font,title,left+18,top+9,UiTheme.TITLE,false);
            var lines=UiText.lines(font,text().getString(),174);scroll=Math.clamp(scroll,0,Math.max(0,lines.size()-16));
            UiText.draw(g,font,lines,scroll,left+14,top+31,162,UiTheme.INK);
            UiText.bounded(g,font,Component.translatable("gui.earths_core.logging_future").copy().append("\n\n").append(Component.translatable("gui.earths_core.section_not_truth")),left+208,top+35,173,162,UiTheme.INK);
            g.drawString(font,(page+1)+" / "+(pointPages()+1),left+124,top+212,UiTheme.TITLE,false);
            for(var widget:renderables)widget.render(g,mx,my,partial);
        }finally{g.pose().popPose();}
    }
    @Override public boolean mouseScrolled(double x,double y,double sx,double sy){scroll=Math.max(0,scroll-(int)Math.signum(sy)*3);return true;}
    @Override public boolean mouseClicked(double x,double y,int button){return super.mouseClicked(viewport.x(x),viewport.x(y),button);}
    @Override public boolean mouseReleased(double x,double y,int button){return super.mouseReleased(viewport.x(x),viewport.x(y),button);}
    @Override public void mouseMoved(double x,double y){super.mouseMoved(viewport.x(x),viewport.x(y));}
    @Override public boolean isPauseScreen(){return false;}
}
