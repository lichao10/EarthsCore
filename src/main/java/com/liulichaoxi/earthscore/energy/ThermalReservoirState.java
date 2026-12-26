package com.liulichaoxi.earthscore.energy;

import net.minecraft.nbt.*;
import java.util.*;

/** Versioned finite lumped-heat model. No geology generation, world ticks, inventory access or offline recovery. */
public final class ThermalReservoirState {
    public static final int SCHEMA=1,MODEL=2,RETURN_DECI_C=400,MIN_CONNECTIVITY=250_000,MAX_CONNECTIVITY=1_000_000;
    public static final long MAX_WATER_CAPACITY=1_000_000_000L;
    public record Quote(long revision,long tick,int waterMb,int heatPerMb,long heatHU){}
    private final CompoundTag original;
    private String source="";
    private long waterCapacity,initialUsedHeat,initialWaterDeficit,deliveredHeat,producedWater,returnedWater,lostWater,revision,lastTick;
    private int initialTemperature,baseConnectivity;
    private boolean readOnly;

    public ThermalReservoirState(String source,long waterCapacity,long alreadyUsedHeat,int temperatureDeciC,int connectivityPpm,long tick){
        this(source,waterCapacity,alreadyUsedHeat,0,temperatureDeciC,connectivityPpm,tick);
    }
    public ThermalReservoirState(String source,long waterCapacity,long alreadyUsedHeat,long missingWater,int temperatureDeciC,int connectivityPpm,long tick){
        original=new CompoundTag();this.source=Objects.requireNonNull(source);this.waterCapacity=waterCapacity;
        initialUsedHeat=alreadyUsedHeat;initialWaterDeficit=missingWater;initialTemperature=temperatureDeciC;baseConnectivity=connectivityPpm;lastTick=tick;validate();
    }
    private ThermalReservoirState(CompoundTag tag){original=tag.copy();}
    public boolean readOnly(){return readOnly;}
    public String source(){return source;}
    public long revision(){return revision;}
    public long producedWater(){return producedWater;}
    public long returnedWater(){return returnedWater;}
    public long lostWater(){return lostWater;}
    public long deliveredHeat(){return deliveredHeat;}
    public long waterCapacity(){return waterCapacity;}
    public int baseConnectivity(){return baseConnectivity;}
    public long waterDeficit(){return readOnly?waterCapacity:initialWaterDeficit+producedWater-returnedWater;}
    public long heatCapacity(){return waterCapacity*ThermalPlant.HOT_HEAT_PER_MB;}
    public long heatRemaining(){return readOnly?0:heatCapacity()-initialUsedHeat-deliveredHeat;}
    /** A bounded hydraulic delivery proxy, not a simulated fracture aperture or a measured permeability. */
    public int effectiveConnectivity(){
        if(readOnly)return 0;
        long deficit=Math.min(waterCapacity,waterDeficit());
        return (int)Math.max(MIN_CONNECTIVITY,baseConnectivity-deficit*200_000/waterCapacity);
    }
    public int temperatureDeciC(){
        if(readOnly)return 0;
        return RETURN_DECI_C+(int)((long)(initialTemperature-RETURN_DECI_C)*heatRemaining()/heatCapacity());
    }
    /** Eighteen finite carrier bands keep ordinary fluid buffers bounded; old untagged hot water stays at 18 HU/mB. */
    public int heatPerMb(){return readOnly||heatRemaining()==0?0:(int)Math.max(1,(heatRemaining()*18+heatCapacity()-1)/heatCapacity());}
    public int flowLimit(){return readOnly?0:Math.max(1,250*effectiveConnectivity()/MAX_CONNECTIVITY);}
    public Optional<Quote> quote(int requested,long actualAvailableWater,long tick){
        if(readOnly||requested<=0||actualAvailableWater<=0||tick<lastTick||tick-lastTick<20||revision==Long.MAX_VALUE)return Optional.empty();
        int heat=heatPerMb();if(heat==0)return Optional.empty();
        int amount=(int)Math.min(Math.min(Math.min(Math.min(requested,flowLimit()),actualAvailableWater),waterCapacity-waterDeficit()),heatRemaining()/heat);
        return amount<=0?Optional.empty():Optional.of(new Quote(revision,tick,amount,heat,(long)amount*heat));
    }
    /** Trusted server adapter must preflight and pay physical water, FE and output before committing this same quote. */
    public boolean commit(Quote q){
        if(readOnly||q==null||q.revision!=revision||q.tick<lastTick||q.tick-lastTick<20||revision==Long.MAX_VALUE
                ||q.waterMb<=0||q.waterMb>flowLimit()||q.heatPerMb!=heatPerMb()||q.heatHU!=(long)q.waterMb*q.heatPerMb
                ||q.heatHU>heatRemaining()||q.waterMb>waterCapacity-waterDeficit()||producedWater>Long.MAX_VALUE-q.waterMb)return false;
        deliveredHeat+=q.heatHU;producedWater+=q.waterMb;lastTick=q.tick;revision++;return true;
    }
    /** Only actually accepted returned water is recorded. No heat is replenished by injection. */
    public boolean recordReturn(int supplied,int accepted){
        if(readOnly||supplied<=0||accepted<0||accepted>supplied||accepted>waterDeficit()
                ||returnedWater>Long.MAX_VALUE-accepted||lostWater>Long.MAX_VALUE-(supplied-accepted)||revision==Long.MAX_VALUE)return false;
        returnedWater+=accepted;lostWater+=supplied-accepted;revision++;return true;
    }
    /** Paid stimulation may improve the delivery proxy, never recreate used heat or remove water loss. */
    public boolean recordStimulation(){
        if(readOnly||baseConnectivity==MAX_CONNECTIVITY||revision==Long.MAX_VALUE)return false;
        baseConnectivity=Math.min(MAX_CONNECTIVITY,baseConnectivity+100_000);revision++;return true;
    }
    public CompoundTag save(){
        if(readOnly)return original.copy();var t=original.copy();t.putInt("schemaVersion",SCHEMA);t.putInt("modelVersion",MODEL);
        t.putString("source",source);t.putLong("waterCapacity",waterCapacity);t.putLong("initialUsedHeat",initialUsedHeat);t.putLong("initialWaterDeficit",initialWaterDeficit);
        t.putInt("initialTemperatureDeciC",initialTemperature);t.putInt("baseConnectivityPpm",baseConnectivity);
        t.putLong("deliveredHeat",deliveredHeat);t.putLong("producedWater",producedWater);t.putLong("returnedWater",returnedWater);
        t.putLong("lostWater",lostWater);t.putLong("revision",revision);t.putLong("lastTick",lastTick);return t;
    }
    private void validate(){
        if(source.isBlank()||source.length()>256||waterCapacity<1||waterCapacity>MAX_WATER_CAPACITY
                ||initialUsedHeat<0||initialUsedHeat>heatCapacity()||initialTemperature<=RETURN_DECI_C||initialTemperature>20_000
                ||baseConnectivity<MIN_CONNECTIVITY||baseConnectivity>MAX_CONNECTIVITY||deliveredHeat<0||deliveredHeat>heatCapacity()-initialUsedHeat
                ||initialWaterDeficit<0||initialWaterDeficit>waterCapacity||producedWater<0||producedWater>heatCapacity()
                ||returnedWater<0||returnedWater>initialWaterDeficit+producedWater||waterDeficit()>waterCapacity||lostWater<0
                ||deliveredHeat<producedWater||deliveredHeat>producedWater*18||revision<0||lastTick<0)throw new IllegalArgumentException("Invalid thermal evolution state");
    }
    public static ThermalReservoirState load(CompoundTag t){
        var s=new ThermalReservoirState(t);
        try{
            for(String key:List.of("schemaVersion","modelVersion","initialTemperatureDeciC","baseConnectivityPpm"))if(!t.contains(key,Tag.TAG_INT))throw new IllegalArgumentException("Missing integer");
            for(String key:List.of("waterCapacity","initialUsedHeat","initialWaterDeficit","deliveredHeat","producedWater","returnedWater","lostWater","revision","lastTick"))if(!t.contains(key,Tag.TAG_LONG))throw new IllegalArgumentException("Missing counter");
            if(!t.contains("source",Tag.TAG_STRING)||t.getInt("schemaVersion")!=SCHEMA||t.getInt("modelVersion")!=MODEL)throw new IllegalArgumentException("Unknown thermal model");
            s.source=t.getString("source");s.waterCapacity=t.getLong("waterCapacity");s.initialUsedHeat=t.getLong("initialUsedHeat");s.initialWaterDeficit=t.getLong("initialWaterDeficit");
            s.initialTemperature=t.getInt("initialTemperatureDeciC");s.baseConnectivity=t.getInt("baseConnectivityPpm");
            s.deliveredHeat=t.getLong("deliveredHeat");s.producedWater=t.getLong("producedWater");s.returnedWater=t.getLong("returnedWater");
            s.lostWater=t.getLong("lostWater");s.revision=t.getLong("revision");s.lastTick=t.getLong("lastTick");s.validate();
        }catch(RuntimeException invalid){s.readOnly=true;}
        return s;
    }
}
