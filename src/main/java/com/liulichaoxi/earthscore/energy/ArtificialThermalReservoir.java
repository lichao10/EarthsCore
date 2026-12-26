package com.liulichaoxi.earthscore.energy;

import com.liulichaoxi.earthscore.geology.*;
import net.minecraft.nbt.CompoundTag;

/** A player's modified dry-rock pocket. Unmodified geology is never serialized. */
public final class ArtificialThermalReservoir {
    public static final int WATER_CAPACITY=2_000_000;
    public final Reservoir reservoir;
    public final int x,z;
    public long waterStock,heatUsed,waterLost;
    public double connectivity=.35;
    public ArtificialThermalReservoir(String id,int x,int z,int depth){this.x=x;this.z=z;reservoir=new Reservoir(id,FluidKind.HOT_WATER,Math.max(0,depth-200),depth+200,WATER_CAPACITY);}
    public boolean contains(int sx,int sz,double depth){return Math.pow((double)sx-x,2)+Math.pow((double)sz-z,2)<=64*64&&reservoir.contains(depth);}
    public long heatRemaining(){return Math.max(0,WATER_CAPACITY*ThermalPlant.HOT_HEAT_PER_MB-heatUsed);}
    public CompoundTag save(){var t=new CompoundTag();t.putString("id",reservoir.id());t.putInt("x",x);t.putInt("z",z);t.putInt("depth",reservoir.topMetres()+200);t.putLong("water",waterStock);t.putLong("heatUsed",heatUsed);t.putLong("waterLost",waterLost);t.putDouble("connectivity",connectivity);return t;}
    public static ArtificialThermalReservoir load(CompoundTag t){
        var r=new ArtificialThermalReservoir(t.getString("id"),t.getInt("x"),t.getInt("z"),Math.clamp(t.getInt("depth"),2500,12000));
        r.waterStock=Math.clamp(t.getLong("water"),0,WATER_CAPACITY);r.heatUsed=Math.clamp(t.getLong("heatUsed"),0,WATER_CAPACITY*ThermalPlant.HOT_HEAT_PER_MB);r.waterLost=Math.max(0,t.getLong("waterLost"));double c=t.getDouble("connectivity");r.connectivity=Double.isFinite(c)?Math.clamp(c,.25,1):.35;return r;
    }
}
