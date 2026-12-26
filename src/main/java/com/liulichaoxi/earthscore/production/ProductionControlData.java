package com.liulichaoxi.earthscore.production;

import com.liulichaoxi.earthscore.machine.MachineBlockEntity;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.*;

/** Only explicit valve/lift changes, keyed to a persistent well; observing a well creates no record. */
public final class ProductionControlData extends SavedData {
    public static final int SCHEMA=1,MAX_WELLS=4096;
    public record Setting(int valve,boolean lift,int backPressureKPa){
        public Setting(int valve,boolean lift){this(valve,lift,0);}
    }
    private final Map<UUID,CompoundTag> wells=new LinkedHashMap<>();
    private CompoundTag original=new CompoundTag();
    private boolean readOnly;
    public static ProductionControlData get(ServerLevel level){return level.getServer().overworld().getDataStorage().computeIfAbsent(new Factory<>(ProductionControlData::new,ProductionControlData::load),"earths_core_production_control");}
    public Setting setting(UUID well){var t=wells.get(well);return t==null?new Setting(100,true):new Setting(t.getInt("valve"),t.getBoolean("lift"),t.getInt("backPressureKPa"));}
    public static boolean validBackPressure(int value){return value==0||value==2000||value==10000||value==80000;}
    public boolean readOnly(){return readOnly;}
    public int size(){return wells.size();}
    public boolean change(MachineBlockEntity host,int valve,boolean lift){
        return change(host,valve,lift,setting(host.well().id).backPressureKPa());
    }
    public boolean backPressure(MachineBlockEntity host,int value){var old=setting(host.well().id);return change(host,old.valve(),old.lift(),value);}
    private boolean change(MachineBlockEntity host,int valve,boolean lift,int backPressureKPa){
        if(!validBackPressure(backPressureKPa))return false;
        if(readOnly||valve<0||valve>100||valve%25!=0||!(host.getLevel() instanceof ServerLevel level)||!level.isLoaded(host.getBlockPos())||level.getBlockEntity(host.getBlockPos())!=host||!ProductionOperation.supported(host))return false;
        var id=host.well().id;var old=wells.get(id);if(old==null&&wells.size()>=MAX_WELLS)return false;
        var t=old==null?new CompoundTag():old.copy();t.putUUID("well",id);t.putString("dimension",level.dimension().location().toString());t.putLong("pos",host.getBlockPos().asLong());t.putInt("valve",valve);t.putBoolean("lift",lift);if(backPressureKPa!=0||t.contains("backPressureKPa"))t.putInt("backPressureKPa",backPressureKPa);t.putLong("changedAt",level.getGameTime());wells.put(id,t);setDirty();return true;
    }
    @Override public CompoundTag save(CompoundTag t,HolderLookup.Provider lookup){if(readOnly)return original.copy();t.merge(original.copy());t.putInt("schemaVersion",SCHEMA);var list=new ListTag();wells.values().forEach(v->list.add(v.copy()));t.put("wells",list);return t;}
    public static ProductionControlData load(CompoundTag t,HolderLookup.Provider lookup){
        var d=new ProductionControlData();d.original=t.copy();if(t.getInt("schemaVersion")!=SCHEMA||!t.contains("wells",Tag.TAG_LIST)){d.readOnly=true;return d;}
        var list=(ListTag)t.get("wells");if(list.size()>MAX_WELLS||!list.isEmpty()&&list.getElementType()!=Tag.TAG_COMPOUND){d.readOnly=true;return d;}
        for(var value:list){var row=(CompoundTag)value;int valve=row.getInt("valve");if(!row.hasUUID("well")||!row.contains("valve",Tag.TAG_INT)||!row.contains("lift",Tag.TAG_BYTE)||valve<0||valve>100||valve%25!=0||row.contains("backPressureKPa")&&(!row.contains("backPressureKPa",Tag.TAG_INT)||!validBackPressure(row.getInt("backPressureKPa")))||d.wells.containsKey(row.getUUID("well"))){d.readOnly=true;d.wells.clear();return d;}d.wells.put(row.getUUID("well"),row.copy());}return d;
    }
}
