package com.liulichaoxi.earthscore.geology;

/** Representative reference-Earth interfaces, with local Moho and smooth temperature/stress profiles. */
public final class EarthProfile {
    public static final int TRANSITION_TOP=410_000,LOWER_MANTLE_TOP=660_000,OUTER_CORE_TOP=2_890_000,INNER_CORE_TOP=5_150_000,RADIUS=6_371_000;
    private EarthProfile(){}
    public static void checkDepth(double d){if(!Double.isFinite(d)||d<0||d>RADIUS)throw new IllegalArgumentException("Depth outside Earth");}
    public static EarthLayer layer(GeologicalColumn c,double d){
        checkDepth(d);
        if(d<c.province().mohoDepthMetres())return EarthLayer.CRUST;
        if(d<TRANSITION_TOP)return EarthLayer.UPPER_MANTLE;
        if(d<LOWER_MANTLE_TOP)return EarthLayer.TRANSITION_ZONE;
        if(d<OUTER_CORE_TOP)return EarthLayer.LOWER_MANTLE;
        if(d<INNER_CORE_TOP)return EarthLayer.OUTER_CORE;
        return EarthLayer.INNER_CORE;
    }
    public static RockType rock(GeologicalColumn c,double d){
        return switch(layer(c,d)){
            case CRUST->d>GeologyGenerator.MVP_DEPTH&&c.deepCrustVersion()==DeepCrustProfile.REGIONAL_VERSION?c.deepCrust().rockAt(d):RockType.GRANITE;case UPPER_MANTLE->RockType.PERIDOTITE;case TRANSITION_ZONE->RockType.RINGWOODITE;
            case LOWER_MANTLE->RockType.BRIDGMANITE;case OUTER_CORE->RockType.LIQUID_IRON_NICKEL;case INNER_CORE->RockType.IRON_NICKEL;
        };
    }
    public static double temperature(GeologicalColumn c,double d){
        checkDepth(d);double t5=15+5000*c.cell().geothermalGradient()/1000,moho=c.province().mohoDepthMetres();
        if(d<=5000)return 15+d*c.cell().geothermalGradient()/1000;
        return interpolate(d,new double[]{5000,moho,TRANSITION_TOP,LOWER_MANTLE_TOP,OUTER_CORE_TOP,INNER_CORE_TOP,RADIUS},
                new double[]{t5,820+Math.min(180,c.province().surfaceHeatFlow()),1450,1750,3800,5400,6000});
    }
    public static double pressure(GeologicalColumn c,double d){
        checkDepth(d);
        if(d<=5000)return d*.00981*c.cell().pressureFactor();
        return interpolate(d,new double[]{5000,c.province().mohoDepthMetres(),TRANSITION_TOP,LOWER_MANTLE_TOP,OUTER_CORE_TOP,INNER_CORE_TOP,RADIUS},
                new double[]{5000*.00981*c.cell().pressureFactor(),1000,14000,24000,135000,330000,360000});
    }
    private static double interpolate(double d,double[] x,double[] y){
        for(int i=1;i<x.length;i++)if(d<=x[i])return y[i-1]+(y[i]-y[i-1])*(d-x[i-1])/(x[i]-x[i-1]);
        return y[y.length-1];
    }
}
