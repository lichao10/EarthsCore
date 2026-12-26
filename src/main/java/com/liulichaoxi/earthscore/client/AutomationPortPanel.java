package com.liulichaoxi.earthscore.client;

import com.liulichaoxi.earthscore.logistics.AutomationPorts;
import com.liulichaoxi.earthscore.menu.EngineeringMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import java.util.*;
import java.util.function.Consumer;

/** World-face capability controls over the existing editable archive panel. */
public final class AutomationPortPanel {
    private final EngineeringMenu menu;private final Font font;private final List<AbstractWidget> widgets=new ArrayList<>();
    private final Button[] modes=new Button[18];private int left,top;private boolean open;
    public AutomationPortPanel(EngineeringMenu menu,Font font){this.menu=menu;this.font=font;}
    private static Component tr(String key,Object... args){return Component.translatable("gui.earths_core.ports_"+key,args);}
    public void init(int x,int y,Consumer<AbstractWidget> add){
        left=x;top=y;widgets.clear();
        for(int resource=0;resource<3;resource++)for(var side:Direction.values()){
            int index=resource*6+side.ordinal();var button=UiTheme.button(mode(index),left+108+resource*92,top+58+side.ordinal()*25,86,18,b->{var mc=Minecraft.getInstance();if(mc.gameMode!=null)mc.gameMode.handleInventoryButtonClick(menu.containerId,AutomationPorts.ACTION_START+index);});
            button.setTooltip(Tooltip.create(tr("restriction_hint")));modes[index]=button;widgets.add(button);add.accept(button);
        }
        var back=UiTheme.button(Component.translatable("gui.earths_core.atlas_back"),left+330,top+230,54,18,b->show(false));widgets.add(back);add.accept(back);show(open);
    }
    private Component mode(int index){return tr("mode_"+Math.clamp(menu.value(AutomationPorts.DATA_START+index),0,3));}
    public boolean open(){return open;}public void show(boolean value){open=value;widgets.forEach(w->w.visible=value);}
    public void tick(){for(int i=0;i<modes.length;i++)if(modes[i]!=null)modes[i].setMessage(mode(i));}
    public void render(GuiGraphics g){
        UiTheme.panel(g,"archive_panel",left,top,400,254);
        g.drawString(font,tr("title"),left+18,top+9,UiTheme.TITLE,false);
        var pos=menu.machine.getBlockPos();g.drawString(font,UiText.ellipsize(font,tr("position",pos.getX(),pos.getY(),pos.getZ()).getString(),365),left+18,top+31,UiTheme.SECONDARY,false);
        for(int resource=0;resource<3;resource++)g.drawString(font,tr("resource_"+resource),left+112+resource*92,top+44,UiTheme.TITLE,false);
        for(var side:Direction.values())g.drawString(font,tr("face_"+side.getName()),left+20,top+63+side.ordinal()*25,UiTheme.TITLE,false);
        g.fill(left+15,top+205,left+385,top+227,UiTheme.PAPER);
        UiText.bounded(g,font,tr("restriction_hint"),left+18,top+207,365,19,UiTheme.INK);
    }
}
