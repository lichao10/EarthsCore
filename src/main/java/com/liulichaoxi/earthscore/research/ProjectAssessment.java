package com.liulichaoxi.earthscore.research;

import com.liulichaoxi.earthscore.drilling.*;
import com.liulichaoxi.earthscore.geology.GeologySavedData;
import net.minecraft.nbt.CompoundTag;

/** Advisory stages derived from completed observations and the actual well, without research points. */
public final class ProjectAssessment {
    public static CompoundTag assess(GeologySavedData data,int x,int z,Borehole well){
        String phase=well.status.failed()?"recovery":well.sealed?"secured":well.targetDepth>0&&well.depth>=well.targetDepth?"target_met":well.active&&well.mode!=WellMode.DRILL?"production":well.status==WellStatus.RESERVOIR_FOUND&&!well.logged?"logging":well.depth>0?"drilling":data.evidenceMask(x,z)==15&&!data.analyzedCell(x,z).isEmpty()?"validated":"survey";
        String riskCategory=switch(well.status){
            case PRESSURE_WARNING,SHUT_IN,BLOWOUT->"well_control";
            case HEAT_WARNING,OVERHEATED,CASING_HEAT_WARNING,ACTIVE_COOLING_REQUIRED->"thermal";
            case CASING_WARNING,COLLAPSE,CREEP_WARNING,CREEP_COLLAPSE,CASING_PRESSURE_WARNING,CASING_FAILURE,STABILIZER_REQUIRED->"structural";
            case INJECTION_WARNING,INDUCED_SEISMICITY,LOSS_WARNING,LOST_CIRCULATION,THERMAL_CIRCULATION_REQUIRED->"hydraulic";
            case BIT_WORN->"mechanical";default->well.bitWear>=85||well.integrity<65?"mechanical":"none";
        };
        int risk=well.status.failed()?3:!riskCategory.equals("none")?2:well.bitWear>=65||well.integrity<85?1:0;
        var t=new CompoundTag();t.putString("phase",phase);t.putString("riskCategory",riskCategory);t.putInt("risk",risk);t.putInt("evidenceMask",data.evidenceMask(x,z));t.putInt("regionAnalyses",data.analyzedCell(x,z).size());t.putInt("wellAnalyses",data.analyzedWell(well.id).size());return t;
    }
    private ProjectAssessment(){}
}
