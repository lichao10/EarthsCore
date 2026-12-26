package com.liulichaoxi.earthscore.client;

import com.liulichaoxi.earthscore.menu.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.components.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;
import java.util.function.Consumer;

/** Live server costs and existing operating strategies, inside the current steel/paper instrument. */
public final class DrillingControlPanel {
    private final EngineeringMenu menu;private final Font font;private final List<Button> modes=new ArrayList<>(),loads=new ArrayList<>();
    private Button start,pause;private int left,top,mx,my;private Component tooltip;
    public DrillingControlPanel(EngineeringMenu menu,Font font){this.menu=menu;this.font=font;}
    private Component tr(String key,Object...args){return Component.translatable("drilling.earths_core."+key,args);}
    public CompoundTag data(){return menu.archiveSnapshot().getCompound("diagnostics");}
    private void send(int action,int value){var d=data();if(d.hasUUID("well"))PacketDistributor.sendToServer(new ArchiveNetwork.Request(menu.containerId,action,d.getUUID("well"),"",value,Math.floorDiv(menu.machine.getBlockPos().getX(),128),Math.floorDiv(menu.machine.getBlockPos().getZ(),128)));}
    public void init(int x,int y,Consumer<AbstractWidget> add,Runnable diagnostics){
        left=x;top=y;modes.clear();loads.clear();for(int i=0;i<3;i++){final int mode=i;var b=UiTheme.button(tr("mode_"+i),x+18,y+78+i*27,166,20,w->send(16,mode));modes.add(b);add.accept(b);}
        for(int i=0;i<3;i++){final int load=new int[]{75,100,125}[i];var b=UiTheme.button(Component.literal(load+"%"),x+18+i*57,y+154,52,16,w->send(18,load));b.setTooltip(Tooltip.create(tr("load_hint",load)));loads.add(b);add.accept(b);}
        start=UiTheme.button(Component.translatable("gui.earths_core.diagnostics_start"),x+18,y+174,80,18,b->send(11,0));pause=UiTheme.button(Component.translatable("gui.earths_core.diagnostics_pause"),x+104,y+174,80,18,b->send(9,0));add.accept(start);add.accept(pause);
        add.accept(UiTheme.button(Component.translatable("gui.earths_core.diagnostics_refresh"),x+18,y+230,80,18,b->send(12,0)));
        add.accept(UiTheme.button(Component.translatable("gui.earths_core.diagnostics_open"),x+104,y+230,80,18,b->diagnostics.run()));
    }
    private void text(GuiGraphics g,Component c,int x,int y,int width,int color){String s=c.getString();g.drawString(font,UiText.ellipsize(font,s,width),left+x,top+y,color,false);if(font.width(s)>width&&mx>=left+x&&mx<left+x+width&&my>=top+y&&my<top+y+11)tooltip=c;}
    private void row(GuiGraphics g,String key,int line,Object...args){text(g,tr(key,args),205,66+line*15,173,UiTheme.INK);}
    public void render(GuiGraphics g,int x,int y){
        mx=x;my=y;tooltip=null;var d=data();var q=d.getCompound("drilling");boolean supported=!q.isEmpty();
        for(int i=0;i<modes.size();i++){modes.get(i).active=supported&&q.getBoolean("editable")&&q.getInt("mode")!=i;modes.get(i).setTooltip(Tooltip.create(tr("mode_hint_"+i)));}
        for(int i=0;i<loads.size();i++)loads.get(i).active=supported&&q.getBoolean("editable")&&q.getInt("loadPercent")!=new int[]{75,100,125}[i];
        start.active=supported&&d.getBoolean("canStart");pause.active=d.getBoolean("active");
        text(g,tr("state",d.getInt("depth"),Component.translatable("well.earths_core.status."+d.getString("status").toLowerCase(Locale.ROOT))),18,50,360,UiTheme.SECONDARY);
        text(g,tr("choose_load",q.getInt("loadPercent")),18,64,166,UiTheme.DATA);UiText.bounded(g,font,tr("stop_to_change"),left+18,top+199,166,24,UiTheme.DATA);
        if(!supported){UiText.bounded(g,font,tr("unsupported"),left+205,top+66,173,145,UiTheme.INK);return;}
        row(g,"power",0,q.getInt("headFE"));row(g,"mud",1,q.getInt("mudMb"));row(g,"rate",2,q.getInt("ratePercent"));row(g,"wear",3,q.getInt("wearPercent"));row(g,"bit",4,q.getInt("bitRemaining"),q.getInt("bitCapacity"));row(g,"pipes",5,q.getInt("pipes"));row(g,"cooler",6,q.getInt("coolerFE"),q.getInt("coolerWater"));row(g,"drive",7,q.getInt("driveFE"));
        UiText.bounded(g,font,tr("quote_hint"),left+205,top+193,173,30,0xff706b53);
    }
    public void tooltip(GuiGraphics g,int x,int y){if(tooltip!=null)g.renderTooltip(font,UiText.lines(font,tooltip.getString(),240),x,y);}
}
