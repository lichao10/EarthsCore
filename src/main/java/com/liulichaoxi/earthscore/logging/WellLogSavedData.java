package com.liulichaoxi.earthscore.logging;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.*;

/** Acquired work only; no generated columns, offline timers, implicit loading or second copy in a machine. */
public final class WellLogSavedData extends SavedData {
    public static final int SCHEMA=1,MAX_WELLS=512,MAX_RUNS=1024,MAX_ACTIVE=64;
    private final LinkedHashMap<UUID,WellLogRun> runs=new LinkedHashMap<>();
    public static WellLogSavedData get(ServerLevel level){
        return level.getDataStorage().computeIfAbsent(new Factory<>(WellLogSavedData::new,WellLogSavedData::load),"earths_core_well_logs");
    }
    public Optional<WellLogRun> run(UUID id){return Optional.ofNullable(runs.get(id));}
    public List<WellLogRun> runs(){return List.copyOf(runs.values());}
    public List<WellLogRun> forWell(UUID well){return runs.values().stream().filter(r->r.well.equals(well)).toList();}
    public boolean locked(UUID well){return runs.values().stream().anyMatch(r->r.running()&&r.well.equals(well));}
    public boolean canAdd(WellLogRun run){
        if(run==null||run.nextPoint()!=0||run.state()!=WellLogRun.State.ACTIVE||runs.containsKey(run.id)||locked(run.well)||runs.size()>=MAX_RUNS)return false;
        if(runs.values().stream().filter(WellLogRun::running).count()>=MAX_ACTIVE)return false;
        return runs.values().stream().anyMatch(r->r.well.equals(run.well))||runs.values().stream().map(r->r.well).distinct().count()<MAX_WELLS;
    }
    /** Invoke only within the same server action as the already preflighted startup payment. */
    public boolean addStarted(WellLogRun run){if(!canAdd(run))return false;runs.put(run.id,run);setDirty();return true;}
    public boolean cancel(UUID run,UUID device){var current=runs.get(run);if(current==null||!current.device.equals(device)||!current.cancel())return false;setDirty();return true;}
    /** Repeated evidence stays one point with a non-zero systematic error; returns actual acquisitions only. */
    public List<WellLogPoint> points(UUID well){
        var points=new LinkedHashMap<UUID,WellLogPoint>();
        for(var run:runs.values())if(run.well.equals(well))for(var point:run.points())points.put(point.id(),point);
        return points.values().stream().sorted(Comparator.comparingInt(WellLogPoint::depth)).limit(WellLogRun.MAX_POINTS).toList();
    }
    @Override public CompoundTag save(CompoundTag t,HolderLookup.Provider lookup){
        t.putInt("schemaVersion",SCHEMA);var list=new ListTag();runs.values().forEach(r->list.add(r.save()));t.put("runs",list);return t;
    }
    public static WellLogSavedData load(CompoundTag t,HolderLookup.Provider lookup){
        if(t.getInt("schemaVersion")!=SCHEMA)throw new IllegalArgumentException("Unsupported saved well-log schema; refusing to overwrite it");
        if(!(t.get("runs") instanceof ListTag list)||!list.isEmpty()&&list.getElementType()!=Tag.TAG_COMPOUND||list.size()>MAX_RUNS)
            throw new IllegalArgumentException("Invalid saved well-log list");
        var data=new WellLogSavedData();var wells=new HashSet<UUID>();var activeWells=new HashSet<UUID>();int active=0;
        for(var value:list){
            var r=WellLogRun.load((CompoundTag)value).orElse(null);
            if(r==null)throw new IllegalArgumentException("Invalid saved acquisition; refusing to discard paid progress");
            if(data.runs.containsKey(r.id)||r.running()&&!activeWells.add(r.well))throw new IllegalArgumentException("Duplicate saved acquisition or active well lock");
            wells.add(r.well);if(r.running())active++;
            if(wells.size()>MAX_WELLS||active>MAX_ACTIVE)throw new IllegalArgumentException("Saved acquisitions exceed supported capacity");
            data.runs.put(r.id,r);
        }
        return data;
    }
}
