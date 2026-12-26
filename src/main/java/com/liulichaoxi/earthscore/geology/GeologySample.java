package com.liulichaoxi.earthscore.geology;
import net.minecraft.server.level.ServerLevel;
import java.util.Optional;
/** Server-side ground truth; callers must apply observation rules before sending it to a player. */
public record GeologySample(double depth,RockType lithology,double temperature,double pressure,double hardness,double fracture,Optional<FluidKind> fluid,GeoProvince province){
    public static GeologySample sample(ServerLevel level,int x,int z,double depth){var c=GeologySavedData.get(level).column(level.getSeed(),x,z);return new GeologySample(depth,c.rockAt(depth),c.temperatureAt(depth),c.pressureAt(depth),c.rockAt(depth).hardness(),c.cell().fracture(),c.reservoir().filter(r->r.contains(depth)).map(Reservoir::fluid),c.province());}
}
