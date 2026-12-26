package com.liulichaoxi.earthscore.client;

import com.liulichaoxi.earthscore.menu.*;
import com.liulichaoxi.earthscore.machine.MachineKind;
import com.liulichaoxi.earthscore.registry.ModContent;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.components.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;
import java.util.function.Consumer;

/** Existing steel instrument / paper ledger layout, backed exclusively by the server's live quote. */
public final class ProductionControlPanel {
    private final EngineeringMenu menu;private final Font font;private int left,top,mx,my;
    private final List<Button> valves=new ArrayList<>(),pressures=new ArrayList<>();private Button lift,start,pause,ledger,pressure;private Component tooltip;private boolean showLedger,showPressure;
    public ProductionControlPanel(EngineeringMenu menu,Font font){this.menu=menu;this.font=font;}
    private Component tr(String key,Object...args){return Component.translatable("production.earths_core."+key,args);}
    public CompoundTag data(){return menu.archiveSnapshot().getCompound("production");}
    private void send(int action,int value){var d=data();if(d.hasUUID("well"))PacketDistributor.sendToServer(new ArchiveNetwork.Request(menu.containerId,action,d.getUUID("well"),"",value,Math.floorDiv(menu.machine.getBlockPos().getX(),128),Math.floorDiv(menu.machine.getBlockPos().getZ(),128)));}
    public void init(int x,int y,Consumer<AbstractWidget> add,Runnable diagnostics){
        left=x;top=y;valves.clear();for(int i=0;i<5;i++){final int valve=i*25;var b=UiTheme.button(Component.literal(valve+"%"),x+18+i*34,y+123,32,18,w->send(14,valve));valves.add(b);add.accept(b);}
        start=UiTheme.button(Component.translatable("gui.earths_core.diagnostics_start"),x+18,y+154,80,18,b->send(11,0));pause=UiTheme.button(Component.translatable("gui.earths_core.diagnostics_pause"),x+104,y+154,80,18,b->send(9,0));add.accept(start);add.accept(pause);
        lift=UiTheme.button(Component.empty(),x+18,y+183,166,18,b->send(15,data().getBoolean("allowLift")?0:1));add.accept(lift);
        add.accept(UiTheme.button(Component.translatable("gui.earths_core.diagnostics_refresh"),x+18,y+230,80,18,b->send(13,0)));add.accept(UiTheme.button(Component.translatable("gui.earths_core.diagnostics_open"),x+104,y+230,80,18,b->diagnostics.run()));
        ledger=UiTheme.button(tr("ledger"),x+205,y+230,116,18,b->{showLedger=!showLedger;showPressure=false;});add.accept(ledger);
        pressure=UiTheme.button(tr("pressure_open"),x+326,y+6,58,18,b->{showPressure=!showPressure;showLedger=false;});add.accept(pressure);
        pressures.clear();int[] values={0,2000,10000,80000};for(int i=0;i<values.length;i++){int value=values[i];var button=UiTheme.button(Component.literal(Integer.toString(value/1000)),x+205+i*44,y+171,41,18,b->send(17,value));button.visible=false;pressures.add(button);add.accept(button);}
    }
    private void text(GuiGraphics g,Component value,int x,int y,int width,int color){String s=value.getString();g.drawString(font,UiText.ellipsize(font,s,width),left+x,top+y,color,false);if(font.width(s)>width&&mx>=left+x&&mx<left+x+width&&my>=top+y&&my<top+y+11)tooltip=value;}
    private void row(GuiGraphics g,String key,int line,Object...args){text(g,tr(key,args),205,65+line*12,173,UiTheme.INK);}
    public void render(GuiGraphics g,int mouseX,int mouseY){
        mx=mouseX;my=mouseY;tooltip=null;var d=data();boolean supported=d.getBoolean("supported"),editable=supported&&!d.getBoolean("readOnly");
        int[] pressureValues={0,2000,10000,80000};for(int i=0;i<pressures.size();i++){pressures.get(i).visible=supported&&showPressure;pressures.get(i).active=editable&&d.getInt("backPressureKPa")!=pressureValues[i];pressures.get(i).setTooltip(Tooltip.create(tr("pressure_hint",pressureValues[i]/1000)));}pressure.active=supported;pressure.setMessage(tr(showPressure?"pressure_live":"pressure_open"));
        for(int i=0;i<valves.size();i++){valves.get(i).active=editable&&d.getInt("valve")!=i*25;valves.get(i).setTooltip(Tooltip.create(tr("valve_hint",i*25)));}
        start.active=supported&&d.getBoolean("canStart");pause.active=d.getBoolean("active");lift.active=editable&&d.getString("fluid").equals("OIL");lift.setMessage(tr(d.getBoolean("allowLift")?"lift_on":"lift_off"));lift.setTooltip(Tooltip.create(tr("lift_hint")));
        g.renderItem(new ItemStack(ModContent.MACHINES.get(MachineKind.PRODUCTION_WELLHEAD).get()),left+24,top+66);g.fill(left+46,top+73,left+117,top+77,UiTheme.AMBER);g.renderItem(new ItemStack(ModContent.MACHINES.get(MachineKind.STORAGE_TANK).get()),left+123,top+66);
        text(g,tr("buffer",d.getInt("tankMb"),d.getInt("tankCapacity")),18,89,168,UiTheme.DATA);g.fill(left+18,top+104,left+184,top+109,0xff202b30);int fill=d.getInt("tankCapacity")<=0?0:(int)(166L*d.getInt("tankMb")/d.getInt("tankCapacity"));g.fill(left+18,top+104,left+18+fill,top+109,UiTheme.AMBER);
        text(g,tr("valve",d.getInt("valve")),18,112,168,UiTheme.DATA);text(g,tr(d.getBoolean("active")?"running":"stopped"),18,144,168,UiTheme.SECONDARY);text(g,tr("action_"+Math.clamp(d.getInt("actionResult"),0,2)),18,210,168,UiTheme.DATA);
        if(!supported){UiText.bounded(g,font,tr("unsupported"),left+205,top+65,173,145,UiTheme.INK);return;}
        if(showPressure){
            row(g,"pressure_model",0);row(g,"pressure_reference",1,String.format(Locale.ROOT,"%.2f",d.getInt("referenceKPa")/1000.0));row(g,"pressure_reservoir",2,String.format(Locale.ROOT,"%.2f",d.getInt("reservoirKPa")/1000.0));row(g,"pressure_back",3,String.format(Locale.ROOT,"%.1f",d.getInt("backPressureKPa")/1000.0));row(g,"pressure_drive",4,String.format(Locale.ROOT,"%.1f",d.getInt("drivePermille")/10.0));row(g,"next",5,d.getInt("nextMb"));row(g,"status",6,Component.translatable("well.earths_core.status."+d.getString("nextStatus").toLowerCase(Locale.ROOT)));row(g,"pressure_set",7);
            UiText.bounded(g,font,tr("pressure_model_hint"),left+205,top+195,173,31,0xff706b53);return;
        }
        ledger.setMessage(tr(showLedger?"live":"ledger"));if(showLedger){var receipt=d.getCompound("receipt");row(g,"source",0,d.getString("reservoir"));row(g,"total_volume",2,receipt.getLong("producedMb"));row(g,"total_head",4,receipt.getLong("paidFE"));row(g,"total_lift",6,receipt.getLong("liftFE"));row(g,"total_steps",8,receipt.getLong("meteredCycles"));UiText.bounded(g,font,tr("ledger_hint"),left+205,top+183,173,38,0xff706b53);return;}
        var status=Component.translatable("well.earths_core.status."+d.getString("nextStatus").toLowerCase(Locale.ROOT));row(g,"fluid",0,Component.translatable("fluid.earths_core."+d.getString("fluid").toLowerCase(Locale.ROOT)));row(g,"source",1,d.getString("reservoir"));row(g,"interval",2,d.getInt("top"),d.getInt("bottom"));row(g,"remaining",3,d.getLong("remaining"),d.getLong("initial"));row(g,"decline",4,String.format(Locale.ROOT,"%.1f",d.getInt("fraction")/10.0));row(g,"next",5,d.getInt("nextMb"));row(g,"fee",6,d.getInt("headFE"),d.getInt("liftFE"));row(g,"mix",7,d.getInt("oil"),d.getInt("gas"),d.getInt("water"));row(g,"status",8,status);
        text(g,tr(d.getString("fluid").equals("NATURAL_GAS")?"gas_flow":d.getBoolean("liftReady")?"oil_lift":"oil_natural"),205,177,173,0xff2b625f);
        UiText.bounded(g,font,tr(d.getBoolean("infinite")?"infinite":"quote_hint"),left+205,top+190,173,20,0xff706b53);
    }
    public void tooltip(GuiGraphics g,int x,int y){if(tooltip!=null)g.renderTooltip(font,UiText.lines(font,tooltip.getString(),240),x,y);}
}
