package com.liulichaoxi.earthscore.survey;

import com.liulichaoxi.earthscore.geology.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import java.util.*;

/** Sparse player measurements with source, footprint and uncertainty. No generated geology payload. */
public record SurveyEvidence(UUID id,SurveyMethod method,String source,int profile,int cellX,int cellZ,BlockPos instrument,
    int minX,int maxX,int minZ,int maxZ,int minDepth,int maxDepth,int estimate,int uncertainty,int confidence,int interference,long time,int generationVersion,int deepCrustVersion){
    public SurveyEvidence(UUID id,SurveyMethod method,String source,int profile,int cellX,int cellZ,BlockPos instrument,
        int minX,int maxX,int minZ,int maxZ,int minDepth,int maxDepth,int estimate,int uncertainty,int confidence,int interference,long time,int generationVersion){
        this(id,method,source,profile,cellX,cellZ,instrument,minX,maxX,minZ,maxZ,minDepth,maxDepth,estimate,uncertainty,confidence,interference,time,generationVersion,1);
    }
    // Future provenance remains opaque; this record does not regenerate or reinterpret its measured values.
    public SurveyEvidence{instrument=instrument.immutable();if(deepCrustVersion<1)throw new IllegalArgumentException("Invalid deep-crust provenance version");}
    public int slot(){return method.ordinal()*2+profile;}
    public CompoundTag save(){
        var t=new CompoundTag();t.putUUID("id",id);t.putString("method",method.name());t.putString("source",source);t.putInt("profile",profile);t.putInt("cellX",cellX);t.putInt("cellZ",cellZ);t.putLong("instrument",instrument.asLong());
        t.putInt("minX",minX);t.putInt("maxX",maxX);t.putInt("minZ",minZ);t.putInt("maxZ",maxZ);t.putInt("minDepth",minDepth);t.putInt("maxDepth",maxDepth);t.putInt("estimate",estimate);t.putInt("uncertainty",uncertainty);t.putInt("confidence",confidence);t.putInt("interference",interference);t.putLong("time",time);t.putInt("generationVersion",generationVersion);t.putInt("deepCrustVersion",deepCrustVersion);return t;
    }
    public static Optional<SurveyEvidence> load(CompoundTag t){
        try{
            if(!t.hasUUID("id"))return Optional.empty();var method=SurveyMethod.valueOf(t.getString("method"));int minX=t.getInt("minX"),maxX=t.getInt("maxX"),minZ=t.getInt("minZ"),maxZ=t.getInt("maxZ"),minDepth=t.getInt("minDepth"),maxDepth=t.getInt("maxDepth"),cx=t.getInt("cellX"),cz=t.getInt("cellZ");
            if(minX>maxX||minZ>maxZ||maxX-minX>1024||maxZ-minZ>1024||minDepth<0||maxDepth<minDepth||maxDepth>50000||cx*128L+64<minX||cx*128L+64>maxX||cz*128L+64<minZ||cz*128L+64>maxZ||t.getString("source").length()>64)return Optional.empty();
            return Optional.of(new SurveyEvidence(t.getUUID("id"),method,t.getString("source"),Math.clamp(t.getInt("profile"),0,1),cx,cz,BlockPos.of(t.getLong("instrument")),minX,maxX,minZ,maxZ,minDepth,maxDepth,Math.clamp(t.getInt("estimate"),-30000,30000),Math.clamp(t.getInt("uncertainty"),1,30000),Math.clamp(t.getInt("confidence"),0,100),Math.clamp(t.getInt("interference"),0,30),t.getLong("time"),Math.clamp(t.getInt("generationVersion"),1,2),t.contains("deepCrustVersion")?t.getInt("deepCrustVersion"):1));
        }catch(IllegalArgumentException ignored){return Optional.empty();}
    }
    public static SurveyEvidence seismic(GeologicalColumn column,String source,BlockPos instrument,int confidence,long time){
        int cx=Math.floorDiv(instrument.getX(),128),cz=Math.floorDiv(instrument.getZ(),128),uncertainty=Math.max(60,(100-confidence)*16);
        int boundary=(int)column.strata().getFirst().bottomMetres();int error=(int)((GeologyGenerator.noise(0x17A55A,instrument.getX(),instrument.getZ(),128)-.5)*uncertainty);
        return new SurveyEvidence(UUID.randomUUID(),SurveyMethod.SEISMIC,source,0,cx,cz,instrument,cx*128,cx*128+127,cz*128,cz*128+127,0,5000,Math.max(0,boundary+error),uncertainty,confidence,0,time,column.generationVersion(),column.deepCrustVersion());
    }
}
