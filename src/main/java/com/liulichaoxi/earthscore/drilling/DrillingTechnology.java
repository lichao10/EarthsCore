package com.liulichaoxi.earthscore.drilling;

import com.liulichaoxi.earthscore.Config;
import com.liulichaoxi.earthscore.geology.*;
import com.liulichaoxi.earthscore.registry.ModContent;
import com.liulichaoxi.earthscore.research.*;
import net.minecraft.world.item.ItemStack;

public record DrillingTechnology(int tier,double speedFactor,int power,double metresPerDamage,double bitTemperatureLimit,Discovery prerequisite) {
    public static DrillingTechnology of(ItemStack stack){
        if(stack.is(ModContent.ELECTROMAGNETIC_PROBE))return new DrillingTechnology(4,15000,10000,100000,800,Discovery.OUTER_CORE);
        if(stack.is(ModContent.PLASMA_BIT))return new DrillingTechnology(3,3600,6000,50000,650,Discovery.LOWER_MANTLE);
        if(stack.is(ModContent.THERMAL_BIT))return new DrillingTechnology(2,450,3200,6000,500,Discovery.MANTLE);
        if(stack.is(ModContent.REINFORCED_BIT))return new DrillingTechnology(1,20,1600,300,300,Discovery.DEEP_CRUST);
        return new DrillingTechnology(0,1,400,5,180,null);
    }
    public int depthLimit(GeologicalColumn column){return switch(tier){
        case 0->Config.MAX_DEPTH.get();case 1->(int)column.province().mohoDepthMetres()+2000;
        case 2->1_000_000;case 3->EarthProfile.OUTER_CORE_TOP+2000;default->Config.EXPLORATION_LIMIT.get();
    };}
    public int unsupportedLimit(){return switch(tier){case 0->800;case 1->10000;case 2->200000;default->600000;};}
    public int sampleInterval(){return switch(tier){case 0->250;case 1->2500;case 2->25000;case 3->100000;default->250000;};}
    public boolean permitted(DeepProgressData progress){return tier==0||Config.DEEP_EXPLORATION.get()&&(!Config.RESEARCH_REQUIRED.get()||progress.unlocked(prerequisite));}
}
