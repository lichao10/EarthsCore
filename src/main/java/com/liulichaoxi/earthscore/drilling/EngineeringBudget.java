package com.liulichaoxi.earthscore.drilling;

import com.liulichaoxi.earthscore.geology.*;
import com.liulichaoxi.earthscore.Config;
import com.liulichaoxi.earthscore.machine.MachineBlockEntity;
import net.minecraft.nbt.CompoundTag;

/** A supply estimate from a chosen goal, not a promise that unobserved geology will be safe. */
public final class EngineeringBudget {
    public static CompoundTag estimate(Borehole well,GeologicalColumn column){
        int goal=well.targetDepth,tier=Math.clamp(well.lastTechnologyTier,0,4);
        double extent=Math.max(goal,well.depth);if(extent>0)tier=extent<=Config.MAX_DEPTH.get()?0:extent<=column.province().mohoDepthMetres()+2000?1:extent<=1000000?2:extent<=EarthProfile.OUTER_CORE_TOP+2000?3:4;
        int pipeLength=tier==0?500:tier==1?5000:tier==2?50000:250000;
        CasingGrade grade=CasingGrade.CORE;for(var candidate:CasingGrade.values())if(candidate!=CasingGrade.LEGACY&&candidate.temperature()>=column.temperatureAt(extent)&&candidate.pressure()>=column.pressureAt(extent)){grade=candidate;break;}int basePower=new int[]{400,1600,3200,6000,10000}[tier];
        var profile=DrillingProfile.of(well);
        int head=MachineBlockEntity.powerCost(profile.basePower(basePower)),pump=MachineBlockEntity.powerCost(80);
        int active=tier>0?MachineBlockEntity.powerCost(1000):0,drive=tier>=3?MachineBlockEntity.powerCost(1500):0;
        // Reserve the surface pump's full input, even though its actual duty cycle depends on buffers.
        // Basic cooling may remain installed after an upgrade; advanced support is optional but budgeted.
        int minimum=head+pump+active+drive,optional=MachineBlockEntity.powerCost(80)+(tier>0?MachineBlockEntity.powerCost(1500):0);
        var tag=new CompoundTag();tag.putInt("goal",goal);tag.putInt("tier",tier);tag.putInt("mode",profile.mode());tag.putInt("loadPercent",well.drillLoad);tag.putString("casingGrade",grade.name());tag.putInt("temperatureRating",grade.temperature());tag.putInt("pressureRating",grade.pressure());tag.putInt("powerPerSecond",minimum+optional);tag.putInt("minimumPowerPerSecond",minimum);
        tag.putInt("headFE",head);tag.putInt("pumpFE",pump);tag.putInt("activeCoolingFE",active);tag.putInt("driveFE",drive);tag.putInt("optionalFE",optional);tag.putBoolean("pipeRequired",Config.DRILL_PIPE_REQUIRED.get());
        tag.putInt("pipes",goal<=0||!Config.DRILL_PIPE_REQUIRED.get()?0:(int)Math.ceil(Math.max(0,goal-well.drillPipeDepth)/(double)pipeLength));tag.putInt("casings",goal<=0?0:(int)Math.ceil(Math.max(0,goal-well.casingDepth)/grade.coverage()));
        int upgrades=0;for(var section:well.sections){if(column.temperatureAt(section.bottom())<=section.grade().temperature()&&column.pressureAt(section.bottom())<=section.grade().pressure())continue;double low=section.top(),high=section.bottom();for(int i=0;i<30;i++){double mid=(low+high)/2;if(column.temperatureAt(mid)<=section.grade().temperature()&&column.pressureAt(mid)<=section.grade().pressure())low=mid;else high=mid;}upgrades+=(int)Math.ceil((section.bottom()-low)/grade.coverage());}tag.putInt("upgrades",upgrades);
        int water=profile.mudMb()+(tier>0?150:0);tag.putInt("minimumWaterPerSecond",water);tag.putInt("waterPerSecond",water+50);tag.putInt("mudMb",profile.mudMb());tag.putDouble("remainingMetres",goal<=0?0:Math.max(0,goal-well.depth));return tag;
    }
    private EngineeringBudget(){}
}
