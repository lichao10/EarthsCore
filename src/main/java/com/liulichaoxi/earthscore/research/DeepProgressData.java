package com.liulichaoxi.earthscore.research;

import com.liulichaoxi.earthscore.geology.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.*;

/** World-wide discoveries; never research points. Travel anchors are saved separately from raw geology. */
public final class DeepProgressData extends SavedData {
    private final EnumSet<Discovery> discoveries=EnumSet.noneOf(Discovery.class);
    private final Map<UUID,Anchor> anchors=new HashMap<>();
    private final Map<UUID,Map<TransitKey,Anchor>> departures=new HashMap<>();
    private final Set<Anchor> shelters=new HashSet<>();
    private double deepest;
    public record Anchor(ResourceLocation dimension,BlockPos pos){}
    public record TransitKey(ResourceLocation from,int toward){}
    public static DeepProgressData get(ServerLevel level){return level.getServer().overworld().getDataStorage().computeIfAbsent(new Factory<>(DeepProgressData::new,DeepProgressData::load),"earths_core_deep_progress");}
    public boolean unlocked(Discovery d){return discoveries.contains(d);}
    public int mask(){int mask=0;for(Discovery d:discoveries)mask|=1<<d.ordinal();return mask;}
    public double deepest(){return deepest;}
    public List<Discovery> recordDepth(GeologicalColumn column,double depth){
        EarthProfile.checkDepth(depth);deepest=Math.max(deepest,depth);List<Discovery> gained=new ArrayList<>();
        for(Discovery d:Discovery.values())if(depth>=Discovery.threshold(d,column)&&discoveries.add(d))gained.add(d);
        setDirty();return List.copyOf(gained);
    }
    public void anchor(UUID player,ServerLevel level,BlockPos pos){anchors.put(player,new Anchor(level.dimension().location(),pos.immutable()));setDirty();}
    public Optional<Anchor> anchor(UUID player){return Optional.ofNullable(anchors.get(player));}
    public void departure(UUID player,ServerLevel level,int toward,BlockPos pos){departures.computeIfAbsent(player,id->new HashMap<>()).put(new TransitKey(level.dimension().location(),toward),new Anchor(level.dimension().location(),pos.immutable()));setDirty();}
    public Optional<Anchor> departure(UUID player,ResourceLocation from,int toward){return Optional.ofNullable(departures.getOrDefault(player,Map.of()).get(new TransitKey(from,toward)));}
    public boolean shelter(ServerLevel level,BlockPos center){return shelters.contains(new Anchor(level.dimension().location(),center.immutable()));}
    public void rememberShelter(ServerLevel level,BlockPos center){shelters.add(new Anchor(level.dimension().location(),center.immutable()));setDirty();}
    @Override public CompoundTag save(CompoundTag t,HolderLookup.Provider registries){
        t.putInt("discoveries",mask());t.putDouble("deepest",deepest);ListTag list=new ListTag();
        anchors.forEach((id,a)->{CompoundTag e=new CompoundTag();e.putUUID("player",id);e.putString("dimension",a.dimension().toString());e.putLong("pos",a.pos().asLong());list.add(e);});t.put("anchors",list);
        ListTag routes=new ListTag();departures.forEach((id,map)->map.forEach((key,a)->{var e=new CompoundTag();e.putUUID("player",id);e.putString("from",key.from().toString());e.putInt("toward",key.toward());e.putString("dimension",a.dimension().toString());e.putLong("pos",a.pos().asLong());routes.add(e);}));t.put("layerDepartures",routes);
        ListTag rooms=new ListTag();shelters.forEach(a->{var e=new CompoundTag();e.putString("dimension",a.dimension().toString());e.putLong("pos",a.pos().asLong());rooms.add(e);});t.put("arrivalShelters",rooms);return t;
    }
    public static DeepProgressData load(CompoundTag t,HolderLookup.Provider registries){
        DeepProgressData d=new DeepProgressData();int mask=t.getInt("discoveries");for(Discovery stage:Discovery.values())if((mask&(1<<stage.ordinal()))!=0)d.discoveries.add(stage);
        double storedDepth=t.getDouble("deepest");d.deepest=Double.isFinite(storedDepth)?Math.clamp(storedDepth,0,EarthProfile.RADIUS):0;
        for(Tag value:t.getList("anchors",Tag.TAG_COMPOUND)){CompoundTag e=(CompoundTag)value;ResourceLocation dimension=ResourceLocation.tryParse(e.getString("dimension"));if(e.hasUUID("player")&&dimension!=null)d.anchors.put(e.getUUID("player"),new Anchor(dimension,BlockPos.of(e.getLong("pos"))));}
        for(Tag value:t.getList("layerDepartures",Tag.TAG_COMPOUND)){var e=(CompoundTag)value;var from=ResourceLocation.tryParse(e.getString("from"));var dimension=ResourceLocation.tryParse(e.getString("dimension"));int toward=e.getInt("toward");if(e.hasUUID("player")&&from!=null&&dimension!=null&&toward>=0&&toward<=4)d.departures.computeIfAbsent(e.getUUID("player"),id->new HashMap<>()).put(new TransitKey(from,toward),new Anchor(dimension,BlockPos.of(e.getLong("pos"))));}
        for(Tag value:t.getList("arrivalShelters",Tag.TAG_COMPOUND)){var e=(CompoundTag)value;var dimension=ResourceLocation.tryParse(e.getString("dimension"));if(dimension!=null)d.shelters.add(new Anchor(dimension,BlockPos.of(e.getLong("pos"))));}
        return d;
    }
}
