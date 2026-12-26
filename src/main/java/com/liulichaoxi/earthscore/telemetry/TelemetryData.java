package com.liulichaoxi.earthscore.telemetry;

import com.liulichaoxi.earthscore.machine.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.*;

/** Shared mission log and received observations; no raw generated terrain and no implicit chunk loading. */
public final class TelemetryData extends SavedData {
    public record Node(UUID id,UUID channel,ResourceLocation dimension,BlockPos pos,MachineKind kind){}
    private final Map<UUID,UUID> owners=new LinkedHashMap<>();
    private final Map<UUID,Set<UUID>> members=new HashMap<>();
    private final Map<UUID,Node> nodes=new LinkedHashMap<>();
    private final Map<UUID,ProbeMission> missions=new LinkedHashMap<>();
    private final Map<UUID,com.liulichaoxi.earthscore.logistics.CargoJob> cargoJobs=new LinkedHashMap<>();
    private long lastCargoTick=Long.MIN_VALUE;
    private final Map<UUID,LinkedHashMap<UUID,DeepObservation>> received=new HashMap<>();
    private final Map<UUID,Long> receiptTimes=new HashMap<>();
    private final Map<UUID,LinkedHashMap<UUID,CompoundTag>> habitats=new HashMap<>();
    public static TelemetryData get(ServerLevel level){return level.getServer().overworld().getDataStorage().computeIfAbsent(new Factory<>(TelemetryData::new,TelemetryData::load),"earths_core_telemetry");}
    public UUID createChannel(UUID owner){if(owners.size()>=1024)return null;UUID id=UUID.randomUUID();owners.put(id,owner);members.computeIfAbsent(id,k->new HashSet<>()).add(owner);setDirty();return id;}
    public boolean exists(UUID channel){return channel!=null&&owners.containsKey(channel);}
    public boolean permitted(UUID channel,UUID player){return exists(channel)&&members.getOrDefault(channel,Set.of()).contains(player);}
    /** A carried server-created linker token can be deliberately shared with another player. */
    public boolean grant(UUID channel,UUID player){if(!exists(channel))return false;var set=members.computeIfAbsent(channel,k->new HashSet<>());if(!set.contains(player)&&set.size()>=128)return false;if(set.add(player))setDirty();return true;}
    public boolean register(MachineBlockEntity device){var runtime=device.telemetry;if(!exists(runtime.channel)||!device.kind().telemetry())return false;var entry=new Node(runtime.node,runtime.channel,device.serverLevel().dimension().location(),device.getBlockPos().immutable(),device.kind());if(!nodes.containsKey(runtime.node)&&(nodes.size()>=4096||nodes(runtime.channel).size()>=128))return false;if(!entry.equals(nodes.get(runtime.node))){nodes.put(runtime.node,entry);setDirty();}return true;}
    public void removeNode(UUID id){if(nodes.remove(id)!=null)setDirty();}
    public Optional<Node> node(UUID id){return Optional.ofNullable(nodes.get(id));}
    public List<Node> nodes(UUID channel){return nodes.values().stream().filter(n->n.channel().equals(channel)).limit(128).toList();}
    public Optional<ProbeMission> mission(UUID id){return Optional.ofNullable(missions.get(id));}
    public List<ProbeMission> missions(UUID channel){return missions.values().stream().filter(m->m.channel.equals(channel)).toList();}
    public boolean addMission(ProbeMission mission){if(!exists(mission.channel)||missions.size()>=1024||missions(mission.channel).stream().filter(ProbeMission::running).count()>=16)return false;missions.put(mission.id,mission);setDirty();return true;}
    public boolean runningWell(UUID well){return missions.values().stream().anyMatch(m->m.well.equals(well)&&m.state!=ProbeMission.State.RETURNED);}
    public Optional<com.liulichaoxi.earthscore.logistics.CargoJob> cargoJob(UUID id){return Optional.ofNullable(cargoJobs.get(id));}
    public List<com.liulichaoxi.earthscore.logistics.CargoJob> cargoJobs(){return List.copyOf(cargoJobs.values());}
    public List<com.liulichaoxi.earthscore.logistics.CargoJob> cargoJobs(UUID channel){return cargoJobs.values().stream().filter(j->Objects.equals(j.channel,channel)).toList();}
    public boolean busyCargo(UUID node){return node!=null&&cargoJobs.values().stream().anyMatch(j->j.touches(node));}
    public boolean outgoingCargo(UUID node){return node!=null&&cargoJobs.values().stream().anyMatch(j->j.active()&&(j.sourceNode.equals(node)||j.refundNode.equals(node)));}
    public boolean addCargoJob(com.liulichaoxi.earthscore.logistics.CargoJob job){
        if(!exists(job.channel)||cargoJobs.containsKey(job.id)||outgoingCargo(job.sourceNode)||cargoJobs(job.channel).stream().filter(j->j.active()).count()>=16)return false;
        trimCargoHistory(1);if(cargoJobs.size()>=1024)return false;cargoJobs.put(job.id,job);setDirty();return true;
    }
    private void trimCargoHistory(int room){
        long complete=cargoJobs.values().stream().filter(com.liulichaoxi.earthscore.logistics.CargoJob::terminal).count();var iterator=cargoJobs.entrySet().iterator();
        while(iterator.hasNext()&&(complete>128||cargoJobs.size()+room>1024)){var entry=iterator.next();if(entry.getValue().terminal()){iterator.remove();complete--;setDirty();}}
    }
    public void tick(net.minecraft.server.MinecraftServer server){long now=server.overworld().getGameTime();if(now%20!=0)return;for(var mission:missions.values()){if(mission.running()){mission.tick(server,now);setDirty();}}if(lastCargoTick==now)return;lastCargoTick=now;for(var job:cargoJobs.values())if(job.active()){job.tick(server,now);setDirty();}trimCargoHistory(0);}
    public void receive(UUID channel,DeepObservation observation,long now){
        var map=received.computeIfAbsent(channel,k->new LinkedHashMap<>());if(map.containsKey(observation.id()))return;map.put(observation.id(),observation);receiptTimes.put(observation.id(),now);while(map.size()>128){UUID oldest=map.keySet().iterator().next();map.remove(oldest);receiptTimes.remove(oldest);}setDirty();
        var origin=net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,observation.dimension());
        // Evidence unlocks are attached to receipt, not to unseen virtual travel or raw generator queries.
        var level=net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();if(level!=null&&level.getLevel(origin)!=null){var geology=com.liulichaoxi.earthscore.geology.GeologySavedData.get(level.getLevel(origin));var progress=com.liulichaoxi.earthscore.research.DeepProgressData.get(level.overworld());progress.recordDepth(geology.column(level.getLevel(origin).getSeed(),observation.pos().getX(),observation.pos().getZ()),observation.depth());if(observation.depth()>=660000)geology.research("autonomous_deep_probe");if(observation.depth()>=2890000)geology.research("core_mantle_observations");if(observation.depth()>=5150000)geology.research("core_telemetry");}
        if(level!=null)com.liulichaoxi.earthscore.research.ScientificData.get(level.overworld()).receive(level.overworld(),channel,observation);
    }
    public List<DeepObservation> received(UUID channel){return List.copyOf(received.getOrDefault(channel,new LinkedHashMap<>()).values());}
    public OptionalLong receivedAt(UUID observation){return receiptTimes.containsKey(observation)?OptionalLong.of(receiptTimes.get(observation)):OptionalLong.empty();}
    public void receiveHabitat(UUID channel,UUID node,CompoundTag record,long now){
        if(!exists(channel))return;var map=habitats.computeIfAbsent(channel,k->new LinkedHashMap<>());var copy=record.copy();copy.putLong("receivedAt",now);map.remove(node);map.put(node,copy);while(map.size()>128)map.remove(map.keySet().iterator().next());setDirty();
        var currentServer=net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();if(currentServer!=null)com.liulichaoxi.earthscore.research.ScientificData.get(currentServer.overworld()).base(currentServer.overworld(),channel,node,copy);
        if(record.getInt("stable")>=60&&record.getLong("residents")>=20){var server=net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();if(server!=null)com.liulichaoxi.earthscore.geology.GeologySavedData.get(server.overworld()).research("habitat_maintenance");}
    }
    public List<CompoundTag> habitats(UUID channel){return habitats.getOrDefault(channel,new LinkedHashMap<>()).values().stream().map(CompoundTag::copy).toList();}
    public CompoundTag snapshot(UUID channel){var t=new CompoundTag();if(!exists(channel))return t;t.putString("channel",channel.toString().substring(0,8));var rows=new ListTag();var list=missions(channel);for(int i=Math.max(0,list.size()-16);i<list.size();i++)rows.add(list.get(i).received.copy());t.put("missions",rows);var samples=new ListTag();var observations=received(channel);for(int i=Math.max(0,observations.size()-16);i<observations.size();i++){var sample=observations.get(i).save();sample.putLong("receivedAt",receiptTimes.getOrDefault(observations.get(i).id(),0L));samples.add(sample);}t.put("observations",samples);var bases=new ListTag();var baseList=habitats(channel);for(int i=Math.max(0,baseList.size()-16);i<baseList.size();i++)bases.add(baseList.get(i));t.put("habitats",bases);return t;}
    @Override public CompoundTag save(CompoundTag t,HolderLookup.Provider lookup){
        var channels=new ListTag();owners.forEach((id,owner)->{var c=new CompoundTag();c.putUUID("id",id);c.putUUID("owner",owner);var list=new ListTag();members.getOrDefault(id,Set.of()).forEach(member->{var m=new CompoundTag();m.putUUID("player",member);list.add(m);});c.put("members",list);channels.add(c);});t.put("channels",channels);
        var devices=new ListTag();nodes.values().forEach(n->{var e=new CompoundTag();e.putUUID("id",n.id());e.putUUID("channel",n.channel());e.putString("dimension",n.dimension().toString());e.putLong("pos",n.pos().asLong());e.putString("kind",n.kind().name());devices.add(e);});t.put("nodes",devices);
        var tasks=new ListTag();missions.values().forEach(m->tasks.add(m.save(lookup)));t.put("missions",tasks);var samples=new ListTag();received.forEach((channel,map)->map.values().forEach(o->{var e=o.save();e.putUUID("channel",channel);e.putLong("receivedAt",receiptTimes.getOrDefault(o.id(),0L));samples.add(e);}));t.put("received",samples);
        var cargo=new ListTag();cargoJobs.values().forEach(job->cargo.add(job.save(lookup)));t.put("cargoJobs",cargo);
        var bases=new ListTag();habitats.forEach((channel,map)->map.forEach((node,record)->{var e=record.copy();e.putUUID("channel",channel);e.putUUID("node",node);bases.add(e);}));t.put("habitats",bases);return t;
    }
    public static TelemetryData load(CompoundTag t,HolderLookup.Provider lookup){var d=new TelemetryData();
        for(var value:t.getList("channels",Tag.TAG_COMPOUND)){var c=(CompoundTag)value;if(d.owners.size()>=1024)break;if(!c.hasUUID("id")||!c.hasUUID("owner"))continue;var id=c.getUUID("id");var owner=c.getUUID("owner");d.owners.put(id,owner);var set=d.members.computeIfAbsent(id,k->new HashSet<>());set.add(owner);for(var member:c.getList("members",Tag.TAG_COMPOUND)){var m=(CompoundTag)member;if(m.hasUUID("player")&&set.size()<128)set.add(m.getUUID("player"));}}
        for(var value:t.getList("nodes",Tag.TAG_COMPOUND)){if(d.nodes.size()>=4096)break;var n=(CompoundTag)value;try{var dim=ResourceLocation.tryParse(n.getString("dimension"));var kind=MachineKind.valueOf(n.getString("kind"));if(n.hasUUID("id")&&n.hasUUID("channel")&&d.exists(n.getUUID("channel"))&&dim!=null&&kind.telemetry())d.nodes.put(n.getUUID("id"),new Node(n.getUUID("id"),n.getUUID("channel"),dim,BlockPos.of(n.getLong("pos")),kind));}catch(IllegalArgumentException ignored){}}
        for(var value:t.getList("missions",Tag.TAG_COMPOUND)){if(d.missions.size()>=1024)break;ProbeMission.load((CompoundTag)value,lookup).filter(m->d.exists(m.channel)).ifPresent(m->d.missions.put(m.id,m));}
        for(var value:t.getList("received",Tag.TAG_COMPOUND)){var e=(CompoundTag)value;if(!e.hasUUID("channel")||!d.exists(e.getUUID("channel")))continue;DeepObservation.load(e).ifPresent(o->{var map=d.received.computeIfAbsent(e.getUUID("channel"),k->new LinkedHashMap<>());if(map.size()<128){map.put(o.id(),o);d.receiptTimes.put(o.id(),e.getLong("receivedAt"));}});}
        // Load in-flight custody before disposable completed history, preserving every normal-save payload.
        var history=new ArrayList<com.liulichaoxi.earthscore.logistics.CargoJob>();for(var value:t.getList("cargoJobs",Tag.TAG_COMPOUND))com.liulichaoxi.earthscore.logistics.CargoJob.load((CompoundTag)value,lookup).ifPresent(job->{if(job.terminal())history.add(job);else if(d.cargoJobs.size()<1024)d.cargoJobs.putIfAbsent(job.id,job);});
        for(int i=Math.max(0,history.size()-128);i<history.size()&&d.cargoJobs.size()<1024;i++){var job=history.get(i);d.cargoJobs.putIfAbsent(job.id,job);}
        for(var value:t.getList("habitats",Tag.TAG_COMPOUND)){var e=(CompoundTag)value;if(!e.hasUUID("channel")||!e.hasUUID("node")||!d.exists(e.getUUID("channel"))||ResourceLocation.tryParse(e.getString("dimension"))==null||e.getInt("volume")<0||e.getInt("volume")>512||e.getInt("pressure")<0||e.getInt("pressure")>100||e.getInt("oxygen")<0||e.getInt("oxygen")>12000)continue;var map=d.habitats.computeIfAbsent(e.getUUID("channel"),k->new LinkedHashMap<>());if(map.size()<128)map.put(e.getUUID("node"),e.copy());}return d;
    }
}
