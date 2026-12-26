package com.liulichaoxi.earthscore.telemetry;

import com.liulichaoxi.earthscore.geology.*;
import net.minecraft.nbt.*;
import java.util.*;

/** A synthetic core-field scenario and instrument error envelope; not IGRF/WMM or an Earth inversion. */
public final class CoreMagneticField {
    public static final int VERSION=1;
    public record Vector(int xNt,int yNt,int zNt){
        public double magnitudeNt(){return Math.sqrt((double)xNt*xNt+(double)yNt*yNt+(double)zNt*zNt);}
    }
    public record Reading(Vector vector,int errorPerAxisNt){
        public CompoundTag save(){var t=new CompoundTag();t.putInt("modelVersion",VERSION);t.putString("frame","minecraft_xyz");t.putInt("xNt",vector.xNt());t.putInt("yNt",vector.yNt());t.putInt("zNt",vector.zNt());t.putInt("errorPerAxisNt",errorPerAxisNt);return t;}
    }
    public static boolean coreDepth(int depth){return depth>=EarthProfile.OUTER_CORE_TOP&&depth<EarthProfile.INNER_CORE_TOP;}
    public static Vector reference(long seed,int x,int z,int depth){
        if(!coreDepth(depth))throw new IllegalArgumentException("Outer-core field requires an outer-core depth");
        double d=(depth-EarthProfile.OUTER_CORE_TOP)/(double)(EarthProfile.INNER_CORE_TOP-EarthProfile.OUTER_CORE_TOP);
        double a=GeologyGenerator.noise(seed^0x4D41474E45544CL,x,z,8192),b=GeologyGenerator.noise(seed^0x434F52454649454CL,x,z,16384);
        return new Vector((int)Math.round(1_100_000+600_000*(2*a-1)+250_000*Math.sin(d*Math.PI*2)),
                (int)Math.round(900_000*(2*b-1)+350_000*Math.cos(d*Math.PI)),
                (int)Math.round(1_400_000+500_000*(a-b)+300_000*Math.sin(d*Math.PI)));
    }
    public static Reading measure(long seed,int x,int z,int depth,int integrity,long tick){
        var v=reference(seed,x,z,depth);int error=20_000+Math.clamp(100-integrity,0,100)*2_000;
        // Only the instrument error changes by acquisition window; no time simulation is stored or replayed.
        long window=Math.floorDiv(tick,1200);int dx=bias(seed^window^0x31AL,x,z,error),dy=bias(seed^window^0x52BL,x,z,error),dz=bias(seed^window^0x73CL,x,z,error);
        return new Reading(new Vector(v.xNt()+dx,v.yNt()+dy,v.zNt()+dz),error);
    }
    private static int bias(long seed,int x,int z,int error){return (int)Math.round((GeologyGenerator.noise(seed,x,z,128)-.5)*error);}
    public static Optional<Reading> read(Tag raw){
        if(!(raw instanceof CompoundTag t)||!t.contains("modelVersion",Tag.TAG_INT)||t.getInt("modelVersion")!=VERSION||!t.getString("frame").equals("minecraft_xyz"))return Optional.empty();
        for(String key:List.of("xNt","yNt","zNt","errorPerAxisNt"))if(!t.contains(key,Tag.TAG_INT))return Optional.empty();
        int x=t.getInt("xNt"),y=t.getInt("yNt"),z=t.getInt("zNt"),e=t.getInt("errorPerAxisNt");
        if(Math.abs((long)x)>8_000_000||Math.abs((long)y)>8_000_000||Math.abs((long)z)>8_000_000||e<20_000||e>220_000)return Optional.empty();
        return Optional.of(new Reading(new Vector(x,y,z),e));
    }
    public static Optional<Reading> observation(CompoundTag t){
        return coreDepth(t.getInt("depth"))&&t.getString("rock").equals(RockType.LIQUID_IRON_NICKEL.name())?read(t.get("magnetic")):Optional.empty();
    }
    private CoreMagneticField(){}
}
