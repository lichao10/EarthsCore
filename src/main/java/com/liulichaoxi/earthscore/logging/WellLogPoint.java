package com.liulichaoxi.earthscore.logging;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** One acquired reading. It deliberately contains no generated rock, contact or reservoir identity. */
public record WellLogPoint(UUID id,UUID run,UUID well,ResourceLocation dimension,BlockPos wellPos,
        int depth,double temperature,double pressure,double sonic,
        double temperatureError,double pressureError,double sonicError,
        int quality,int casingDepth,int integrity,int generationVersion,int deepCrustVersion,int measurementVersion,long time) {
    public static final int SCHEMA=1,MAX_DEPTH=60000,MEASUREMENT_VERSION=1;
    public WellLogPoint {
        Objects.requireNonNull(id);Objects.requireNonNull(run);Objects.requireNonNull(well);
        Objects.requireNonNull(dimension);wellPos=Objects.requireNonNull(wellPos).immutable();
        if(depth<WellLogRun.MIN_TARGET||depth>MAX_DEPTH||time<0||quality<0||quality>100||integrity<0||integrity>100
                ||casingDepth<0||casingDepth>6371000||generationVersion<1||generationVersion>2
                ||deepCrustVersion<1||deepCrustVersion>2||generationVersion==1&&deepCrustVersion!=1
                ||measurementVersion!=MEASUREMENT_VERSION)throw new IllegalArgumentException("Unsupported well-log point identity or bounds");
        finite(temperature,0,10000);finite(pressure,0,1000000);finite(sonic,1,10000);
        finite(temperatureError,25,10000);finite(pressureError,1,1000000);finite(sonicError,.01,10000);
        if(!id.equals(stableId(well,dimension,depth,generationVersion,deepCrustVersion,measurementVersion)))
            throw new IllegalArgumentException("Well-log point identity does not match its acquisition location");
    }
    private static void finite(double value,double min,double max){if(!Double.isFinite(value)||value<min||value>max)throw new IllegalArgumentException("Invalid well-log reading");}
    /** A repeated run is the same evidence family, not another independent point of precision. */
    public static UUID stableId(UUID well,ResourceLocation dimension,int depth,int generation,int deep,int measurement){
        return UUID.nameUUIDFromBytes(("earths_core:well_log/"+well+"/"+dimension+"/"+depth+"/"+generation+"/"+deep+"/"+measurement).getBytes(StandardCharsets.UTF_8));
    }
    public CompoundTag save(){
        var t=new CompoundTag();t.putInt("schemaVersion",SCHEMA);t.putUUID("id",id);t.putUUID("run",run);t.putUUID("well",well);
        t.putString("dimension",dimension.toString());t.putLong("wellPos",wellPos.asLong());t.putInt("depth",depth);
        t.putDouble("temperature",temperature);t.putDouble("pressure",pressure);t.putDouble("sonic",sonic);
        t.putDouble("temperatureError",temperatureError);t.putDouble("pressureError",pressureError);t.putDouble("sonicError",sonicError);
        t.putInt("quality",quality);t.putInt("casingDepth",casingDepth);t.putInt("integrity",integrity);
        t.putInt("generationVersion",generationVersion);t.putInt("deepCrustVersion",deepCrustVersion);t.putInt("measurementVersion",measurementVersion);t.putLong("time",time);return t;
    }
    public static Optional<WellLogPoint> load(CompoundTag t){
        try{
            if(t.getInt("schemaVersion")!=SCHEMA||!t.hasUUID("id")||!t.hasUUID("run")||!t.hasUUID("well"))return Optional.empty();
            var dimension=ResourceLocation.tryParse(t.getString("dimension"));if(dimension==null)return Optional.empty();
            return Optional.of(new WellLogPoint(t.getUUID("id"),t.getUUID("run"),t.getUUID("well"),dimension,BlockPos.of(t.getLong("wellPos")),
                    t.getInt("depth"),t.getDouble("temperature"),t.getDouble("pressure"),t.getDouble("sonic"),
                    t.getDouble("temperatureError"),t.getDouble("pressureError"),t.getDouble("sonicError"),
                    t.getInt("quality"),t.getInt("casingDepth"),t.getInt("integrity"),t.getInt("generationVersion"),
                    t.getInt("deepCrustVersion"),t.getInt("measurementVersion"),t.getLong("time")));
        }catch(IllegalArgumentException|NullPointerException ignored){return Optional.empty();}
    }
}
