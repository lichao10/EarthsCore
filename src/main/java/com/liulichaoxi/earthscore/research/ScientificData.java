package com.liulichaoxi.earthscore.research;

import com.liulichaoxi.earthscore.geology.*;
import com.liulichaoxi.earthscore.machine.*;
import com.liulichaoxi.earthscore.survey.SampleProvenance;
import com.liulichaoxi.earthscore.telemetry.*;
import com.liulichaoxi.earthscore.world.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.*;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Predicate;

/** Sparse records of real player work. Old aggregate flags never acquire invented origins. */
public final class ScientificData extends SavedData {
    public static final int MAX_RECORDS=4096,MAX_PROJECTS=1024;
    private final Map<String,CompoundTag> analyses=new LinkedHashMap<>(),experiments=new LinkedHashMap<>(),points=new LinkedHashMap<>(),visits=new LinkedHashMap<>(),energy=new LinkedHashMap<>(),bases=new LinkedHashMap<>();
    private final Map<UUID,Project> projects=new LinkedHashMap<>();
    public static final class Project {
        public final UUID id,creator,channel;public final ScientificProjectType type;public final int x,z,requirementsVersion;public final long started;
        public long completed;public String name="";public ListTag proofs=new ListTag();
        private Project(UUID id,UUID creator,UUID channel,ScientificProjectType type,int x,int z,long started,int requirementsVersion){this.id=id;this.creator=creator;this.channel=channel;this.type=type;this.x=x;this.z=z;this.started=started;this.requirementsVersion=requirementsVersion;}
        public boolean bound(){return completed>0;}
        public CompoundTag save(){var t=new CompoundTag();t.putUUID("id",id);t.putUUID("creator",creator);if(channel!=null)t.putUUID("channel",channel);t.putString("type",type.name());t.putInt("x",x);t.putInt("z",z);t.putLong("started",started);t.putLong("completed",completed);t.putString("name",name);t.put("proofs",proofs.copy());t.putInt("requirementsVersion",requirementsVersion);return t;}
    }
    public record Goal(String key,int value,int required,List<CompoundTag> sources){
        public boolean done(){return value>=required;}
        public CompoundTag save(){var t=new CompoundTag();t.putString("key",key);t.putInt("value",value);t.putInt("required",required);var refs=new ListTag();sources.stream().limit(16).forEach(s->refs.add(s.copy()));t.put("sources",refs);return t;}
    }
    public static ScientificData get(ServerLevel level){return level.getServer().overworld().getDataStorage().computeIfAbsent(new Factory<>(ScientificData::new,ScientificData::load),"earths_core_scientific_projects");}
    private static long now(ServerLevel level){return level.getServer().overworld().getGameTime();}
    private static String cell(ResourceLocation dimension,int x,int z){return dimension+":"+Math.floorDiv(x,128)+":"+Math.floorDiv(z,128);}
    private static boolean sameCell(CompoundTag source,Project p){return Math.floorDiv(source.getInt("x"),128)==Math.floorDiv(p.x,128)&&Math.floorDiv(source.getInt("z"),128)==Math.floorDiv(p.z,128);}
    private static UUID identity(String key){return UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));}
    private boolean insert(Map<String,CompoundTag> map,String key,CompoundTag record){if(map.containsKey(key))return true;if(map.size()>=MAX_RECORDS)return false;record.putString("recordKey",key);record.putUUID("recordId",identity(key));map.put(key,record);setDirty();return true;}
    private static CompoundTag origin(SampleProvenance.Origin o){var t=new CompoundTag();t.putString("rock",o.rock().name());t.putString("dimension",o.dimension().toString());t.putInt("x",o.x());t.putInt("z",o.z());t.putInt("depth",o.depth());t.putString("source",o.source());t.putInt("generationVersion",o.generationVersion());if(o.well()!=null)t.putUUID("well",o.well());return t;}
    private static boolean fieldOrigin(SampleProvenance.Origin o){return Set.of("borehole","autonomous_probe","geological_hammer","robot_sampler").contains(o.source())&&(!o.source().equals("borehole")&&!o.source().equals("autonomous_probe")||o.well()!=null);}
    private static boolean sourceLevel(ServerLevel laboratory,SampleProvenance.Origin o){var level=laboratory.getServer().getLevel(ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,o.dimension()));return level!=null&&GeologySavedData.get(level).generationVersion()==o.generationVersion();}
    public boolean analysis(ServerLevel laboratory,ItemStack report){
        var root=report.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();var tag=root.getCompound("earths_core_analysis");var value=SampleProvenance.origin(report);
        if(value.isEmpty()||!tag.contains("analyzedAt")||!tag.contains("laboratory")||ResourceLocation.tryParse(tag.getString("laboratoryDimension"))==null||!fieldOrigin(value.get())||!sourceLevel(laboratory,value.get()))return false;
        var o=value.get();var t=origin(o);t.putInt("deepCrustVersion",o.deepCrustVersion());if(o.source().equals("robot_sampler"))for(String key:List.of("y","robot","task"))if(tag.contains(key))t.put(key,tag.get(key).copy());t.putLong("time",now(laboratory));t.putLong("analyzedAt",tag.getLong("analyzedAt"));t.putLong("laboratory",tag.getLong("laboratory"));t.putString("laboratoryDimension",tag.getString("laboratoryDimension"));
        String key="analysis:"+cell(o.dimension(),o.x(),o.z())+":"+o.rock()+":"+o.source()+":"+o.well();var previous=analyses.get(key);t.putInt("minDepth",previous==null?o.depth():Math.min(o.depth(),previous.getInt("minDepth")));
        if(previous==null&&analyses.size()>=MAX_RECORDS)return false;
        // Capture this actual report before a later same-rock sample replaces the aggregate's exact point.
        // Exact storage is independently bounded. New aggregates cannot masquerade as pre-ledger history when it fills.
        boolean exactStored=com.liulichaoxi.earthscore.logging.LocatedAnalysisData.get(laboratory).recordReport(laboratory,report);
        t.putBoolean("exactSourceAttempted",true);t.putBoolean("exactSourceStored",exactStored);
        if(previous==null){if(!insert(analyses,key,t))return false;}
        else if(o.depth()>previous.getInt("depth")){t.putString("recordKey",key);t.putUUID("recordId",identity(key));analyses.put(key,t);setDirty();}
        else if(t.getInt("minDepth")<previous.getInt("minDepth")){previous.putInt("minDepth",t.getInt("minDepth"));setDirty();}
        return true;
    }
    public void experiment(MachineBlockEntity laboratory,ResourceLocation recipe,List<ItemStack> inputs){
        for(var input:inputs){var sample=SampleProvenance.origin(input);if(sample.isEmpty()||!fieldOrigin(sample.get())||!sourceLevel(laboratory.serverLevel(),sample.get()))continue;
            var o=sample.get();var t=origin(o);t.putString("recipe",recipe.toString());t.putLong("laboratory",laboratory.getBlockPos().asLong());t.putString("laboratoryDimension",laboratory.serverLevel().dimension().location().toString());t.putInt("temperature",laboratory.labTemperature());t.putInt("pressure",laboratory.labPressure());t.putLong("time",now(laboratory.serverLevel()));
            insert(experiments,"experiment:"+recipe+":"+o.dimension()+":"+o.x()+":"+o.z()+":"+o.rock()+":"+o.well(),t);
        }
    }
    public void receive(ServerLevel level,UUID channel,DeepObservation observation){
        receive(level,channel,observation,now(level));
    }
    public void receive(ServerLevel level,UUID channel,DeepObservation observation,long receivedAt){
        if(!TelemetryData.get(level).exists(channel)||!Set.of("autonomous_probe","deep_observatory","robot_sampler").contains(observation.source()))return;
        var t=observation.save();t.putUUID("channel",channel);t.putInt("x",observation.pos().getX());t.putInt("z",observation.pos().getZ());t.putLong("receivedAt",receivedAt);
        String key="point:"+channel+":"+cell(observation.dimension(),observation.pos().getX(),observation.pos().getZ())+":"+observation.rock();var previous=points.get(key);
        if(previous==null)insert(points,key,t);else if(t.getInt("depth")>previous.getInt("depth")||t.getInt("depth")==previous.getInt("depth")&&t.getInt("integrity")>previous.getInt("integrity")){t.putString("recordKey",key);t.putUUID("recordId",identity(key));points.put(key,t);setDirty();}
    }
    public void base(ServerLevel level,UUID channel,UUID node,CompoundTag record){if(!TelemetryData.get(level).exists(channel)||record.getInt("stable")<60||record.getLong("residents")<20||record.getInt("pressure")!=100||record.getInt("integrity")<50||!record.contains("receivedAt")||ResourceLocation.tryParse(record.getString("dimension"))==null)return;var t=record.copy();var p=BlockPos.of(record.getLong("pos"));t.putInt("x",p.getX());t.putInt("z",p.getZ());t.putUUID("channel",channel);t.putUUID("node",node);insert(bases,"base:"+channel+":"+node,t);}
    private CompoundTag energyCell(ServerLevel level,BlockPos pos){var key="energy:"+cell(level.dimension().location(),pos.getX(),pos.getZ());var t=energy.get(key);if(t==null){t=new CompoundTag();t.putString("dimension",level.dimension().location().toString());t.putInt("x",pos.getX());t.putInt("z",pos.getZ());t.putLong("firstAt",now(level));if(!insert(energy,key,t))return new CompoundTag();}t.putLong("lastAt",now(level));return t;}
    private static void add(CompoundTag t,String key,long amount){if(amount>0)t.putLong(key,Math.min(1_000_000_000_000L,t.getLong(key)+amount));}
    public void production(MachineBlockEntity well,int volume){if(volume<=0)return;var t=energyCell(well.serverLevel(),well.getBlockPos());add(t,"producedWater",volume);t.putUUID("well",well.well().id);var list=t.getList("wells",Tag.TAG_COMPOUND);if(list.size()<32&&list.stream().noneMatch(v->((CompoundTag)v).hasUUID("well")&&((CompoundTag)v).getUUID("well").equals(well.well().id))){var entry=new CompoundTag();entry.putUUID("well",well.well().id);list.add(entry);t.put("wells",list);}setDirty();}
    public void plant(MachineBlockEntity host,int processed,int electrical){if(processed<=0)return;var t=energyCell(host.serverLevel(),host.getBlockPos());switch(host.kind()){case HEAT_EXCHANGER->add(t,"exchangedWater",processed);case STEAM_TURBINE->add(t,"electrical",electrical);case COOLING_TOWER->add(t,"condensedWater",processed);default->{return;}}setDirty();}
    public void visit(ServerPlayer player,int depth){
        var layer=DeepLayer.at(player.serverLevel().dimension());if(layer==null||layer==DeepLayer.SURFACE||player.isCreative()||player.isSpectator()||!player.isAlive())return;
        var pos=player.blockPosition();var key="visit:"+cell(player.serverLevel().dimension().location(),pos.getX(),pos.getZ());var old=visits.get(key);if(old!=null&&old.getInt("depth")>=depth)return;
        var t=new CompoundTag();t.putString("dimension",player.serverLevel().dimension().location().toString());t.putInt("x",pos.getX());t.putInt("z",pos.getZ());t.putLong("pos",pos.asLong());t.putInt("depth",depth);t.putInt("layer",layer.savedId());t.putUUID("player",player.getUUID());t.putLong("time",now(player.serverLevel()));
        if(old==null)insert(visits,key,t);else{t.putString("recordKey",key);t.putUUID("recordId",identity(key));visits.put(key,t);setDirty();}
    }
    public Optional<Project> project(UUID id){return Optional.ofNullable(projects.get(id));}
    public Optional<Project> existing(ScientificProjectType type,int x,int z,UUID channel){return projects.values().stream().filter(p->p.type==type&&Math.floorDiv(p.x,128)==Math.floorDiv(x,128)&&Math.floorDiv(p.z,128)==Math.floorDiv(z,128)&&Objects.equals(p.channel,channel)).findFirst();}
    public Optional<Project> create(ScientificProjectType type,int x,int z,UUID creator,UUID channel,long time){var old=existing(type,x,z,channel);if(old.isPresent())return old;if(projects.size()>=MAX_PROJECTS||type.channelRequired()&&channel==null)return Optional.empty();var p=new Project(UUID.randomUUID(),creator,channel,type,x,z,time,type.initialRequirementsVersion());projects.put(p.id,p);setDirty();return Optional.of(p);}
    public List<Project> visible(ServerPlayer player,BlockPos near){var telemetry=TelemetryData.get(player.serverLevel());return projects.values().stream().filter(p->p.channel==null||telemetry.permitted(p.channel,player.getUUID())).filter(p->Math.abs((long)p.x-near.getX())<=32768&&Math.abs((long)p.z-near.getZ())<=32768).sorted(Comparator.comparingLong((Project p)->p.started).reversed().thenComparing(p->p.id)).limit(64).toList();}
    public void rename(Project project,String text){project.name=text.replaceAll("[\\p{Cntrl}]","").strip();if(project.name.length()>48)project.name=project.name.substring(0,48);setDirty();}
    public boolean complete(Project project,List<Goal> goals,long time){if(project.bound()||!ScientificProjects.validCompletion(project,goals))return false;project.completed=Math.max(1,time);project.proofs=new ListTag();goals.forEach(g->project.proofs.add(g.save()));setDirty();return true;}
    private static List<CompoundTag> records(Map<String,CompoundTag> map,Predicate<CompoundTag> predicate){return map.values().stream().filter(predicate).map(CompoundTag::copy).toList();}
    public List<CompoundTag> analyses(Project project){return records(analyses,t->project.type==ScientificProjectType.EARTH_ARCHIVE||sameCell(t,project));}
    public List<CompoundTag> experiments(Project project){return records(experiments,t->sameCell(t,project));}
    public List<CompoundTag> points(Project project){return records(points,t->Objects.equals(t.hasUUID("channel")?t.getUUID("channel"):null,project.channel)&&sameCell(t,project));}
    public List<CompoundTag> visits(Project project){return records(visits,t->project.type==ScientificProjectType.EARTH_ARCHIVE||sameCell(t,project));}
    public List<CompoundTag> energy(Project project){return records(energy,t->sameCell(t,project)&&t.getString("dimension").equals(Level.OVERWORLD.location().toString()));}
    public List<CompoundTag> bases(Project project){return records(bases,t->t.hasUUID("channel")&&Objects.equals(t.getUUID("channel"),project.channel)&&sameCell(t,project));}
    public List<Project> completed(){return projects.values().stream().filter(Project::bound).toList();}
    public int analysisCount(){return analyses.size();}
    public List<CompoundTag> fieldAnalyses(){return records(analyses,t->true);}
    public CompoundTag snapshot(ServerPlayer player,BlockPos near,UUID selected){var t=new CompoundTag();t.putInt("createFee",MachineBlockEntity.powerCost(250));t.putInt("bindFee",MachineBlockEntity.powerCost(2000));t.putInt("importFee",MachineBlockEntity.powerCost(200));var rows=new ListTag();for(var p:visible(player,near)){var row=p.save();row.remove("proofs");if(Objects.equals(selected,p.id)){if(!p.bound()){var goals=new ListTag();ScientificProjects.assess(player.serverLevel(),p).forEach(g->goals.add(g.save()));row.put("goals",goals);}else row.put("goals",p.proofs.copy());}rows.add(row);}t.put("projects",rows);if(selected!=null)t.putUUID("selected",selected);return t;}
    @Override public CompoundTag save(CompoundTag t,HolderLookup.Provider lookup){for(var entry:Map.of("analyses",analyses,"experiments",experiments,"points",points,"visits",visits,"energy",energy,"bases",bases).entrySet()){var rows=new ListTag();entry.getValue().values().forEach(row->rows.add(row.copy()));t.put(entry.getKey(),rows);}var rows=new ListTag();projects.values().forEach(p->rows.add(p.save()));t.put("projects",rows);return t;}
    public static ScientificData load(CompoundTag t,HolderLookup.Provider lookup){var data=new ScientificData();
        for(var entry:Map.of("analyses",data.analyses,"experiments",data.experiments,"points",data.points,"visits",data.visits,"energy",data.energy,"bases",data.bases).entrySet())for(var value:t.getList(entry.getKey(),Tag.TAG_COMPOUND)){var row=(CompoundTag)value;String key=row.getString("recordKey");if(entry.getValue().size()>=MAX_RECORDS)break;if(!key.isBlank()&&key.length()<=256&&row.hasUUID("recordId")&&ResourceLocation.tryParse(row.getString("dimension"))!=null&&row.getInt("depth")>=0&&row.getInt("depth")<=EarthProfile.RADIUS)entry.getValue().putIfAbsent(key,row.copy());}
        for(var value:t.getList("projects",Tag.TAG_COMPOUND)){
            if(data.projects.size()>=MAX_PROJECTS)break;var row=(CompoundTag)value;
            try{
                if(!row.hasUUID("id")||!row.hasUUID("creator"))continue;var type=ScientificProjectType.valueOf(row.getString("type"));
                UUID channel=row.hasUUID("channel")?row.getUUID("channel"):null;if(type.channelRequired()&&channel==null)continue;
                // Missing means the original catalogue. Explicit future versions are retained, never relabelled V1.
                int version=row.contains("requirementsVersion")?row.getInt("requirementsVersion"):ScientificProjectType.ORIGINAL_REQUIREMENTS_VERSION;
                var p=new Project(row.getUUID("id"),row.getUUID("creator"),channel,type,row.getInt("x"),row.getInt("z"),Math.max(0,row.getLong("started")),version);
                p.name=row.getString("name").substring(0,Math.min(48,row.getString("name").length()));p.completed=Math.max(0,row.getLong("completed"));
                var proofs=row.getList("proofs",Tag.TAG_COMPOUND);if(proofs.size()<=16)p.proofs=proofs.copy();else p.completed=0;
                // Validate the stored document's shape only; acquired proofs are not reassessed against live evidence.
                if(p.bound()&&(proofs.isEmpty()||type.supportsRequirements(version)&&proofs.size()!=type.goalCount(version)||proofs.stream().anyMatch(v->{var g=(CompoundTag)v;return g.getString("key").isBlank()||g.getInt("required")<1||g.getInt("value")<g.getInt("required")||g.getList("sources",Tag.TAG_COMPOUND).isEmpty();})))p.completed=0;
                data.projects.putIfAbsent(p.id,p);
            }catch(IllegalArgumentException ignored){}
        }
        return data;
    }
}
