package com.liulichaoxi.earthscore.drilling;
import java.util.UUID;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
public final class Borehole {
    public UUID id = UUID.randomUUID();
    public double depth, temperature = 15, pressure, bitWear, casingDepth, integrity = 100, mudWeight = 1.3;
    public double bitTemperature = 15;
    public double diameter = 0.25;
    public int unsafePressureCycles, unsupportedCycles, hotCycles;
    public int creepCycles,realmTarget;
    public int targetDepth,drillPipeDepth,projectMode,injectionIntensity=1,injectionCycles;
    public boolean sealed;
    public int drillLoad=100;
    public String projectName="";
    public String blueprint="earths_core:standard";
    public int casingRatingCycles,lastTechnologyTier;
    public final List<WellSection> sections=new ArrayList<>();
    public boolean installCasing(CasingGrade grade){
        if(grade==null||casingDepth>=depth)return false;
        if(sections.size()>=512&&sections.getLast().grade()!=grade)return false;
        if(sections.isEmpty()&&casingDepth>0)sections.add(new WellSection(0,casingDepth,CasingGrade.LEGACY));
        double bottom=Math.min(depth,casingDepth+grade.coverage());appendSection(new WellSection(casingDepth,bottom,grade));casingDepth=bottom;return true;
    }
    private void appendSection(WellSection section){
        if(!sections.isEmpty()&&sections.getLast().grade()==section.grade()&&Math.abs(sections.getLast().bottom()-section.top())<.00001){var previous=sections.removeLast();section=new WellSection(previous.top(),section.bottom(),section.grade());}
        sections.add(section);
    }
    public boolean upgradeCasing(CasingGrade grade){return upgradeCasing(grade,null);}
    public boolean upgradeCasing(CasingGrade grade,com.liulichaoxi.earthscore.geology.GeologicalColumn column){
        if(grade==null||sections.isEmpty()||active)return false;int index=-1;
        if(column!=null)for(int i=sections.size()-1;i>=0;i--){var section=sections.get(i);if((grade.temperature()>section.grade().temperature()||grade.pressure()>section.grade().pressure())&&(column.temperatureAt(section.bottom())>section.grade().temperature()||column.pressureAt(section.bottom())>section.grade().pressure())){index=i;break;}}
        if(index<0)for(int i=sections.size()-1;i>=0;i--){var existing=sections.get(i).grade();if(grade.temperature()>existing.temperature()||grade.pressure()>existing.pressure()){index=i;break;}}
        if(index<0)return false;var previous=sections.get(index);double from=Math.max(previous.top(),previous.bottom()-grade.coverage());
        List<WellSection> replacement=new ArrayList<>(sections.subList(0,index));if(from>previous.top())replacement.add(new WellSection(previous.top(),from,previous.grade()));replacement.add(new WellSection(from,previous.bottom(),grade));replacement.addAll(sections.subList(index+1,sections.size()));
        List<WellSection> prior=new ArrayList<>(sections);sections.clear();for(var section:replacement)appendSection(section);if(sections.size()>512){sections.clear();sections.addAll(prior);return false;}return true;
    }
    public final List<History> history=new ArrayList<>();
    public record History(long time,WellStatus status,int depth){}
    public void recordStatus(long time){
        if(!history.isEmpty()&&history.getLast().status()==status)return;
        history.add(new History(time,status,(int)depth));while(history.size()>16)history.removeFirst();
    }
    public void name(String name){projectName=name.codePoints().filter(c->!Character.isISOControl(c)&&c!='§').limit(48).collect(StringBuilder::new,StringBuilder::appendCodePoint,StringBuilder::append).toString().strip();}
    public boolean active, logged;
    public WellMode mode = WellMode.DRILL;
    public WellStatus status = WellStatus.IDLE;
    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putUUID("uuid", id); t.putDouble("depth", depth); t.putDouble("temperature", temperature);
        t.putDouble("pressure", pressure); t.putDouble("bitWear", bitWear); t.putDouble("casingDepth", casingDepth);
        t.putDouble("bitTemperature", bitTemperature);
        if(drillLoad!=100)t.putInt("drillLoad",drillLoad);
        t.putDouble("integrity", integrity); t.putDouble("mudWeight", mudWeight); t.putDouble("diameter", diameter);
        t.putInt("pressureCycles", unsafePressureCycles); t.putInt("unsupportedCycles", unsupportedCycles); t.putInt("hotCycles", hotCycles);
        t.putInt("creepCycles",creepCycles);t.putInt("realmTarget",realmTarget);
        t.putInt("targetDepth",targetDepth);t.putInt("drillPipeDepth",drillPipeDepth);t.putInt("projectMode",projectMode);t.putInt("injectionIntensity",injectionIntensity);t.putInt("injectionCycles",injectionCycles);t.putBoolean("sealed",sealed);
        t.putBoolean("active", active); t.putBoolean("logged", logged); t.putString("mode", mode.name()); t.putString("status", status.name());
        t.putString("projectName",projectName);ListTag events=new ListTag();for(var event:history){var v=new CompoundTag();v.putLong("time",event.time());v.putString("status",event.status().name());v.putInt("depth",event.depth());events.add(v);}t.put("history",events);
        t.putString("blueprint",blueprint);t.putInt("casingRatingCycles",casingRatingCycles);t.putInt("lastTechnologyTier",lastTechnologyTier);ListTag supports=new ListTag();for(var section:sections)supports.add(section.save());t.put("sections",supports);
        return t;
    }
    public static Borehole load(CompoundTag t) {
        Borehole w = new Borehole();
        if (t.hasUUID("uuid")) w.id = t.getUUID("uuid");
        w.depth = finite(t.getDouble("depth"), 0, 6371000); w.temperature = finite(t.getDouble("temperature"), 0, 7000);
        w.bitTemperature = finite(t.getDouble("bitTemperature"), 0, 7000);
        w.drillLoad=t.getInt("drillLoad")==75?75:t.getInt("drillLoad")==125?125:100;
        w.pressure = finite(t.getDouble("pressure"), 0, 400000); w.bitWear = finite(t.getDouble("bitWear"), 0, 100);
        w.casingDepth = finite(t.getDouble("casingDepth"), 0, w.depth); w.integrity = t.contains("integrity") ? finite(t.getDouble("integrity"), 0, 100) : 100;
        w.mudWeight = t.contains("mudWeight") ? finite(t.getDouble("mudWeight"), .8, 2.2) : 1.3;
        double savedDiameter=t.contains("diameter")?t.getDouble("diameter"):.25;
        w.diameter=Double.isFinite(savedDiameter)&&savedDiameter>0?savedDiameter:.25;
        w.active = t.getBoolean("active"); w.logged = t.getBoolean("logged");
        w.unsafePressureCycles = t.getInt("pressureCycles"); w.unsupportedCycles = t.getInt("unsupportedCycles"); w.hotCycles = t.getInt("hotCycles");
        w.creepCycles=t.getInt("creepCycles");w.realmTarget=Math.clamp(t.getInt("realmTarget"),0,3);
        w.targetDepth=Math.clamp(t.getInt("targetDepth"),0,6371000);w.drillPipeDepth=t.contains("drillPipeDepth")?Math.clamp(t.getInt("drillPipeDepth"),0,6371000):(int)Math.ceil(w.depth);w.projectMode=Math.clamp(t.getInt("projectMode"),0,2);w.injectionIntensity=t.contains("injectionIntensity")?Math.clamp(t.getInt("injectionIntensity"),1,3):1;w.injectionCycles=Math.max(0,t.getInt("injectionCycles"));w.sealed=t.getBoolean("sealed");
        try { w.mode = WellMode.valueOf(t.getString("mode")); } catch (IllegalArgumentException ignored) {}
        try { w.status = WellStatus.valueOf(t.getString("status")); } catch (IllegalArgumentException ignored) {}
        w.name(t.getString("projectName"));for(Tag v:t.getList("history",Tag.TAG_COMPOUND)){var e=(CompoundTag)v;try{w.history.add(new History(Math.max(0,e.getLong("time")),WellStatus.valueOf(e.getString("status")),Math.clamp(e.getInt("depth"),0,6371000)));}catch(IllegalArgumentException ignored){}}while(w.history.size()>16)w.history.removeFirst();
        if(t.contains("blueprint")&&!t.getString("blueprint").isBlank())w.blueprint=t.getString("blueprint");w.casingRatingCycles=Math.max(0,t.getInt("casingRatingCycles"));w.lastTechnologyTier=Math.clamp(t.getInt("lastTechnologyTier"),0,4);
        if(!t.contains("sections")&&w.casingDepth>0)w.sections.add(new WellSection(0,w.casingDepth,CasingGrade.LEGACY));
        else for(Tag value:t.getList("sections",Tag.TAG_COMPOUND)){try{var s=WellSection.load((CompoundTag)value);if(s.top()>=0&&s.bottom()<=w.casingDepth&&w.sections.size()<512)w.sections.add(s);}catch(IllegalArgumentException ignored){}}
        return w;
    }
    private static double finite(double v, double lo, double hi) { return Double.isFinite(v) ? Math.clamp(v, lo, hi) : lo; }
}
