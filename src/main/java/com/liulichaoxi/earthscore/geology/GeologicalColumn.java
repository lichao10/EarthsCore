package com.liulichaoxi.earthscore.geology;
import java.util.List;
import java.util.Optional;
public record GeologicalColumn(int x, int z, GeoProvince province, GeoCell cell,
                               List<Stratum> strata, Optional<Reservoir> reservoir,FaultZone fault,int generationVersion,
                               int deepCrustVersion,DeepCrustProfile deepCrust) {
    public GeologicalColumn {
        strata = List.copyOf(strata);
        DeepCrustProfile.requireVersion(deepCrustVersion);
        if(deepCrust==null||deepCrust.version()!=deepCrustVersion||deepCrust.mohoDepthMetres()!=province.mohoDepthMetres()
            ||generationVersion!=2&&deepCrustVersion!=DeepCrustProfile.LEGACY_VERSION)
            throw new IllegalArgumentException("Incompatible deep-crust profile");
    }
    public GeologicalColumn(int x,int z,GeoProvince province,GeoCell cell,List<Stratum> strata,Optional<Reservoir> reservoir,FaultZone fault,int generationVersion){this(x,z,province,cell,strata,reservoir,fault,generationVersion,DeepCrustProfile.LEGACY_VERSION,DeepCrustProfile.legacy(province.mohoDepthMetres()));}
    public GeologicalColumn(int x,int z,GeoProvince province,GeoCell cell,List<Stratum> strata,Optional<Reservoir> reservoir){this(x,z,province,cell,strata,reservoir,FaultZone.NONE,1);}
    public RockType rockAt(double depth) {
        EarthProfile.checkDepth(depth);
        if(depth>GeologyGenerator.MVP_DEPTH)return EarthProfile.rock(this,depth);
        return strata.stream().filter(layer -> layer.contains(depth)).findFirst().orElse(strata.getLast()).rock();
    }
    public double temperatureAt(double depth) { return EarthProfile.temperature(this,depth); }
    public double pressureAt(double depth) { return EarthProfile.pressure(this,depth); }
    public double porePressureAt(double depth){return Math.max(0,depth)*.00981*cell.pressureFactor();}
    public EarthLayer layerAt(double depth){return EarthProfile.layer(this,depth);}
    public double fracturePressureAt(double depth) { return Math.max(0, depth) * 0.0165*(generationVersion==1?1:1-.15*fault.activity()); }
}
