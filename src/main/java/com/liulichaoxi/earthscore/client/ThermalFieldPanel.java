package com.liulichaoxi.earthscore.client;

import com.liulichaoxi.earthscore.energy.ThermalFieldLedger;
import com.liulichaoxi.earthscore.menu.EngineeringMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.components.*;
import net.minecraft.network.chat.Component;
import java.util.*;
import java.util.function.Consumer;

/** Instrument card over the existing editable industrial archive art; only acquired server data is rendered. */
public final class ThermalFieldPanel {
    private final EngineeringMenu menu;
    private final Font font;
    private final List<AbstractWidget> widgets=new ArrayList<>();
    private record Hover(Component text,int x,int y,int width){}
    private final List<Hover> hovers=new ArrayList<>();
    private int left,top;
    private boolean open;
    public ThermalFieldPanel(EngineeringMenu menu,Font font){this.menu=menu;this.font=font;}
    public void init(int x,int y,Consumer<AbstractWidget> add){
        left=x;top=y;widgets.clear();
        var commission=UiTheme.button(tr("commission"),left+18,top+230,128,18,b->{var mc=Minecraft.getInstance();if(mc.gameMode!=null)mc.gameMode.handleInventoryButtonClick(menu.containerId,74);});
        commission.setTooltip(Tooltip.create(tr("commission_hint")));widgets.add(commission);add.accept(commission);
        var back=UiTheme.button(Component.translatable("gui.earths_core.atlas_back"),left+330,top+230,54,18,b->show(false));widgets.add(back);add.accept(back);show(open);
    }
    public boolean open(){return open;}
    public void show(boolean value){open=value;widgets.forEach(w->w.visible=value);}
    private static Component tr(String key,Object... args){return Component.translatable("gui.earths_core.thermal_"+key,args);}
    private void text(GuiGraphics g,Component value,int x,int y,int width,int color){g.drawString(font,UiText.ellipsize(font,value.getString(),width),left+x,top+y,color,false);if(font.width(value)>width)hovers.add(new Hover(value,x,y,width));}
    private long count(int start){long value=0;for(int word=0;word<4;word++)value|=((long)menu.value(start+word)&65535)<<(word*16);return value;}
    private void bar(GuiGraphics g,int x,int y,int width,int value,int max,int color){g.fill(left+x,top+y,left+x+width,top+y+4,0xff535848);g.fill(left+x,top+y,left+x+width*Math.clamp(value,0,max)/max,top+y+3,color);}
    public void render(GuiGraphics g){
        hovers.clear();
        UiTheme.panel(g,"archive_panel",left,top,400,254);text(g,tr("title"),18,9,365,UiTheme.TITLE);
        int mode=Math.clamp(menu.value(109),0,4),result=Math.clamp(menu.value(110),0,ThermalFieldLedger.Result.values().length-1);
        var status=tr("mode_"+mode);if(result!=0&&result!=ThermalFieldLedger.Result.ALREADY_COMMISSIONED.ordinal())status=Component.empty().append(status).append(" · ").append(tr("result_"+ThermalFieldLedger.Result.values()[result].name().toLowerCase(Locale.ROOT)));
        text(g,status,18,31,365,UiTheme.AMBER);text(g,tr("context",menu.machine.getBlockPos().getX(),menu.machine.getBlockPos().getZ(),menu.depthMetres()),18,44,365,UiTheme.SECONDARY);
        g.fill(left+17,top+58,left+383,top+177,0xffdbd1ae);g.fill(left+202,top+60,left+203,top+175,0xffaaa082);
        boolean known=mode==1||mode==4;Component unknown=Component.translatable("gui.earths_core.unknown");
        text(g,tr("temperature"),24,64,169,UiTheme.INK);text(g,known?Component.literal(String.format(Locale.ROOT,"%.1f °C",menu.value(111)/10.0)):unknown,24,78,168,UiTheme.INK);
        text(g,tr("density"),218,64,157,UiTheme.INK);text(g,known?Component.literal(menu.value(112)+" HU / mB"):unknown,218,78,157,UiTheme.INK);
        bar(g,24,91,166,known?menu.value(112):0,18,UiTheme.AMBER);bar(g,218,91,157,known?menu.value(112):0,18,UiTheme.TEAL);
        text(g,tr("connectivity"),24,101,169,UiTheme.INK);text(g,known?Component.literal(String.format(Locale.ROOT,"%.2f %%",menu.value(113)/100.0)):unknown,24,114,169,UiTheme.INK);
        text(g,tr("flow"),218,101,157,UiTheme.INK);text(g,known?Component.literal(menu.value(114)+" mB / 20 tick"):unknown,218,114,157,UiTheme.INK);
        bar(g,24,126,166,known?menu.value(113):0,10000,UiTheme.TEAL);bar(g,218,126,157,known?menu.value(114):0,250,UiTheme.AMBER);
        text(g,tr("produced",known?Long.toString(count(115)):"?"),24,138,169,UiTheme.INK);text(g,tr("accepted",known?Long.toString(count(119)):"?"),218,138,157,UiTheme.INK);
        text(g,tr("lost",known?Long.toString(count(123)):"?"),24,151,169,UiTheme.INK);text(g,tr("heat",known?Long.toString(count(127)):"?"),218,151,157,UiTheme.INK);
        text(g,tr("paid",known?Long.toString(count(131)):"?"),24,164,169,UiTheme.INK);text(g,tr("operations",known?Long.toString(count(135)):"?"),218,164,157,UiTheme.INK);
        g.fill(left+17,top+180,left+383,top+222,0xffd5cba7);g.fill(left+17,top+180,left+383,top+181,0xffaaa082);
        UiText.bounded(g,font,tr(mode==0?"commission_hint":"model_hint"),left+20,top+185,360,36,UiTheme.INK);
        text(g,Component.translatable("gui.earths_core.energy",menu.value(0)*10),154,234,165,UiTheme.DATA);
    }
    public void renderTooltip(GuiGraphics g,int mx,int my){for(var h:hovers)if(mx>=left+h.x&&mx<left+h.x+h.width&&my>=top+h.y&&my<top+h.y+10)g.renderTooltip(font,UiText.lines(font,h.text.getString(),300),mx,my);}
}
