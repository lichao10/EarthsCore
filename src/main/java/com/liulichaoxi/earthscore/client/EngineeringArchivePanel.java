package com.liulichaoxi.earthscore.client;

import com.liulichaoxi.earthscore.drilling.*;
import com.liulichaoxi.earthscore.menu.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.components.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;
import java.util.function.Consumer;

/** An expanded instrument view inside the existing container; hidden slots cannot receive clicks. */
public final class EngineeringArchivePanel {
    private final EngineeringMenu menu;
    private final Font font;
    private final List<AbstractWidget> widgets=new ArrayList<>(),mapWidgets=new ArrayList<>(),projectWidgets=new ArrayList<>();
    private final List<AbstractWidget> telemetryWidgets=new ArrayList<>();
    private final List<AbstractWidget> scienceWidgets=new ArrayList<>();
    private final List<AbstractWidget> diagnosticWidgets=new ArrayList<>();
    private final List<AbstractWidget> productionWidgets=new ArrayList<>();
    private ProductionControlPanel productionPanel;
    private DrillingControlPanel drillingPanel;
    private final List<AbstractWidget> drillingWidgets=new ArrayList<>();
    private Button productionOpen;
    private Button diagnosticStart,diagnosticPause,diagnosticRepair,diagnosticRecipe;
    private int diagnosticPage,diagnosticIndex;
    private String diagnosticSelection="";
    private Button scienceOpen;
    private EditBox scienceName;
    private UUID scienceSelected;
    private int scienceType,scienceIndex,scienceTypePage;
    private final List<Button> scienceTypeButtons=new ArrayList<>();
    private EditBox name,target;
    private CompoundTag snapshot=new CompoundTag();
    private UUID selected=new UUID(0,0);
    private int left,top,tab,detail,page,cx,cz,cellX,cellZ,ticks,sectionOffset,evidenceOffset;
    private Button detailButton;
    private final List<Button> budgetModes=new ArrayList<>();
    private boolean open;
    private boolean habitatView;
    private boolean magneticView;
    private Component tooltip;
    private int renderMouseX,renderMouseY;
    public EngineeringArchivePanel(EngineeringMenu menu,Font font){this.menu=menu;this.font=font;var p=menu.machine.getBlockPos();cx=cellX=Math.floorDiv(p.getX(),128);cz=cellZ=Math.floorDiv(p.getZ(),128);tab=menu.kind().wellhead()?1:0;}
    public void init(int x,int y,Consumer<AbstractWidget> add){
        left=x;top=y;widgets.clear();mapWidgets.clear();projectWidgets.clear();telemetryWidgets.clear();scienceWidgets.clear();diagnosticWidgets.clear();productionWidgets.clear();drillingWidgets.clear();scienceTypeButtons.clear();
        addButton(add,"atlas_map",16,29,86,b->{tab=0;visible();},null);
        addButton(add,"atlas_projects",107,29,100,b->{tab=1;visible();},null);
        addButton(add,"atlas_evidence",212,29,110,b->{tab=2;evidenceOffset=0;visible();},null);
        if(menu.kind()==com.liulichaoxi.earthscore.machine.MachineKind.MISSION_CONTROL)addButton(add,"atlas_telemetry",327,29,57,b->{tab=3;evidenceOffset=0;visible();},null);
        if(menu.kind().wellhead()){
            productionOpen=UiTheme.button(Component.translatable("production.earths_core.open"),left+282,top+6,102,18,b->{tab=6;visible();request(0,"",0);});widgets.add(productionOpen);add.accept(productionOpen);
            productionPanel=new ProductionControlPanel(menu,font);productionPanel.init(left,top,w->{widgets.add(w);productionWidgets.add(w);add.accept(w);},()->tab(5));
            drillingPanel=new DrillingControlPanel(menu,font);drillingPanel.init(left,top,w->{widgets.add(w);drillingWidgets.add(w);add.accept(w);},()->tab(5));
            addButton(add,"drilling_open",205,207,173,b->tab(7),diagnosticWidgets);
            addButton(add,"diagnostics_open",327,29,57,b->{tab=5;visible();request(0,"",0);},null);
            addButton(add,"previous",16,230,23,b->{diagnosticPage=Math.max(0,diagnosticPage-1);selectDiagnostic(diagnosticPage*8);},diagnosticWidgets).setMessage(Component.literal("<"));
            addButton(add,"next",42,230,23,b->{diagnosticPage=Math.min(Math.max(0,(diagnosticRows().size()-1)/8),diagnosticPage+1);selectDiagnostic(diagnosticPage*8);},diagnosticWidgets).setMessage(Component.literal(">"));
            diagnosticStart=addButton(add,"diagnostics_start",68,230,48,b->diagnosticRequest(11),diagnosticWidgets);
            diagnosticPause=addButton(add,"diagnostics_pause",119,230,48,b->diagnosticRequest(9),diagnosticWidgets);
            diagnosticRepair=addButton(add,"diagnostics_repair",170,230,48,b->diagnosticRequest(10),diagnosticWidgets);
            diagnosticRecipe=addButton(add,"diagnostics_recipe",221,230,53,b->diagnosticRecipe(),diagnosticWidgets);
            addButton(add,"diagnostics_refresh",277,230,48,b->request(0,"",0),diagnosticWidgets);
        }
        addButton(add,"atlas_back",330,230,54,b->show(false),null);
        addButton(add,"telemetry_data",16,230,55,b->{habitatView=false;magneticView=false;evidenceOffset=0;},telemetryWidgets);
        addButton(add,"habitat_data",74,230,55,b->{habitatView=true;magneticView=false;evidenceOffset=0;},telemetryWidgets);
        var magnetic=UiTheme.button(Component.translatable("magnetic.earths_core.open"),left+132,top+230,58,18,b->{magneticView=true;habitatView=false;evidenceOffset=0;});widgets.add(magnetic);telemetryWidgets.add(magnetic);add.accept(magnetic);
        scienceOpen=addButton(add,"science_open",204,230,121,b->{tab=4;visible();selectScience(0);},null);
        for(int i=0;i<6;i++){final int row=i;var b=UiTheme.button(Component.empty(),left+18,top+65+i*20,168,18,w->{scienceType=scienceTypePage*6+row;scienceIndex=0;selectScience(0);});widgets.add(b);scienceWidgets.add(b);scienceTypeButtons.add(b);add.accept(b);}
        var typePrev=addButton(add,"previous",18,184,20,b->scienceTypePage(-1),scienceWidgets);typePrev.setHeight(15);typePrev.setMessage(Component.literal("<"));
        var typeNext=addButton(add,"next",166,184,20,b->scienceTypePage(1),scienceWidgets);typeNext.setHeight(15);typeNext.setMessage(Component.literal(">"));
        addButton(add,"previous",16,230,42,b->selectScience(scienceIndex-1),scienceWidgets);addButton(add,"next",61,230,42,b->selectScience(scienceIndex+1),scienceWidgets);
        addButton(add,"science_create",108,230,70,b->scienceRequest(4,"",scienceType),scienceWidgets);addButton(add,"science_bind",183,230,70,b->scienceRequest(6,"",0),scienceWidgets);addButton(add,"science_import",258,230,67,b->scienceRequest(7,"",0),scienceWidgets);
        scienceName=new EditBox(font,left+18,top+202,120,16,Component.translatable("gui.earths_core.project_name"));scienceName.setMaxLength(48);scienceName.setBordered(false);scienceName.setTextColor(UiTheme.DATA);scienceName.setTextShadow(false);widgets.add(scienceName);scienceWidgets.add(scienceName);add.accept(scienceName);addButton(add,"project_save",143,201,43,b->scienceRequest(8,scienceName.getValue(),0),scienceWidgets);
        for(var direction:new Object[][]{{"W",16,-1,0},{"N",45,0,-1},{"S",74,0,1},{"E",103,1,0}}){
            var b=UiTheme.button(Component.literal((String)direction[0]),left+(int)direction[1],top+230,26,18,button->{cx+=(int)direction[2];cz+=(int)direction[3];cellX=cx;cellZ=cz;request(0,"",0);});widgets.add(b);mapWidgets.add(b);add.accept(b);
        }
        addButton(add,"atlas_refresh",134,230,56,b->request(0,"",0),mapWidgets);
        addButton(add,"previous",16,230,65,b->page=Math.max(0,page-1),projectWidgets);
        addButton(add,"next",86,230,65,b->page=Math.min(Math.max(0,(projects().size()-1)/7),page+1),projectWidgets);
        detailButton=addButton(add,"project_details",204,230,94,b->{detail=(detail+1)%5;sectionOffset=0;visible();},projectWidgets);
        addButton(add,"project_save",326,109,49,b->{request(1,name.getValue(),0);if(!target.getValue().isEmpty())try{request(2,"",Integer.parseInt(target.getValue()));}catch(NumberFormatException ignored){}},projectWidgets);
        addButton(add,"seal",307,199,68,b->request(3,"",0),projectWidgets);
        budgetModes.clear();for(int i=0;i<3;i++){int mode=i;var b=addButton(add,new String[]{"balanced","careful","fast"}[i],205+i*57,207,53,w->request(16,"",mode),projectWidgets);b.setTooltip(Tooltip.create(Component.translatable("gui.earths_core.budget_select_here")));budgetModes.add(b);}
        name=new EditBox(font,left+206,top+78,168,16,Component.translatable("gui.earths_core.project_name"));name.setMaxLength(48);name.setBordered(false);name.setTextColor(UiTheme.INK);widgets.add(name);projectWidgets.add(name);add.accept(name);
        target=new EditBox(font,left+206,top+110,88,16,Component.translatable("gui.earths_core.project_target"));target.setMaxLength(7);target.setFilter(s->s.matches("[0-9]{0,7}"));target.setBordered(false);target.setTextColor(UiTheme.INK);widgets.add(target);projectWidgets.add(target);add.accept(target);
        name.setTextShadow(false);target.setTextShadow(false);
        if(!selectedProject().isEmpty())select(selectedProject());
        visible();
    }
    private Button addButton(Consumer<AbstractWidget> add,String key,int x,int y,int w,Button.OnPress press,List<AbstractWidget> group){var b=UiTheme.button(Component.translatable("gui.earths_core."+key),left+x,top+y,w,18,press);widgets.add(b);if(group!=null)group.add(b);add.accept(b);return b;}
    public boolean open(){return open;}
    public int tab(){return tab;}
    public void tab(int value){tab=Math.clamp(value,0,7);if(tab>=5&&!menu.kind().wellhead())tab=1;if(tab==3&&menu.kind()!=com.liulichaoxi.earthscore.machine.MachineKind.MISSION_CONTROL)tab=2;visible();if(tab>=5&&open)request(0,"",0);}
    public void show(boolean value){open=value;visible();if(open)request(0,"",0);}
    private void visible(){
        if(detailButton!=null){var text=Component.translatable("gui.earths_core.project_view_"+((detail+1)%5));detailButton.setMessage(text);detailButton.setTooltip(Tooltip.create(text));}
        for(var widget:widgets)widget.visible=open;
        for(var widget:mapWidgets)widget.visible=open&&tab==0;
        for(var widget:projectWidgets)widget.visible=open&&tab==1;
        for(var widget:telemetryWidgets)widget.visible=open&&tab==3;
        for(var widget:scienceWidgets)widget.visible=open&&tab==4;
        for(var widget:diagnosticWidgets)widget.visible=open&&tab==5;
        for(var widget:productionWidgets)widget.visible=open&&tab==6;
        for(var widget:drillingWidgets)widget.visible=open&&tab==7;
        if(productionOpen!=null)productionOpen.visible=open&&tab!=6;
        updateScienceTypes();
        if(scienceOpen!=null){scienceOpen.visible=open&&tab!=4&&tab!=5&&tab!=6;scienceOpen.setX(left+(tab==1?156:204));scienceOpen.setWidth(tab==1?43:121);}
        for(var widget:projectWidgets)if(widget==name||widget==target||widget.getY()==top+109||widget.getY()==top+199)widget.visible=open&&tab==1&&detail==0;
        for(var b:budgetModes)b.visible=open&&tab==1&&detail==2;
    }
    public void tick(){if(open&&++ticks%40==0)request(0,"",0);}
    public void request(int action,String text,int value){PacketDistributor.sendToServer(new ArchiveNetwork.Request(menu.containerId,action==0&&tab>=5?tab==6?13:12:action,selected,text,value,cx,cz));}
    private void updateScienceTypes(){var types=com.liulichaoxi.earthscore.research.ScientificProjectType.values();for(int i=0;i<scienceTypeButtons.size();i++){int index=scienceTypePage*6+i;var b=scienceTypeButtons.get(i);b.visible=open&&tab==4&&index<types.length;if(index<types.length){var text=Component.translatable(types[index].key());b.setMessage(text);b.setTooltip(Tooltip.create(text));}}}
    private void scienceTypePage(int direction){scienceTypePage=Math.clamp(scienceTypePage+direction,0,(com.liulichaoxi.earthscore.research.ScientificProjectType.values().length-1)/6);scienceType=scienceTypePage*6;scienceIndex=0;updateScienceTypes();selectScience(0);}
    public int scientificTypePage(){return scienceTypePage;}
    public int scientificType(){return scienceType;}
    private void scienceRequest(int action,String text,int value){PacketDistributor.sendToServer(new ArchiveNetwork.Request(menu.containerId,action,scienceSelected==null?new UUID(0,0):scienceSelected,text,value,cx,cz));}
    private List<CompoundTag> scienceRows(){List<CompoundTag> rows=new ArrayList<>();String type=com.liulichaoxi.earthscore.research.ScientificProjectType.values()[scienceType].name();for(var value:snapshot.getCompound("science").getList("projects",Tag.TAG_COMPOUND)){var row=(CompoundTag)value;if(row.getString("type").equals(type))rows.add(row);}return rows;}
    private CompoundTag scienceProject(){return scienceRows().stream().filter(p->p.hasUUID("id")&&p.getUUID("id").equals(scienceSelected)).findFirst().orElse(new CompoundTag());}
    private void selectScience(int index){var rows=scienceRows();scienceIndex=Math.clamp(index,0,Math.max(0,rows.size()-1));scienceSelected=rows.isEmpty()?null:rows.get(scienceIndex).getUUID("id");scienceName.setValue(scienceProject().getString("name"));scienceRequest(5,"",0);}
    public int scientificProjectCount(){return snapshot.getCompound("science").getList("projects",Tag.TAG_COMPOUND).size();}
    public int scienceGoalCount(){return scienceProject().getList("goals",Tag.TAG_COMPOUND).size();}
    public boolean scienceBound(){return scienceProject().getLong("completed")>0;}
    public int scienceAction(){return snapshot.getInt("scienceAction");}
    public String scienceName(){return scienceProject().getString("name");}
    private List<CompoundTag> projects(){var list=snapshot.getList("projects",Tag.TAG_COMPOUND);List<CompoundTag> rows=new ArrayList<>();for(var value:list)rows.add((CompoundTag)value);return rows;}
    private CompoundTag selectedProject(){return projects().stream().filter(p->p.hasUUID("uuid")&&p.getUUID("uuid").equals(selected)).findFirst().orElse(new CompoundTag());}
    private void select(CompoundTag p){if(!p.hasUUID("uuid"))return;selected=p.getUUID("uuid");sectionOffset=0;name.setValue(p.getString("projectName"));target.setValue(String.valueOf(p.getInt("targetDepth")));if(!p.getBoolean("sectionDetailsLoaded"))request(0,"",0);}
    private void sync(){
        if(snapshot==menu.archiveSnapshot()||!menu.archiveSnapshot().contains("centerX"))return;snapshot=menu.archiveSnapshot();cx=snapshot.getInt("centerX");cz=snapshot.getInt("centerZ");
        var science=snapshot.getCompound("science");if(science.hasUUID("selected")){var id=science.getUUID("selected");for(var row:science.getList("projects",Tag.TAG_COMPOUND)){var p=(CompoundTag)row;if(p.hasUUID("id")&&p.getUUID("id").equals(id)&&p.getString("type").equals(com.liulichaoxi.earthscore.research.ScientificProjectType.values()[scienceType].name())){scienceSelected=id;if(!scienceName.isFocused())scienceName.setValue(p.getString("name"));}}}
        if(selectedProject().isEmpty()&&!projects().isEmpty())select(projects().getFirst());
        else if(!selectedProject().isEmpty()){if(!name.isFocused())name.setValue(selectedProject().getString("projectName"));if(!target.isFocused())target.setValue(String.valueOf(selectedProject().getInt("targetDepth")));}
    }
    public boolean synchronizedRecords(){return snapshot.contains("cells")&&snapshot.getList("cells",Tag.TAG_COMPOUND).size()==81;}
    public int projectCount(){return projects().size();}
    public String projectName(){return selectedProject().getString("projectName");}
    public int targetDepth(){return selectedProject().getInt("targetDepth");}
    public void history(boolean value){detail=value?1:0;visible();}
    public void detail(int value){detail=Math.clamp(value,0,4);visible();}
    private CompoundTag selectedCell(){for(var value:snapshot.getList("cells",Tag.TAG_COMPOUND)){var cell=(CompoundTag)value;if(cell.getInt("x")==cellX&&cell.getInt("z")==cellZ)return cell;}return new CompoundTag();}
    public int evidenceCount(){return selectedCell().getList("surveyEvidence",Tag.TAG_COMPOUND).size();}
    public int evidenceMask(){return selectedCell().getInt("evidenceMask");}
    public String projectPhase(){return selectedProject().getCompound("assessment").getString("phase");}
    public int receivedDeepObservations(){return snapshot.getCompound("telemetry").getList("observations",Tag.TAG_COMPOUND).size();}
    public int receivedMissions(){return snapshot.getCompound("telemetry").getList("missions",Tag.TAG_COMPOUND).size();}
    public int receivedHabitats(){return snapshot.getCompound("telemetry").getList("habitats",Tag.TAG_COMPOUND).size();}
    public boolean habitatView(){return habitatView;}
    public boolean magneticView(){return magneticView;}
    private List<CompoundTag> magneticRecords(){var out=new ArrayList<CompoundTag>();for(var value:snapshot.getCompound("telemetry").getList("observations",Tag.TAG_COMPOUND)){var row=(CompoundTag)value;if(com.liulichaoxi.earthscore.telemetry.CoreMagneticField.observation(row).isPresent())out.add(row);}Collections.reverse(out);return out;}
    public int magneticCount(){return magneticRecords().size();}
    public int sectionCount(){return selectedProject().getInt("sectionCount");}
    public int budgetPower(){return selectedProject().getCompound("budget").getInt("powerPerSecond");}
    private void text(GuiGraphics g,String value,int x,int y,int width,int color){g.drawString(font,UiText.ellipsize(font,value,width),left+x,top+y,color,false);if(font.width(value)>width&&renderMouseX>=left+x&&renderMouseX<left+x+width&&renderMouseY>=top+y&&renderMouseY<top+y+10)tooltip=Component.literal(value);}
    private void label(GuiGraphics g,String key,Object value,int x,int y,int width,int color){text(g,Component.translatable("gui.earths_core."+key,value).getString(),x,y,width,color);}
    private static String depth(int metres){return metres<10000?metres+" m":String.format(Locale.ROOT,"%.1f km",metres/1000.0);}
    private Component title(CompoundTag p){return p.getString("projectName").isBlank()?Component.translatable("gui.earths_core.project_default",p.getInt("x"),p.getInt("z")):Component.literal(p.getString("projectName"));}
    public void render(GuiGraphics g,int mx,int my){
        sync();tooltip=null;renderMouseX=mx;renderMouseY=my;UiTheme.panel(g,"archive_panel",left,top,400,254);
        text(g,Component.translatable(tab==7?"drilling.earths_core.title":tab==6?"production.earths_core.title":tab==5?"gui.earths_core.diagnostics_title":"gui.earths_core.atlas_title").getString(),18,9,productionOpen!=null&&tab!=6?256:365,UiTheme.TITLE);
        if(tab<3)text(g,Component.translatable(tab==1?"gui.earths_core.project_count":"gui.earths_core.atlas_scale",projects().size()).getString(),218,50,164,UiTheme.SECONDARY);
        if(tab==0)map(g,mx,my);else if(tab==1)projects(g,mx,my);else if(tab==2)evidence(g,mx,my);else if(tab==4)science(g,mx,my);else if(tab==5)diagnostics(g,mx,my);else if(tab==6)productionPanel.render(g,mx,my);else if(tab==7)drillingPanel.render(g,mx,my);else if(habitatView)habitats(g,mx,my);else telemetry(g,mx,my);
    }
    private void science(GuiGraphics g,int mx,int my){
        text(g,Component.translatable("science.earths_core.type_page",scienceTypePage+1,(com.liulichaoxi.earthscore.research.ScientificProjectType.values().length+5)/6).getString(),44,187,118,UiTheme.DATA);
        var p=scienceProject();text(g,Component.translatable("science.earths_core.action_"+scienceAction()).getString(),18,50,365,UiTheme.AMBER);
        if(p.isEmpty()){UiText.bounded(g,font,Component.translatable("science.earths_core.empty_project"),left+205,top+65,173,133,UiTheme.INK);return;}
        var title=p.getString("name").isBlank()?Component.translatable("science.earths_core.type."+p.getString("type").toLowerCase(Locale.ROOT)):Component.literal(p.getString("name"));text(g,title.getString(),205,63,173,UiTheme.INK);
        text(g,Component.translatable(p.getLong("completed")>0?"science.earths_core.certified":"science.earths_core.collecting",p.getInt("x"),p.getInt("z")).getString(),205,79,173,UiTheme.INK);
        var goals=p.getList("goals",Tag.TAG_COMPOUND);for(int i=0;i<Math.min(8,goals.size());i++){var goal=goals.getCompound(i);int y=96+i*13;boolean done=goal.getInt("value")>=goal.getInt("required");var text=Component.translatable("science.earths_core.goal."+goal.getString("key")).copy().append(" "+goal.getInt("value")+" / "+goal.getInt("required"));text(g,text.getString(),205,y,173,done?0xff2b625f:UiTheme.INK);if(mx>=left+205&&mx<left+378&&my>=top+y&&my<top+y+11){tooltip=text.copy();var refs=goal.getList("sources",Tag.TAG_COMPOUND);for(int j=0;j<Math.min(2,refs.size());j++)tooltip=tooltip.copy().append("\n\n").append(ScientificEvidenceText.describe(refs.getCompound(j)));if(refs.size()>2)tooltip=tooltip.copy().append("\n").append(Component.translatable("science.earths_core.more_sources"));}}
        text(g,Component.translatable("science.earths_core.binding_cost",snapshot.getCompound("science").getInt("createFee"),snapshot.getCompound("science").getInt("bindFee")).getString(),205,207,173,0xff706b53);
    }
    private void map(GuiGraphics g,int mx,int my){
        CompoundTag picked=new CompoundTag();int index=0;
        for(Tag entry:snapshot.getList("cells",Tag.TAG_COMPOUND)){
            var c=(CompoundTag)entry;int x=17+index%9*16,y=61+index/9*16;index++;int conf=c.getInt("confidence");
            int color=conf==0?0xff303c33:conf<60?0xff60795a:conf<93?0xff94a57a:0xffcda35e;
            if(conf==0&&c.getInt("evidenceMask")>0)color=0xff4c8583;
            g.fill(left+x,top+y,left+x+14,top+y+14,color);g.fill(left+x,top+y,left+x+14,top+y+1,0xff454d39);
            if(c.getInt("x")==cellX&&c.getInt("z")==cellZ){picked=c;g.renderOutline(left+x-1,top+y-1,16,16,UiTheme.TITLE);}
            if(mx>=left+x&&mx<left+x+14&&my>=top+y&&my<top+y+14)tooltip=Component.translatable("gui.earths_core.atlas_cell",c.getInt("x")*128,c.getInt("z")*128,conf==0?Component.translatable("gui.earths_core.unknown"):conf+"%");
        }
        for(var p:projects()){int x=Math.floorDiv(p.getInt("x"),128)-cx+4,z=Math.floorDiv(p.getInt("z"),128)-cz+4;if(x>=0&&x<9&&z>=0&&z<9)g.fill(left+22+x*16,top+66+z*16,left+27+x*16,top+71+z*16,0xffe7dfbd);}
        label(g,"atlas_coordinates",cellX*128+" / "+cellZ*128,205,62,174,UiTheme.INK);
        label(g,"confidence",picked.getInt("confidence"),205,77,174,UiTheme.INK);
        if(picked.getInt("confidence")==0)UiText.bounded(g,font,Component.translatable(picked.getInt("evidenceMask")>0?"gui.earths_core.atlas_measured":"gui.earths_core.atlas_unknown"),left+205,top+99,169,94,UiTheme.INK);
        else if(picked.contains("observation")){
            var o=picked.getCompound("observation");
            if(!o.getString("province").isEmpty())label(g,"province",Component.translatable("geology.earths_core.province."+o.getString("province").toLowerCase(Locale.ROOT)),205,91,174,UiTheme.INK);else label(g,"atlas_receivers",o.getInt("receivers"),205,91,174,UiTheme.INK);
            text(g,(o.getInt("high")==0?Component.translatable("gui.earths_core.no_potential"):Component.translatable("gui.earths_core.potential",o.getInt("low"),o.getInt("high"))).getString(),205,105,174,UiTheme.INK);
            if(o.getInt("faultRisk")>0){label(g,"tectonic_risk",Component.translatable("gui.earths_core.risk_"+new String[]{"unknown","low","medium","high"}[o.getInt("faultRisk")]),205,121,174,0xff886b43);UiText.bounded(g,font,Component.translatable("gui.earths_core.evidence"),left+205,top+144,130,40,0xff886b43);}else UiText.bounded(g,font,Component.translatable("gui.earths_core.evidence"),left+205,top+121,125,40,0xff886b43);
            for(Tag value:o.getList("beds",Tag.TAG_COMPOUND)){
                var b=(CompoundTag)value;int y=142+b.getInt("top")*64/5000,end=142+b.getInt("bottom")*64/5000;int color=0xffa49d7a;
                try{color=com.liulichaoxi.earthscore.geology.RockType.valueOf(b.getString("rock")).color();}catch(IllegalArgumentException ignored){}
                g.fill(left+348,top+y,left+372,top+Math.max(y+1,end),color);
                if(mx>=left+348&&mx<left+372&&my>=top+y&&my<top+Math.max(y+1,end))tooltip=Component.translatable("geology.earths_core.rock."+b.getString("rock").toLowerCase(Locale.ROOT)).copy().append(" "+b.getInt("top")+"–"+b.getInt("bottom")+" m");
            }
        }else UiText.bounded(g,font,Component.translatable("gui.earths_core.atlas_no_section"),left+205,top+100,169,90,UiTheme.INK);
        int legendX=17;String[] legends={"unknown","survey","well_data","well"};int[] colors={0xff9d9f87,UiTheme.TEAL,UiTheme.AMBER,UiTheme.TITLE};
        for(int i=0;i<legends.length;i++){String label=Component.translatable("gui.earths_core.legend_"+legends[i]).getString();g.fill(left+legendX,top+208,left+legendX+3,top+213,colors[i]);g.drawString(font,label,left+legendX+5,top+206,colors[i],false);legendX+=font.width(label)+8;}
        if(mx>=left+17&&mx<left+185&&my>=top+205&&my<top+215)tooltip=Component.translatable("gui.earths_core.atlas_legend");
    }
    private void projects(GuiGraphics g,int mx,int my){
        var rows=projects();page=Math.clamp(page,0,Math.max(0,(rows.size()-1)/7));
        for(int i=0;i<7;i++){int index=page*7+i;if(index>=rows.size())break;var p=rows.get(index);int y=62+i*21;boolean active=p.getUUID("uuid").equals(selected);g.fill(left+16,top+y,left+184,top+y+19,active?0xff657454:0xff354136);text(g,title(p).getString(),21,y+2,158,UiTheme.TITLE);text(g,depth((int)p.getDouble("depth"))+"  "+(int)p.getDouble("integrity")+"%",21,y+11,158,UiTheme.SECONDARY);if(mx>=left+16&&mx<left+184&&my>=top+y&&my<top+y+19)tooltip=title(p);}
        var p=selectedProject();if(p.isEmpty()){UiText.bounded(g,font,Component.translatable("gui.earths_core.atlas_no_projects"),left+205,top+65,169,110,UiTheme.INK);return;}
        if(detail==0){
            text(g,Component.translatable("gui.earths_core.project_name").getString(),205,63,170,UiTheme.INK);
            g.fill(left+204,top+76,left+377,top+93,0xffc5bd99);text(g,Component.translatable("gui.earths_core.project_target").getString(),205,96,174,UiTheme.INK);g.fill(left+204,top+108,left+297,top+125,0xffc5bd99);text(g,"m",299,113,22,UiTheme.INK);
            label(g,"depth",depth((int)p.getDouble("depth")),205,135,171,UiTheme.INK);label(g,"integrity",(int)p.getDouble("integrity"),205,149,171,UiTheme.INK);
            label(g,"project_pipes",depth(p.getInt("drillPipeDepth")),205,163,171,UiTheme.INK);
            try{UiText.bounded(g,font,Component.translatable(WellStatus.valueOf(p.getString("status")).key()),left+205,top+179,171,18,0xff886b43);}catch(IllegalArgumentException ignored){}
            text(g,p.getBoolean("sealed")?Component.translatable("gui.earths_core.project_sealed").getString():p.getBoolean("active")?Component.translatable("gui.earths_core.project_active").getString():Component.translatable("gui.earths_core.project_stopped").getString(),205,202,97,UiTheme.INK);
        }else if(detail==1){
            text(g,Component.translatable("gui.earths_core.project_history").getString(),205,63,171,UiTheme.INK);var list=p.getList("history",Tag.TAG_COMPOUND);int count=Math.min(7,list.size());
            for(int i=0;i<count;i++){var e=list.getCompound(list.size()-1-i);int y=80+i*18;try{text(g,Component.translatable(WellStatus.valueOf(e.getString("status")).key()).getString(),205,y,173,UiTheme.INK);}catch(IllegalArgumentException ignored){}text(g,depth(e.getInt("depth"))+"  "+e.getLong("time")/20+" s",205,y+9,173,0xff7a765a);}
            if(list.isEmpty())UiText.bounded(g,font,Component.translatable("gui.earths_core.project_no_history"),left+205,top+84,168,84,UiTheme.INK);
        }else if(detail==2){
            var budget=p.getCompound("budget");text(g,Component.translatable("gui.earths_core.budget_strategy_load",Component.translatable("gui.earths_core."+new String[]{"balanced","careful","fast"}[Math.clamp(budget.getInt("mode"),0,2)]),budget.getInt("tier"),budget.getInt("loadPercent")).getString(),205,63,171,UiTheme.INK);
            for(int i=0;i<budgetModes.size();i++)budgetModes.get(i).active=menu.kind()==com.liulichaoxi.earthscore.machine.MachineKind.WELLHEAD&&!p.getBoolean("active")&&p.getString("mode").equals("DRILL")&&p.getInt("x")==menu.machine.getBlockPos().getX()&&p.getInt("z")==menu.machine.getBlockPos().getZ()&&budget.getInt("mode")!=i;
            label(g,"budget_rig",Component.translatable(p.getString("blueprintName")),205,78,171,UiTheme.INK);
            label(g,"budget_casing",Component.translatable("casing.earths_core."+budget.getString("casingGrade").toLowerCase(Locale.ROOT)),205,92,171,UiTheme.INK);
            text(g,budget.getInt("temperatureRating")+" °C / "+String.format(Locale.ROOT,"%.1f GPa",budget.getInt("pressureRating")/1000.0),205,106,171,0xff886b43);
            text(g,Component.translatable("gui.earths_core.budget_power_range",budget.getInt("minimumPowerPerSecond"),budget.getInt("powerPerSecond")).getString(),205,120,171,UiTheme.INK);text(g,Component.translatable("gui.earths_core.budget_water_range",budget.getInt("minimumWaterPerSecond"),budget.getInt("waterPerSecond")).getString(),205,134,171,UiTheme.INK);
            label(g,"budget_pipes",budget.getInt("pipes"),205,148,171,UiTheme.INK);text(g,Component.translatable("gui.earths_core.budget_support",budget.getInt("casings"),budget.getInt("upgrades")).getString(),205,162,171,UiTheme.INK);
            UiText.bounded(g,font,Component.translatable(budget.getInt("goal")==0?"gui.earths_core.budget_goal_required":"gui.earths_core.budget_live_basis"),left+205,top+179,171,25,0xff7a765a);
        }else if(detail==3){
            text(g,Component.translatable("gui.earths_core.project_view_3").getString(),205,63,171,UiTheme.INK);var list=p.getList("sections",Tag.TAG_COMPOUND);sectionOffset=Math.clamp(sectionOffset,0,Math.max(0,list.size()-6));
            for(int i=0;i<6&&i+sectionOffset<list.size();i++){var section=list.getCompound(i+sectionOffset);int y=82+i*20;text(g,depth((int)section.getDouble("top"))+"–"+depth((int)section.getDouble("bottom")),205,y,171,UiTheme.INK);text(g,Component.translatable("casing.earths_core."+section.getString("grade").toLowerCase(Locale.ROOT)).getString(),205,y+9,171,0xff7a765a);}
            if(!p.getBoolean("sectionDetailsLoaded"))UiText.bounded(g,font,Component.translatable("gui.earths_core.sections_loading"),left+205,top+84,171,80,UiTheme.INK);
            else if(list.isEmpty())UiText.bounded(g,font,Component.translatable("gui.earths_core.sections_empty"),left+205,top+84,171,80,UiTheme.INK);
            else if(list.size()>6)text(g,(sectionOffset+1)+"–"+Math.min(sectionOffset+6,list.size())+" / "+list.size(),205,207,171,UiTheme.INK);
        }else{
            var assessment=p.getCompound("assessment");
            label(g,"project_phase",Component.translatable("project.earths_core.phase."+assessment.getString("phase")),205,63,171,UiTheme.INK);
            label(g,"project_risk",Component.translatable("project.earths_core.risk."+assessment.getString("riskCategory")),205,79,171,assessment.getInt("risk")>1?UiTheme.AMBER:UiTheme.INK);
            label(g,"region_analyses",assessment.getInt("regionAnalyses"),205,95,171,UiTheme.INK);
            label(g,"well_analyses",assessment.getInt("wellAnalyses"),205,109,171,UiTheme.INK);
            methods(g,assessment.getInt("evidenceMask"),205,127,171);
            UiText.bounded(g,font,Component.translatable("gui.earths_core.project_advisory"),left+205,top+187,171,32,0xff706b53);
        }
    }
    private void methods(GuiGraphics g,int mask,int x,int y,int width){
        var methods=com.liulichaoxi.earthscore.survey.SurveyMethod.values();for(int i=0;i<methods.length;i++)text(g,((mask&(1<<i))!=0?"+ ":"- ")+Component.translatable(methods[i].translationKey()).getString(),x,y+i*14,width,(mask&(1<<i))!=0?UiTheme.TEAL:UiTheme.SECONDARY);
    }
    private void evidence(GuiGraphics g,int mx,int my){
        var cell=selectedCell();var records=cell.getList("surveyEvidence",Tag.TAG_COMPOUND);evidenceOffset=Math.clamp(evidenceOffset,0,Math.max(0,records.size()-4));
        label(g,"atlas_coordinates",cellX*128+" / "+cellZ*128,18,64,159,UiTheme.DATA);
        label(g,"survey_record_count",records.size(),18,80,159,UiTheme.DATA);
        methods(g,cell.getInt("evidenceMask"),18,101,159);
        label(g,"region_analyses",cell.getList("analyzedRocks",Tag.TAG_STRING).size(),18,166,159,UiTheme.DATA);
        UiText.bounded(g,font,Component.translatable("gui.earths_core.survey_indirect"),left+18,top+184,163,31,UiTheme.SECONDARY);
        text(g,Component.translatable("gui.earths_core.survey_records").getString(),205,63,173,UiTheme.INK);
        for(int i=0;i<4&&i+evidenceOffset<records.size();i++){
            var record=records.getCompound(i+evidenceOffset);int y=80+i*31;g.fill(left+202,top+y-2,left+381,top+y+29,0xffc4bd98);
            text(g,SurveyText.method(record).getString()+" / "+Component.translatable("gui.earths_core.survey_profile_"+record.getInt("profile")).getString(),205,y,173,UiTheme.INK);
            text(g,SurveyText.value(record).getString(),205,y+11,173,0xff2b625f);
            text(g,"0–"+depth(record.getInt("maxDepth"))+" / "+record.getInt("confidence")+"%",205,y+21,173,0xff706b53);
            if(mx>=left+202&&mx<left+381&&my>=top+y-2&&my<top+y+29)tooltip=SurveyText.metadata(record);
        }
        if(records.isEmpty())UiText.bounded(g,font,Component.translatable("gui.earths_core.survey_no_records"),left+205,top+83,173,115,UiTheme.INK);
        else text(g,Component.translatable("gui.earths_core.survey_scroll",evidenceOffset+1,Math.min(evidenceOffset+4,records.size()),records.size()).getString(),205,207,173,0xff706b53);
    }
    public void renderTooltip(GuiGraphics g,int mx,int my){if(tab==6&&productionPanel!=null)productionPanel.tooltip(g,mx,my);if(tab==7&&drillingPanel!=null)drillingPanel.tooltip(g,mx,my);if(tooltip!=null)g.renderTooltip(font,UiText.lines(font,tooltip.getString(),240),mx,my);}
    private void telemetry(GuiGraphics g,int mx,int my){
        if(magneticView){magnetic(g,mx,my);return;}
        var data=snapshot.getCompound("telemetry");var missions=data.getList("missions",Tag.TAG_COMPOUND);var samples=data.getList("observations",Tag.TAG_COMPOUND);evidenceOffset=Math.clamp(evidenceOffset,0,Math.max(0,samples.size()-5));
        text(g,Component.translatable("gui.earths_core.telemetry_received",data.getString("channel")).getString(),18,63,168,UiTheme.DATA);
        for(int i=0;i<6&&i<missions.size();i++){var m=missions.getCompound(missions.size()-1-i);int y=82+i*20;if(m.isEmpty()){text(g,Component.translatable("gui.earths_core.telemetry_waiting").getString(),18,y,168,UiTheme.SECONDARY);continue;}text(g,depth(m.getInt("depth"))+" / "+depth(m.getInt("target")),18,y,168,UiTheme.DATA);text(g,Component.translatable("gui.earths_core.probe_state_"+(m.getInt("state")+1)).getString()+" · "+m.getInt("integrity")+"%",18,y+10,168,UiTheme.SECONDARY);if(mx>=left+18&&mx<left+186&&my>=top+y&&my<top+y+20)tooltip=Component.translatable("gui.earths_core.telemetry_receipt_time",m.getLong("receivedAt")/20);}
        if(missions.isEmpty())UiText.bounded(g,font,Component.translatable("gui.earths_core.telemetry_no_missions"),left+18,top+86,167,95,UiTheme.SECONDARY);
        text(g,Component.translatable("gui.earths_core.telemetry_data_count",samples.size()).getString(),205,63,173,UiTheme.INK);
        for(int i=0;i<5&&i+evidenceOffset<samples.size();i++){var s=samples.getCompound(samples.size()-1-i-evidenceOffset);int y=80+i*25;text(g,depth(s.getInt("depth"))+" · "+Component.translatable("geology.earths_core.rock."+s.getString("rock").toLowerCase(Locale.ROOT)).getString(),205,y,173,UiTheme.INK);text(g,s.getInt("temperature")+" ± "+s.getInt("temperatureError")+" °C / "+String.format(Locale.ROOT,"%.2f GPa",s.getInt("pressure")/1000.0),205,y+11,173,0xff2b625f);if(mx>=left+202&&mx<left+381&&my>=top+y&&my<top+y+23){var p=net.minecraft.core.BlockPos.of(s.getLong("pos"));tooltip=Component.translatable("gui.earths_core.deep_data_source",Component.translatable("sample.earths_core.source."+s.getString("source")),s.getString("dimension"),p.getX(),p.getZ(),s.getInt("integrity"),s.getLong("time")/20,s.getLong("receivedAt")/20,String.format(Locale.ROOT,"%.2f",s.getInt("pressureError")/1000.0));}}
        if(samples.isEmpty())UiText.bounded(g,font,Component.translatable("gui.earths_core.telemetry_no_data"),left+205,top+84,173,107,UiTheme.INK);
        else text(g,Component.translatable("gui.earths_core.survey_scroll",evidenceOffset+1,Math.min(samples.size(),evidenceOffset+5),samples.size()).getString(),205,207,173,0xff706b53);
    }
    private void magnetic(GuiGraphics g,int mx,int my){
        var rows=magneticRecords();evidenceOffset=Math.clamp(evidenceOffset,0,Math.max(0,rows.size()-1));
        text(g,Component.translatable("magnetic.earths_core.count",rows.size()).getString(),18,63,168,UiTheme.DATA);
        if(rows.isEmpty()){UiText.bounded(g,font,Component.translatable("magnetic.earths_core.no_data"),left+205,top+65,173,135,UiTheme.INK);return;}
        int start=Math.clamp(evidenceOffset-2,0,Math.max(0,rows.size()-6));
        for(int i=0;i<6&&i+start<rows.size();i++){int index=i+start,y=82+i*20;var row=rows.get(index);var r=com.liulichaoxi.earthscore.telemetry.CoreMagneticField.observation(row).orElseThrow();if(index==evidenceOffset)g.fill(left+15,top+y-2,left+187,top+y+19,0xff586b5a);text(g,depth(row.getInt("depth"))+" · "+MagneticFieldText.summary(r).getString(),18,y,168,UiTheme.DATA);text(g,Component.translatable("sample.earths_core.source."+row.getString("source")).getString(),18,y+10,168,UiTheme.SECONDARY);}
        var selected=rows.get(evidenceOffset);var r=com.liulichaoxi.earthscore.telemetry.CoreMagneticField.observation(selected).orElseThrow();var v=r.vector();
        text(g,Component.translatable("magnetic.earths_core.model").getString(),205,63,173,UiTheme.INK);
        text(g,Component.translatable("magnetic.earths_core.x",MagneticFieldText.microTesla(v.xNt())).getString(),205,84,173,UiTheme.INK);
        text(g,Component.translatable("magnetic.earths_core.y",MagneticFieldText.microTesla(v.yNt())).getString(),205,100,173,UiTheme.INK);
        text(g,Component.translatable("magnetic.earths_core.z",MagneticFieldText.microTesla(v.zNt())).getString(),205,116,173,UiTheme.INK);
        text(g,MagneticFieldText.summary(r).getString(),205,135,173,0xff2b625f);
        text(g,Component.translatable("magnetic.earths_core.error",MagneticFieldText.microTesla(r.errorPerAxisNt())).getString(),205,151,173,UiTheme.INK);
        text(g,Component.translatable("magnetic.earths_core.integrity",selected.getInt("integrity")).getString(),205,167,173,UiTheme.INK);
        UiText.bounded(g,font,Component.translatable("magnetic.earths_core.synthetic"),left+205,top+184,173,23,0xff706b53);
        text(g,Component.translatable("gui.earths_core.survey_scroll",evidenceOffset+1,evidenceOffset+1,rows.size()).getString(),205,210,173,0xff706b53);
        if(mx>=left+200&&mx<left+382&&my>=top+61&&my<top+225){var p=net.minecraft.core.BlockPos.of(selected.getLong("pos"));tooltip=MagneticFieldText.describe(selected).copy().append("\n").append(Component.translatable("gui.earths_core.deep_data_source",Component.translatable("sample.earths_core.source."+selected.getString("source")),selected.getString("dimension"),p.getX(),p.getZ(),selected.getInt("integrity"),selected.getLong("time")/20,selected.getLong("receivedAt")/20,String.format(Locale.ROOT,"%.2f",selected.getInt("pressureError")/1000.0)));}
    }
    private void habitats(GuiGraphics g,int mx,int my){
        var records=snapshot.getCompound("telemetry").getList("habitats",Tag.TAG_COMPOUND);
        text(g,Component.translatable("gui.earths_core.habitat_received",records.size()).getString(),18,63,168,UiTheme.DATA);
        if(records.isEmpty()){UiText.bounded(g,font,Component.translatable("gui.earths_core.habitat_none"),left+205,top+76,173,110,UiTheme.INK);return;}
        evidenceOffset=Math.clamp(evidenceOffset,0,records.size()-1);var selected=records.getCompound(records.size()-1-evidenceOffset);
        for(int i=0;i<6&&i<records.size();i++){var r=records.getCompound(records.size()-1-i);int y=82+i*20;var pos=net.minecraft.core.BlockPos.of(r.getLong("pos"));text(g,r.getString("dimension")+" · "+pos.getY(),18,y,168,UiTheme.DATA);text(g,Component.translatable("gui.earths_core.habitat_state_"+Math.clamp(r.getInt("state"),0,12)).getString()+" · "+r.getInt("pressure")+"%",18,y+10,168,UiTheme.SECONDARY);}
        text(g,Component.translatable("gui.earths_core.habitat_state",Component.translatable("gui.earths_core.habitat_state_"+Math.clamp(selected.getInt("state"),0,12))).getString(),205,63,173,UiTheme.INK);
        text(g,Component.translatable("gui.earths_core.habitat_room",selected.getInt("volume"),selected.getInt("boundaries"),selected.getInt("occupants")).getString(),205,82,173,UiTheme.INK);
        text(g,Component.translatable("gui.earths_core.habitat_air",selected.getInt("pressure"),selected.getInt("oxygen")).getString(),205,105,173,0xff2b625f);
        text(g,Component.translatable("gui.earths_core.telemetry_protection",selected.getInt("integrity"),Component.translatable("casing.earths_core."+selected.getString("grade"))).getString(),205,128,173,UiTheme.INK);
        text(g,Component.translatable("gui.earths_core.habitat_record",selected.getInt("stable"),selected.getLong("online"),selected.getLong("residents")).getString(),205,151,173,UiTheme.INK);
        text(g,Component.translatable("gui.earths_core.telemetry_receipt_time",selected.getLong("receivedAt")/20).getString(),205,177,173,0xff706b53);
        var p=net.minecraft.core.BlockPos.of(selected.getLong("pos"));if(mx>=left+202&&mx<left+381&&my>=top+176&&my<top+188)tooltip=Component.translatable("gui.earths_core.habitat_source",selected.getString("dimension"),p.getX(),p.getY(),p.getZ(),selected.getLong("acquiredAt")/20,selected.getLong("receivedAt")/20);
        text(g,Component.translatable("gui.earths_core.survey_scroll",evidenceOffset+1,evidenceOffset+1,records.size()).getString(),205,207,173,0xff706b53);
    }
    public boolean scroll(double mx,double my,double dy){if(tab==3&&magneticView&&mx>=left+15&&mx<left+382&&my>=top+58&&my<top+225){evidenceOffset=Math.clamp(evidenceOffset-(int)Math.signum(dy),0,Math.max(0,magneticCount()-1));return true;}if(tab==5&&mx>=left+15&&mx<left+188&&my>=top+61&&my<top+210){selectDiagnostic(diagnosticIndex-(int)Math.signum(dy));return true;}if(tab==3&&habitatView&&mx>=left+200&&mx<left+382&&my>=top+58&&my<top+225){evidenceOffset=Math.clamp(evidenceOffset-(int)Math.signum(dy),0,Math.max(0,receivedHabitats()-1));return true;}if(tab==3&&!habitatView&&mx>=left+200&&mx<left+382&&my>=top+58&&my<top+225){evidenceOffset=Math.clamp(evidenceOffset-(int)Math.signum(dy),0,Math.max(0,receivedDeepObservations()-5));return true;}if(tab==2&&mx>=left+200&&mx<left+382&&my>=top+58&&my<top+225){evidenceOffset=Math.clamp(evidenceOffset-(int)Math.signum(dy),0,Math.max(0,evidenceCount()-4));return true;}if(tab==1&&detail==3&&mx>=left+200&&mx<left+382&&my>=top+58&&my<top+221){int count=selectedProject().getList("sections",Tag.TAG_COMPOUND).size();sectionOffset=Math.clamp(sectionOffset-(int)Math.signum(dy),0,Math.max(0,count-6));return true;}return false;}
    private CompoundTag diagnosticData(){return snapshot.getCompound("diagnostics");}
    private List<CompoundTag> diagnosticRows(){var rows=new ArrayList<CompoundTag>();for(var row:diagnosticData().getList("checks",Tag.TAG_COMPOUND))rows.add((CompoundTag)row);rows.sort(Comparator.comparingInt((CompoundTag row)->row.getInt("severity")).reversed());return rows;}
    private static String diagnosticId(CompoundTag row){return row.getString("code")+":"+row.getString("item")+":"+(row.contains("pos")?row.getLong("pos"):"");}
    private void selectDiagnostic(int index){var rows=diagnosticRows();diagnosticIndex=Math.clamp(index,0,Math.max(0,rows.size()-1));diagnosticSelection=rows.isEmpty()?"":diagnosticId(rows.get(diagnosticIndex));}
    private CompoundTag selectedDiagnostic(){var rows=diagnosticRows();for(int i=0;i<rows.size();i++)if(diagnosticId(rows.get(i)).equals(diagnosticSelection)){diagnosticIndex=i;diagnosticPage=i/8;return rows.get(i);}selectDiagnostic(0);diagnosticPage=0;return rows.isEmpty()?new CompoundTag():rows.getFirst();}
    private net.minecraft.world.item.Item diagnosticItem(){var id=net.minecraft.resources.ResourceLocation.tryParse(selectedDiagnostic().getString("item"));return id==null?net.minecraft.world.item.Items.AIR:net.minecraft.core.registries.BuiltInRegistries.ITEM.get(id);}
    private void diagnosticRequest(int action){var d=diagnosticData();if(d.hasUUID("well"))PacketDistributor.sendToServer(new ArchiveNetwork.Request(menu.containerId,action,d.getUUID("well"),"",0,cx,cz));}
    private void diagnosticRecipe(){var item=diagnosticItem();if(item==net.minecraft.world.item.Items.AIR)return;var mc=net.minecraft.client.Minecraft.getInstance();var guide=new FieldGuideScreen();guide.setPage(60);mc.player.closeContainer();mc.setScreen(new ProcessingRecipeScreen(guide,item));}
    private Object[] diagnosticArgs(CompoundTag row){var id=net.minecraft.resources.ResourceLocation.tryParse(row.getString("item"));Component item=id==null?Component.empty():new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(id)).getHoverName();Object current=row.getInt("current"),required=row.getInt("required"),limit=row.getInt("limit");if(row.getString("code").equals("mud_window")){current=String.format(Locale.ROOT,"%.2f",row.getInt("current")/1000.0);required=String.format(Locale.ROOT,"%.2f",row.getInt("required")/1000.0);limit=String.format(Locale.ROOT,"%.2f",row.getInt("limit")/1000.0);}return new Object[]{item,current,required,limit};}
    private Component diagnosticText(CompoundTag row,boolean detail){return Component.translatable("diag.earths_core."+(detail?"tip.":"label.")+row.getString("code"),diagnosticArgs(row));}
    public int diagnosticCheckCount(){return diagnosticRows().size();}
    public int diagnosticBlockedCount(){return diagnosticData().getInt("blocked");}
    public String diagnosticCode(){return selectedDiagnostic().getString("code");}
    public int diagnosticAction(){return diagnosticData().getInt("actionResult");}
    private void diagnostics(GuiGraphics g,int mx,int my){
        var d=diagnosticData();diagnosticStart.active=diagnosticPause.active=diagnosticRepair.active=diagnosticRecipe.active=false;if(!d.hasUUID("well")){UiText.bounded(g,font,Component.translatable("gui.earths_core.diagnostics_wait"),left+18,top+67,355,100,UiTheme.DATA);return;}
        var rows=diagnosticRows();var selected=selectedDiagnostic();diagnosticPage=Math.clamp(diagnosticPage,0,Math.max(0,(rows.size()-1)/8));
        Component status=Component.translatable("well.earths_core.status."+d.getString("status").toLowerCase(Locale.ROOT));text(g,Component.translatable("gui.earths_core.diagnostics_state",depth(d.getInt("depth")),status,d.getInt("blocked"),d.getInt("warnings")).getString(),18,50,364,UiTheme.SECONDARY);
        for(int i=0;i<8;i++){int index=diagnosticPage*8+i;if(index>=rows.size())break;var row=rows.get(index);int y=64+i*18,color=row.getInt("severity")==2?0xff93604c:row.getInt("severity")==1?0xff8b7545:0xff536c5e;if(diagnosticId(row).equals(diagnosticSelection))g.fill(left+15,top+y-1,left+187,top+y+16,0xffc9c4a0);g.fill(left+18,top+y+2,left+21,top+y+12,color);text(g,diagnosticText(row,false).getString(),26,y+3,157,diagnosticId(row).equals(diagnosticSelection)?UiTheme.INK:UiTheme.DATA);}
        if(!selected.isEmpty()){
            text(g,diagnosticText(selected,false).getString(),205,64,139,UiTheme.INK);var item=diagnosticItem();if(item!=net.minecraft.world.item.Items.AIR){var stack=new net.minecraft.world.item.ItemStack(item);g.renderItem(stack,left+359,top+63);if(mx>=left+359&&mx<left+375&&my>=top+63&&my<top+79)tooltip=stack.getHoverName();}
            var detail=diagnosticText(selected,true);UiText.bounded(g,font,detail,left+205,top+87,173,111,UiTheme.INK);if(mx>=left+205&&mx<left+378&&my>=top+86&&my<top+200)tooltip=detail;
            if(selected.contains("pos")&&mx>=left+205&&mx<left+378&&my>=top+86&&my<top+200){var p=net.minecraft.core.BlockPos.of(selected.getLong("pos"));tooltip=detail.copy().append("\n").append(Component.translatable("gui.earths_core.diagnostics_pos",p.getX(),p.getY(),p.getZ()));}
        }
        text(g,Component.translatable("gui.earths_core.diagnostics_action_"+Math.clamp(d.getInt("actionResult"),0,2)).getString(),18,213,170,UiTheme.DATA);
        diagnosticStart.active=d.getBoolean("canStart");diagnosticPause.active=d.getBoolean("active");diagnosticRepair.active=d.getBoolean("canRepair");diagnosticRecipe.active=diagnosticItem()!=net.minecraft.world.item.Items.AIR;
    }
    public boolean click(double mx,double my,int button){
        if(button!=0)return true;
        if(tab==3&&magneticView&&magneticCount()>0&&mx>=left+15&&mx<left+188&&my>=top+80&&my<top+202){int start=Math.clamp(evidenceOffset-2,0,Math.max(0,magneticCount()-6));evidenceOffset=Math.min(magneticCount()-1,start+(int)(my-top-80)/20);return true;}
        if(tab==0&&mx>=left+17&&mx<left+161&&my>=top+61&&my<top+205){cellX=cx-4+(int)(mx-left-17)/16;cellZ=cz-4+(int)(my-top-61)/16;return true;}
        if(tab==5&&mx>=left+15&&mx<left+188&&my>=top+63&&my<top+208){selectDiagnostic(diagnosticPage*8+(int)(my-top-63)/18);return true;}
        if(tab==1&&mx>=left+16&&mx<left+184&&my>=top+62&&my<top+209){int index=page*7+(int)(my-top-62)/21;var rows=projects();if(index<rows.size())select(rows.get(index));return true;}return false;
    }
}
