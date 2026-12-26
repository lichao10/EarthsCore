package com.liulichaoxi.earthscore.survey;
import com.liulichaoxi.earthscore.geology.*;
import net.minecraft.nbt.*;
import java.util.*;
/** Observed estimates only; never encodes fluid identity before logging. */
public record SurveyObservation(int confidence,int receiverCount,int low,int high,long time,List<Bed> beds,int generationVersion,String province,int faultRisk){
    public record Bed(int top,int bottom,RockType rock){}
    public SurveyObservation{beds=List.copyOf(beds);}
    public SurveyObservation(int confidence,int receivers,int low,int high,long time,List<Bed> beds){this(confidence,receivers,low,high,time,beds,1,"",0);}
    public static SurveyObservation measure(GeologicalColumn column,int receivers,int confidence,long time){
        int uncertainty=Math.max(60,(100-confidence)*16);var potential=column.reservoir();
        int low=potential.map(r->Math.max(0,r.topMetres()-uncertainty)).orElse(0),high=potential.map(r->Math.min(5000,r.bottomMetres()+uncertainty)).orElse(0);
        List<Bed> beds=new ArrayList<>();int previous=0;
        for(var s:column.strata()){
            if(beds.size()>=8)break;
            double noise=GeologyGenerator.noise(0xA55A+column.x(),s.bottomMetres(),column.z(),512)-.5;
            int end=Math.clamp((int)(s.bottomMetres()+noise*uncertainty),previous+1,5000);
            beds.add(new Bed(previous,end,s.rock()));previous=end;if(end>=5000)break;
        }
        return new SurveyObservation(confidence,receivers,low,high,time,beds,column.generationVersion(),column.province().type().name(),column.generationVersion()==2?column.fault().risk():0);
    }
    public CompoundTag save(){CompoundTag t=new CompoundTag();t.putInt("confidence",confidence);t.putInt("receivers",receiverCount);t.putInt("low",low);t.putInt("high",high);t.putLong("time",time);t.putInt("generationVersion",generationVersion);t.putString("province",province);t.putInt("faultRisk",faultRisk);ListTag list=new ListTag();for(var bed:beds){var b=new CompoundTag();b.putInt("top",bed.top);b.putInt("bottom",bed.bottom);b.putString("rock",bed.rock.name());list.add(b);}t.put("beds",list);return t;}
    public static SurveyObservation load(CompoundTag t){List<Bed>beds=new ArrayList<>();for(Tag value:t.getList("beds",Tag.TAG_COMPOUND)){var b=(CompoundTag)value;try{beds.add(new Bed(b.getInt("top"),b.getInt("bottom"),RockType.valueOf(b.getString("rock"))));}catch(IllegalArgumentException ignored){}}String province=t.getString("province");try{GeoProvinceType.valueOf(province);}catch(IllegalArgumentException ignored){province="";}return new SurveyObservation(Math.clamp(t.getInt("confidence"),0,100),Math.clamp(t.getInt("receivers"),0,8),Math.clamp(t.getInt("low"),0,5000),Math.clamp(t.getInt("high"),0,5000),t.getLong("time"),beds,t.contains("generationVersion")?Math.clamp(t.getInt("generationVersion"),1,2):1,province,Math.clamp(t.getInt("faultRisk"),0,3));}
}
