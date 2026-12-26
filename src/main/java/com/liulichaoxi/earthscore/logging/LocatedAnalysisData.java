package com.liulichaoxi.earthscore.logging;

import com.liulichaoxi.earthscore.geology.EarthProfile;
import com.liulichaoxi.earthscore.geology.GeologySavedData;
import com.liulichaoxi.earthscore.geology.RockType;
import com.liulichaoxi.earthscore.survey.SampleProvenance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.saveddata.SavedData;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Exact sources captured when an actual analysis report is accepted. Never expands aggregate depth ranges. */
public final class LocatedAnalysisData extends SavedData {
    public static final int SCHEMA=1,MAX_RECORDS=4096;
    private static final Set<String> SOURCES=Set.of("borehole","autonomous_probe","geological_hammer","robot_sampler");
    private final LinkedHashMap<UUID,Entry> records=new LinkedHashMap<>();

    public record Entry(UUID id,UUID well,ResourceLocation dimension,int x,int z,int depth,RockType rock,String source,
            int generationVersion,int deepCrustVersion,long analyzedAt,ResourceLocation laboratoryDimension,
            BlockPos laboratory,long recordedAt,UUID robot,UUID task,Integer physicalY) {
        public Entry {
            Objects.requireNonNull(id);Objects.requireNonNull(dimension);Objects.requireNonNull(rock);
            Objects.requireNonNull(laboratoryDimension);laboratory=Objects.requireNonNull(laboratory).immutable();
            if(!SOURCES.contains(source)||depth<0||depth>EarthProfile.RADIUS||analyzedAt<0||recordedAt<0
                    ||generationVersion<1||deepCrustVersion<1||Math.abs((long)x)>30_000_000||Math.abs((long)z)>30_000_000
                    ||Set.of("borehole","autonomous_probe").contains(source)&&well==null
                    ||source.equals("robot_sampler")&&(robot==null||task==null||physicalY==null)
                    ||physicalY!=null&&(physicalY< -2048||physicalY>2047)
                    ||!id.equals(identity(well,dimension,x,z,depth,rock,source,generationVersion,deepCrustVersion,robot,task,physicalY)))
                throw new IllegalArgumentException("Invalid exact located analysis source");
        }
        public boolean supported(){return generationVersion<=2&&deepCrustVersion<=2&&(generationVersion!=1||deepCrustVersion==1);}
        public CompoundTag save(){
            var t=new CompoundTag();t.putUUID("id",id);if(well!=null)t.putUUID("well",well);
            t.putString("dimension",dimension.toString());t.putInt("x",x);t.putInt("z",z);t.putInt("depth",depth);
            t.putString("rock",rock.name());t.putString("source",source);t.putInt("generationVersion",generationVersion);
            t.putInt("deepCrustVersion",deepCrustVersion);t.putLong("analyzedAt",analyzedAt);
            t.putString("laboratoryDimension",laboratoryDimension.toString());t.putLong("laboratory",laboratory.asLong());t.putLong("recordedAt",recordedAt);
            if(robot!=null)t.putUUID("robot",robot);if(task!=null)t.putUUID("task",task);if(physicalY!=null)t.putInt("y",physicalY);return t;
        }
        public KnownSectionBuilder.Sample sample(){
            if(!supported()||well==null||depth>WellLogPoint.MAX_DEPTH)throw new IllegalArgumentException("Source is not interpretable in a crust well section");
            return new KnownSectionBuilder.Sample(id,well,dimension,depth,rock.id(),generationVersion,deepCrustVersion,analyzedAt);
        }
    }

    public static LocatedAnalysisData get(ServerLevel level){
        return level.getServer().overworld().getDataStorage().computeIfAbsent(new Factory<>(LocatedAnalysisData::new,LocatedAnalysisData::load),"earths_core_located_analyses");
    }
    public int size(){return records.size();}
    public boolean atCapacity(){return records.size()>=MAX_RECORDS;}
    public List<Entry> forWell(ResourceLocation dimension,UUID well){
        return records.values().stream().filter(e->e.dimension.equals(dimension)&&Objects.equals(e.well,well)).toList();
    }
    /** Exact identity includes depth, pinned geology and robot/task/Y when present. */
    public Optional<Entry> forSample(ItemStack sample){
        var origin=SampleProvenance.origin(sample);if(origin.isEmpty())return Optional.empty();var o=origin.get();
        var root=sample.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();var t=root.getCompound(root.contains("earths_core_analysis",Tag.TAG_COMPOUND)?"earths_core_analysis":"earths_core_sample");
        UUID robot=t.hasUUID("robot")?t.getUUID("robot"):null,task=t.hasUUID("task")?t.getUUID("task"):null;
        Integer y=t.contains("y",Tag.TAG_INT)?t.getInt("y"):null;
        return Optional.ofNullable(records.get(identity(o.well(),o.dimension(),o.x(),o.z(),o.depth(),o.rock(),o.source(),o.generationVersion(),o.deepCrustVersion(),robot,task,y)));
    }
    /** Called only after ScientificData has accepted the real paid report; full exact storage never fabricates a point. */
    public boolean recordReport(ServerLevel laboratory,ItemStack report){
        var entry=fromReport(laboratory,report);if(entry.isEmpty())return false;var value=entry.get();
        if(records.containsKey(value.id))return true;if(atCapacity())return false;
        records.put(value.id,value);setDirty();return true;
    }
    private static Optional<Entry> fromReport(ServerLevel laboratory,ItemStack report){
        var root=report.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        if(!root.contains("earths_core_analysis",Tag.TAG_COMPOUND))return Optional.empty();
        var tag=root.getCompound("earths_core_analysis");var origin=SampleProvenance.origin(report);
        if(origin.isEmpty()||!tag.contains("analyzedAt",Tag.TAG_LONG)||!tag.contains("laboratory",Tag.TAG_LONG)
                ||!tag.contains("laboratoryDimension",Tag.TAG_STRING))return Optional.empty();
        var o=origin.get();var sourceLevel=laboratory.getServer().getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,o.dimension()));
        if(sourceLevel==null||GeologySavedData.get(sourceLevel).generationVersion()!=o.generationVersion())return Optional.empty();
        var row=tag.copy();row.putString("rock",o.rock().name());row.putString("dimension",o.dimension().toString());
        row.putInt("x",o.x());row.putInt("z",o.z());row.putInt("depth",o.depth());row.putString("source",o.source());
        row.putInt("generationVersion",o.generationVersion());row.putInt("deepCrustVersion",o.deepCrustVersion());
        if(o.well()!=null)row.putUUID("well",o.well());else row.remove("well");
        row.putLong("recordedAt",laboratory.getServer().overworld().getGameTime());
        return fromTag(row,false);
    }
    /** Returns only the aggregate's one retained exact point, with no synthetic minDepth sample. */
    public static Optional<Entry> historicalPoint(CompoundTag aggregate){
        if(aggregate.getBoolean("exactSourceAttempted")||!aggregate.hasUUID("recordId")||!aggregate.contains("time",Tag.TAG_LONG))return Optional.empty();
        return fromTag(aggregate,true);
    }
    private static Optional<Entry> fromTag(CompoundTag t,boolean historical){
        try{
            for(String key:List.of("x","z","depth","generationVersion"))if(!t.contains(key,Tag.TAG_INT))return Optional.empty();
            for(String key:List.of("dimension","rock","source","laboratoryDimension"))if(!t.contains(key,Tag.TAG_STRING))return Optional.empty();
            for(String key:List.of("analyzedAt","laboratory",historical?"time":"recordedAt"))if(!t.contains(key,Tag.TAG_LONG))return Optional.empty();
            if(t.contains("deepCrustVersion")&&!t.contains("deepCrustVersion",Tag.TAG_INT))return Optional.empty();
            var dimension=ResourceLocation.tryParse(t.getString("dimension"));var laboratory=ResourceLocation.tryParse(t.getString("laboratoryDimension"));
            if(dimension==null||laboratory==null)return Optional.empty();
            UUID well=t.hasUUID("well")?t.getUUID("well"):null,robot=t.hasUUID("robot")?t.getUUID("robot"):null,task=t.hasUUID("task")?t.getUUID("task"):null;
            Integer y=t.contains("y",Tag.TAG_INT)?t.getInt("y"):null;
            int x=t.getInt("x"),z=t.getInt("z"),depth=t.getInt("depth"),generation=t.getInt("generationVersion"),deep=t.contains("deepCrustVersion")?t.getInt("deepCrustVersion"):1;
            var rock=RockType.valueOf(t.getString("rock"));String source=t.getString("source");
            UUID id=identity(well,dimension,x,z,depth,rock,source,generation,deep,robot,task,y);
            if(!historical&&t.hasUUID("id")&&!t.getUUID("id").equals(id))return Optional.empty();
            return Optional.of(new Entry(id,well,dimension,x,z,depth,rock,source,generation,deep,t.getLong("analyzedAt"),laboratory,
                BlockPos.of(t.getLong("laboratory")),historical?t.getLong("time"):t.getLong("recordedAt"),robot,task,y));
        }catch(IllegalArgumentException ignored){return Optional.empty();}
    }
    private static UUID identity(UUID well,ResourceLocation dimension,int x,int z,int depth,RockType rock,String source,int generation,int deep,UUID robot,UUID task,Integer y){
        return UUID.nameUUIDFromBytes(("earths_core:located_analysis/"+dimension+"/"+x+"/"+z+"/"+depth+"/"+rock+"/"+source+"/"+well+"/"+generation+"/"+deep+"/"+robot+"/"+task+"/"+y).getBytes(StandardCharsets.UTF_8));
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider lookup){
        tag.putInt("schemaVersion",SCHEMA);var list=new ListTag();records.values().forEach(e->list.add(e.save()));tag.put("records",list);return tag;
    }
    public static LocatedAnalysisData load(CompoundTag tag,HolderLookup.Provider lookup){
        if(tag.getInt("schemaVersion")!=SCHEMA||!(tag.get("records") instanceof ListTag list)
                ||!list.isEmpty()&&list.getElementType()!=Tag.TAG_COMPOUND||list.size()>MAX_RECORDS)
            throw new IllegalArgumentException("Unsupported or invalid exact-analysis storage; refusing to discard sources");
        var data=new LocatedAnalysisData();
        for(var value:list){var row=(CompoundTag)value;if(!row.hasUUID("id"))throw new IllegalArgumentException("Missing exact source identity");
            var entry=fromTag(row,false).orElseThrow(()->new IllegalArgumentException("Invalid exact source; refusing to discard it"));
            if(data.records.putIfAbsent(entry.id,entry)!=null)throw new IllegalArgumentException("Duplicate exact source identity");}
        return data;
    }
}
