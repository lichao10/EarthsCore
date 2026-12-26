package com.liulichaoxi.earthscore.client;

import com.liulichaoxi.earthscore.logging.KnownSectionNetwork;
import com.liulichaoxi.earthscore.menu.EngineeringMenu;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.components.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;
import java.util.function.Consumer;

/** Two actual acquired well columns. Empty background remains unknown; connected segments are inferred. */
public final class KnownSectionPanel {
    private final EngineeringMenu menu;
    private final Font font;
    private final List<AbstractWidget> widgets=new ArrayList<>(),jointWidgets=new ArrayList<>();
    private final List<CompoundTag> candidates=new ArrayList<>();
    private Button leftButton,rightButton,depthButton;
    private UUID leftId,rightId;
    private CompoundTag section=new CompoundTag(),sources=new CompoundTag();
    private int left,top,mode,maxDepth=10000,sourceOffset,ticks,nextRequest,revision=-1;
    private int jointMode,jointOffset;
    private boolean jointView;
    private boolean open,sourceView,pending,pendingCandidates,pendingSeal;
    private static final int MEASURED=0xff24483f,ERROR=0xff825522,INFERRED=0xff44695e;
    private Component tooltip;
    private final boolean frozen;
    private int sealStatus,lastAction;
    private final Runnable close;
    public KnownSectionPanel(EngineeringMenu menu,Font font){this.menu=menu;this.font=font;revision=menu.knownSectionRevision;frozen=false;close=()->show(false);}
    public KnownSectionPanel(CompoundTag snapshot,Font font,Runnable close){
        menu=null;this.font=font;this.close=close;frozen=true;open=true;section=snapshot.getCompound("section").copy();sources=snapshot.getCompound("sources").copy();maxDepth=Math.clamp(section.getInt("maxDepth"),5000,60000);
        for(String side:List.of("left","right")){var well=section.getCompound(side);if(well.hasUUID("well")){var row=new CompoundTag();row.putUUID("id",well.getUUID("well"));row.putString("name",well.getString("name"));var pos=net.minecraft.core.BlockPos.of(well.getLong("pos"));row.putInt("x",pos.getX());row.putInt("z",pos.getZ());candidates.add(row);}}
        leftId=section.getCompound("left").hasUUID("well")?section.getCompound("left").getUUID("well"):null;rightId=section.getCompound("right").hasUUID("well")?section.getCompound("right").getUUID("well"):null;
    }
    public void init(int x,int y,Consumer<AbstractWidget> add){
        left=x;top=y;widgets.clear();jointWidgets.clear();
        leftButton=button(add,"section_left",16,30,178,b->cycle(true));rightButton=button(add,"section_right",206,30,178,b->cycle(false));
        button(add,"section_temperature",16,230,65,b->{mode=0;sourceView=false;jointView=false;visible();});
        button(add,"section_pressure",84,230,65,b->{mode=1;sourceView=false;jointView=false;visible();});
        button(add,"section_sonic",152,230,65,b->{mode=2;sourceView=false;jointView=false;visible();});
        button(add,"section_sources",220,230,54,b->{sourceView=!sourceView;jointView=false;visible();});
        var refresh=button(add,"atlas_refresh",278,230,50,b->request(0));refresh.active=!frozen;button(add,"atlas_back",332,230,52,b->close.run());
        depthButton=button(add,"section_depth",298,6,86,b->{maxDepth=maxDepth==60000?10000:maxDepth+10000;invalidate();pending=true;});
        depthButton.active=!frozen;depthButton.setMessage(Component.translatable("gui.earths_core.section_depth",maxDepth/1000));leftButton.active=rightButton.active=!frozen;
        var seal=button(add,"section_seal",220,6,74,b->request(2));seal.active=!frozen;
        button(add,"joint_compare",144,6,66,b->{jointView=!jointView;sourceView=false;jointOffset=0;visible();});
        for(int i=0;i<3;i++){final int tab=i;jointWidgets.add(button(add,"joint_tab_"+i,18+i*123,69,118,b->{jointMode=tab;jointOffset=0;sourceOffset=0;}));}
        visible();labels();
    }
    private Button button(Consumer<AbstractWidget> add,String key,int x,int y,int width,Button.OnPress action){var b=UiTheme.button(Component.translatable("gui.earths_core."+key),left+x,top+y,width,18,action);widgets.add(b);add.accept(b);return b;}
    public boolean open(){return open;}
    public void show(boolean value){open=value;visible();if(value&&!frozen){sourceOffset=0;request(0);}}
    private void visible(){widgets.forEach(w->w.visible=open);jointWidgets.forEach(w->w.visible=open&&jointView);}
    public void tick(){
        ticks++;if(!open||frozen)return;sync();
        if(pendingCandidates&&ticks>=nextRequest){pendingCandidates=false;request(0);}
        if(pendingSeal&&ticks>=nextRequest&&leftId!=null&&rightId!=null&&!leftId.equals(rightId)){pendingSeal=false;pending=false;request(2);}
        if(pending&&ticks>=nextRequest&&leftId!=null&&rightId!=null&&!leftId.equals(rightId)){pending=false;request(1);}
        if(depthButton!=null)depthButton.setMessage(Component.translatable("gui.earths_core.section_depth",maxDepth/1000));
    }
    private void cycle(boolean first){
        if(candidates.isEmpty())return;UUID current=first?leftId:rightId;int index=-1;
        for(int i=0;i<candidates.size();i++)if(candidates.get(i).getUUID("id").equals(current))index=i;
        var next=candidates.get((index+1)%candidates.size()).getUUID("id");if(first)leftId=next;else rightId=next;
        invalidate();pending=true;sourceOffset=0;labels();
    }
    private void invalidate(){menu.knownSectionSequence=menu.knownSectionSequence==Integer.MAX_VALUE?1:menu.knownSectionSequence+1;section=new CompoundTag();sources=new CompoundTag();}
    public void request(int action){
        if(frozen)return;
        if(ticks<nextRequest){if(action==1)pending=true;else if(action==2)pendingSeal=true;else pendingCandidates=true;return;}
        menu.knownSectionSequence=menu.knownSectionSequence==Integer.MAX_VALUE?1:menu.knownSectionSequence+1;
        lastAction=action;
        PacketDistributor.sendToServer(new KnownSectionNetwork.Request(menu.containerId,menu.knownSectionSequence,action,
                leftId==null?KnownSectionNetwork.NONE:leftId,rightId==null?KnownSectionNetwork.NONE:rightId,maxDepth));nextRequest=ticks+21;
    }
    private void sync(){
        if(frozen)return;
        if(revision==menu.knownSectionRevision)return;revision=menu.knownSectionRevision;var received=menu.knownSectionSnapshot();
        if(menu.knownSectionStatus==5){
            // Client ticks can outrun a busy server. Its real-tick gate remains authoritative;
            // retain the action and try again later instead of leaving an empty view permanently.
            if(lastAction==0)pendingCandidates=true;else if(lastAction==2)pendingSeal=true;else pending=true;
            nextRequest=ticks+21;return;
        }
        if(menu.knownSectionStatus!=0){section=new CompoundTag();sources=new CompoundTag();return;}
        if(received.getInt("action")==0){
            candidates.clear();for(var value:received.getList("candidates",Tag.TAG_COMPOUND)){var row=(CompoundTag)value;if(row.hasUUID("id"))candidates.add(row.copy());}
            if(candidates.stream().noneMatch(r->r.getUUID("id").equals(leftId)))leftId=candidates.isEmpty()?null:candidates.getFirst().getUUID("id");
            if(candidates.stream().noneMatch(r->r.getUUID("id").equals(rightId)))rightId=candidates.size()<2?null:candidates.get(1).getUUID("id");
            invalidate();pending=true;labels();
        }else{var value=received.getCompound("section");var a=value.getCompound("left");var b=value.getCompound("right");
            if(!a.hasUUID("well")||!b.hasUUID("well")||!a.getUUID("well").equals(leftId)||!b.getUUID("well").equals(rightId)||value.getInt("maxDepth")!=maxDepth)return;
            section=value.copy();sources=received.getCompound("sources").copy();sealStatus=received.getInt("sealStatus");sourceOffset=0;}
    }
    private Component wellLabel(UUID id){
        for(var row:candidates)if(row.getUUID("id").equals(id))return row.getString("name").isBlank()?Component.literal(row.getInt("x")+" / "+row.getInt("z")):Component.literal(row.getString("name"));
        return Component.translatable("gui.earths_core.unknown");
    }
    private void labels(){
        if(leftButton!=null){leftButton.setMessage(Component.translatable("gui.earths_core.section_left",wellLabel(leftId)));leftButton.setTooltip(Tooltip.create(leftButton.getMessage()));}
        if(rightButton!=null){rightButton.setMessage(Component.translatable("gui.earths_core.section_right",wellLabel(rightId)));rightButton.setTooltip(Tooltip.create(rightButton.getMessage()));}
    }
    public int candidateCount(){return candidates.size();}
    public boolean hasSection(){return section.contains("left")&&section.contains("right");}
    public int pointCount(boolean first){return section.getCompound(first?"left":"right").getList("points",Tag.TAG_COMPOUND).size();}
    public int correlationCount(){return section.getList("correlations",Tag.TAG_COMPOUND).size();}
    public boolean scroll(double delta){if(!open)return false;if(jointView&&jointMode!=2)jointOffset=Math.max(0,jointOffset-(int)Math.signum(delta)*3);else if(sourceView||jointView)sourceOffset=Math.max(0,sourceOffset-(int)Math.signum(delta)*3);return true;}
    public void render(GuiGraphics g,int mx,int my){
        sync();tooltip=null;UiTheme.panel(g,"archive_panel",left,top,400,254);
        text(g,Component.translatable("gui.earths_core.section_title"),18,9,120,UiTheme.TITLE,mx,my);
        text(g,Component.translatable(frozen?"gui.earths_core.section_frozen":sealStatus>0?"gui.earths_core.section_seal_"+Math.clamp(sealStatus,1,7):"gui.earths_core.section_status_"+Math.clamp(menu.knownSectionStatus,0,6)),18,52,365,UiTheme.AMBER,mx,my);
        if(jointView){renderJoint(g,mx,my);return;}
        if(sourceView){renderSources(g,mx,my);return;}
        g.fill(left+16,top+61,left+384,top+213,UiTheme.PAPER);
        text(g,Component.translatable("gui.earths_core.section_unknown"),171,81,57,UiTheme.INK,mx,my);
        if(!hasSection())return;
        String reading=mode==0?"temperature":mode==1?"pressure":"sonic";double[] limits=limits(reading);
        plot(g,section.getCompound("left"),section.getList("leftCurves",Tag.TAG_COMPOUND),reading,limits,45,165,mx,my);
        plot(g,section.getCompound("right"),section.getList("rightCurves",Tag.TAG_COMPOUND),reading,limits,235,355,mx,my);
        // Sparse matching contact intervals are a dashed hypothesis, never a filled generated rock column.
        for(var value:section.getList("correlations",Tag.TAG_COMPOUND)){
            var row=(CompoundTag)value;var a=row.getCompound("left");var b=row.getCompound("right");
            int ya=y((a.getInt("minDepth")+a.getInt("maxDepth"))/2),yb=y((b.getInt("minDepth")+b.getInt("maxDepth"))/2);
            for(int x=167;x<234;x+=5){int yy=ya+(yb-ya)*(x-167)/67;g.fill(left+x,top+yy,left+x+3,top+yy+1,ERROR);}
        }
        text(g,Component.translatable("gui.earths_core.section_legend"),18,216,365,UiTheme.SECONDARY,mx,my);
    }
    private double[] limits(String key){double min=Double.POSITIVE_INFINITY,max=Double.NEGATIVE_INFINITY;for(String side:List.of("left","right"))for(var v:section.getCompound(side).getList("points",Tag.TAG_COMPOUND)){
        var p=(CompoundTag)v;if(p.getInt("depth")>maxDepth)continue;double value=p.getDouble(key),error=p.getDouble(key+"Error");min=Math.min(min,value-error);max=Math.max(max,value+error);}
        if(!Double.isFinite(min))return new double[]{0,1};return new double[]{Math.max(0,min),Math.max(min+1,max)};}
    private int y(int depth){return 76+(int)(Math.clamp(depth,0,maxDepth)*130L/maxDepth);}
    private static int x(double value,double[] range,int min,int max){return min+(int)Math.round(Math.clamp((value-range[0])/(range[1]-range[0]),0,1)*(max-min));}
    private void plot(GuiGraphics g,CompoundTag well,ListTag curves,String key,double[] range,int minX,int maxX,int mx,int my){
        for(int depth=0;depth<=maxDepth;depth+=maxDepth/4){int yy=y(depth);g.fill(left+minX,top+yy,left+maxX,top+yy+1,0xffc5c0a3);text(g,Component.literal(depth%1000==0?Integer.toString(depth/1000):String.format(Locale.ROOT,"%.1f",depth/1000.0)),minX-23,yy-3,21,UiTheme.INK,mx,my);}
        var points=new HashMap<UUID,CompoundTag>();for(var value:well.getList("points",Tag.TAG_COMPOUND)){var p=(CompoundTag)value;if(p.hasUUID("id")&&p.getInt("depth")<=maxDepth)points.put(p.getUUID("id"),p);}
        for(var v:curves){var link=(CompoundTag)v;var a=points.get(link.getUUID("first"));var b=points.get(link.getUUID("second"));if(a==null||b==null)continue;
            int xa=x(a.getDouble(key),range,minX,maxX),xb=x(b.getDouble(key),range,minX,maxX),ya=y(a.getInt("depth")),yb=y(b.getInt("depth"));
            for(int yy=ya;yy<=yb;yy+=3){int xx=xa+(xb-xa)*(yy-ya)/Math.max(1,yb-ya);g.fill(left+xx,top+yy,left+xx+1,top+yy+2,INFERRED);}}
        for(var p:points.values()){
            double value=p.getDouble(key),error=p.getDouble(key+"Error");int xx=x(value,range,minX,maxX),yy=y(p.getInt("depth"));
            g.fill(left+x(value-error,range,minX,maxX),top+yy,left+x(value+error,range,minX,maxX)+1,top+yy+1,ERROR);
            g.fill(left+xx-1,top+yy-1,left+xx+2,top+yy+2,MEASURED);
            if(mx>=left+minX&&mx<=left+maxX&&Math.abs(my-(top+yy))<=3)tooltip=Component.translatable("gui.earths_core.section_reading",p.getInt("depth"),String.format(Locale.ROOT,"%.1f ± %.1f",value,error),Component.translatable("gui.earths_core.section_unit_"+mode),p.getLong("time"));
        }
        text(g,Component.translatable("gui.earths_core.section_range",String.format(Locale.ROOT,"%.0f–%.0f",range[0],range[1]),Component.translatable("gui.earths_core.section_unit_"+mode)),minX,63,maxX-minX,UiTheme.INK,mx,my);
        var sampleDepths=new TreeMap<Integer,List<CompoundTag>>();
        for(var v:well.getList("samples",Tag.TAG_COMPOUND)){var s=(CompoundTag)v;if(s.getInt("depth")<=maxDepth)sampleDepths.computeIfAbsent(s.getInt("depth"),d->new ArrayList<>()).add(s);}
        for(var entry:sampleDepths.entrySet()){
            int yy=y(entry.getKey());var samples=entry.getValue();
            boolean conflict=samples.stream().map(s->s.getString("rock")+"/"+s.getInt("generationVersion")+"/"+s.getInt("deepCrustVersion")).distinct().count()>1;
            g.fill(left+maxX+3,top+yy-1,left+maxX+6,top+yy+2,UiTheme.INK);
            if(conflict){g.fill(left+maxX+7,top+yy-3,left+maxX+9,top+yy,ERROR);g.fill(left+maxX+7,top+yy+1,left+maxX+9,top+yy+2,ERROR);}
            if(mx>=left+maxX&&mx<=left+maxX+11&&Math.abs(my-(top+yy))<=4){
                var detail=Component.literal(entry.getKey()+" m");if(conflict)detail.append(" · ").append(Component.translatable("gui.earths_core.section_conflict"));
                for(var s:samples)detail.append("\n").append(Component.translatable("geology.earths_core.rock."+s.getString("rock"))).append(" · "+s.getUUID("id"));tooltip=detail;
            }
        }
    }
    private void renderSources(GuiGraphics g,int mx,int my){
        g.fill(left+16,top+(jointView?90:70),left+384,top+213,UiTheme.PAPER);
        var lines=new ArrayList<Component>();lines.add(Component.translatable("gui.earths_core."+(jointView?"joint_context":"section_scope")));
        if(sources.hasUUID("document"))lines.add(Component.translatable("gui.earths_core.section_document_source",sources.getUUID("document").toString(),sources.getLong("sealedAt")));
        for(String side:List.of("left","right")){var well=section.getCompound(side);if(!well.hasUUID("well"))continue;
            lines.add(Component.literal(well.getString("name")+" · "+well.getUUID("well")));
            for(var value:well.getList("points",Tag.TAG_COMPOUND)){var p=(CompoundTag)value;lines.add(Component.translatable("gui.earths_core.section_point_source",p.getInt("depth"),p.getInt("measurementVersion"),p.getLong("time"),p.getUUID("id").toString()));}
            for(var value:well.getList("samples",Tag.TAG_COMPOUND)){var p=(CompoundTag)value;lines.add(Component.translatable("gui.earths_core.section_core_source",p.getInt("depth"),Component.translatable("geology.earths_core.rock."+p.getString("rock")),p.getLong("time"),p.getUUID("id").toString()));}
        }
        for(var value:section.getList("surveys",Tag.TAG_COMPOUND)){
            var s=(CompoundTag)value;Component reading;
            try{reading=SurveyText.value(com.liulichaoxi.earthscore.survey.SurveyMethod.valueOf(s.getString("method").toUpperCase(Locale.ROOT)),s.getInt("estimate"),s.getInt("error"));}
            catch(IllegalArgumentException unsupported){reading=Component.translatable("gui.earths_core.unknown");}
            lines.add(Component.translatable("gui.earths_core.section_survey_source",
                    Component.translatable("survey.earths_core.method."+s.getString("method")),s.getInt("minDepth"),s.getInt("maxDepth"),reading,s.getUUID("id").toString()));
            if(jointView)lines.add(Component.translatable("gui.earths_core.joint_survey_context",s.getInt("minX"),s.getInt("maxX"),s.getInt("minZ"),s.getInt("maxZ"),s.getLong("time")));
        }
        if(sources.getBoolean("exactCapacityReached"))lines.add(Component.translatable("gui.earths_core.section_capacity"));
        int count=jointView?10:12;sourceOffset=Math.clamp(sourceOffset,0,Math.max(0,lines.size()-count));
        for(int i=0;i<count&&sourceOffset+i<lines.size();i++)text(g,lines.get(sourceOffset+i),18,(jointView?92:72)+i*12,365,UiTheme.INK,mx,my);
    }
    public int jointComparisonCount(){return sources.getCompound("jointInterpretation").getList("differences",Tag.TAG_COMPOUND).size();}
    public int jointGradientCount(){return sources.getCompound("jointInterpretation").getList("gradients",Tag.TAG_COMPOUND).size();}
    public boolean jointView(){return jointView;}
    public int jointMode(){return jointMode;}
    private static String bounds(CompoundTag row,String key){var range=row.getList(key,Tag.TAG_DOUBLE);if(range.size()!=2)return "?";
        return String.format(Locale.ROOT,"%.1f…%.1f",Math.floor(range.getDouble(0)*10)/10,Math.ceil(range.getDouble(1)*10)/10);}
    private CompoundTag endpoint(CompoundTag refs,String key){if(!refs.hasUUID(key))return new CompoundTag();var id=refs.getUUID(key);
        for(String side:List.of("left","right"))for(var value:section.getCompound(side).getList("points",Tag.TAG_COMPOUND)){
            var point=(CompoundTag)value;if(point.hasUUID("id")&&point.getUUID("id").equals(id))return point;}
        return new CompoundTag();
    }
    private Component refs(CompoundTag row){var first=endpoint(row,"first");var last=endpoint(row,"last");
        var v=new int[]{first.getInt("generationVersion"),first.getInt("deepCrustVersion"),first.getInt("measurementVersion")};
        return Component.translatable("gui.earths_core.joint_refs",row.getInt("from"),row.getInt("to"),first.getLong("time"),last.getLong("time"),Arrays.toString(v),Math.min(first.getInt("quality"),last.getInt("quality")),
        row.hasUUID("first")?row.getUUID("first").toString():"?",row.hasUUID("last")?row.getUUID("last").toString():"?");}
    private void renderJoint(GuiGraphics g,int mx,int my){
        g.fill(left+16,top+89,left+384,top+213,UiTheme.PAPER);
        var data=sources.getCompound("jointInterpretation");
        if(data.getInt("schemaVersion")!=1){text(g,Component.translatable("gui.earths_core.joint_unavailable"),18,97,365,UiTheme.INK,mx,my);return;}
        text(g,Component.translatable("gui.earths_core.joint_bounds"),18,216,365,UiTheme.SECONDARY,mx,my);
        if(jointMode==2){renderSources(g,mx,my);return;}
        text(g,Component.translatable("gui.earths_core.joint_header_"+jointMode),18,91,365,UiTheme.INK,mx,my);
        var rows=data.getList(jointMode==0?"differences":"gradients",Tag.TAG_COMPOUND);jointOffset=Math.clamp(jointOffset,0,Math.max(0,rows.size()-9));
        if(rows.isEmpty())text(g,Component.translatable("gui.earths_core.joint_empty"),18,109,365,UiTheme.INK,mx,my);
        for(int i=0;i<9&&jointOffset+i<rows.size();i++){
            var row=rows.getCompound(jointOffset+i);int yy=105+i*12;
            if(jointMode==0){
                text(g,Component.literal(Integer.toString(row.getInt("depth"))),18,yy,51,UiTheme.INK,mx,my);
                if(row.getInt("status")!=0){text(g,Component.translatable("gui.earths_core.joint_unknown_"+row.getInt("status")),75,yy,305,UiTheme.INK,mx,my);continue;}
                for(int col=0;col<3;col++){String key=new String[]{"temperature","pressure","sonic"}[col];text(g,Component.literal(bounds(row,key)),75+col*103,yy,100,MEASURED,mx,my);}
                if(mx>=left+18&&mx<left+382&&my>=top+yy&&my<top+yy+11){var detail=Component.translatable("gui.earths_core.joint_difference_detail",row.getInt("depth"));
                    for(String key:List.of("temperature","pressure","sonic")){var b=row.getList(key,Tag.TAG_DOUBLE);int sign=b.getDouble(0)>0?1:b.getDouble(1)<0?2:0;detail.append("\n").append(Component.translatable("gui.earths_core.joint_value_"+key,bounds(row,key),Component.translatable("gui.earths_core.joint_sign_"+sign)));}
                    detail.append("\nA: ").append(refs(row.getCompound("left"))).append("\nB: ").append(refs(row.getCompound("right")));tooltip=detail;}
            }else{
                text(g,Component.literal((row.getBoolean("left")?"A ":"B ")+row.getInt("from")+"–"+row.getInt("to")),18,yy,129,UiTheme.INK,mx,my);
                text(g,Component.literal(bounds(row,"temperature")),153,yy,109,MEASURED,mx,my);text(g,Component.literal(bounds(row,"pressure")),269,yy,111,MEASURED,mx,my);
                if(mx>=left+18&&mx<left+382&&my>=top+yy&&my<top+yy+11)tooltip=Component.translatable("gui.earths_core.joint_gradient_detail",bounds(row,"temperature"),bounds(row,"pressure")).append("\n").append(refs(row));
            }
        }
    }
    private void text(GuiGraphics g,Component value,int x,int y,int width,int color,int mx,int my){g.drawString(font,UiText.ellipsize(font,value.getString(),width),left+x,top+y,color,false);if(font.width(value)>width&&mx>=left+x&&mx<left+x+width&&my>=top+y&&my<top+y+10)tooltip=value;}
    public void renderTooltip(GuiGraphics g,int mx,int my){if(tooltip!=null)g.renderTooltip(font,UiText.lines(font,tooltip.getString(),240),mx,my);}
}
