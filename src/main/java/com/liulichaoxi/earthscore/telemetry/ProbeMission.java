package com.liulichaoxi.earthscore.telemetry;

import com.liulichaoxi.earthscore.drilling.*;
import com.liulichaoxi.earthscore.geology.*;
import com.liulichaoxi.earthscore.survey.SampleProvenance;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.*;
import net.minecraft.resources.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import java.util.*;

/** Funded virtual travel through an already drilled well, independent of equipment chunk loading. No wall-clock offline gains. */
public final class ProbeMission {
    public enum State { ACTIVE,PAUSED_WELL,PAUSED_RATING,PAUSED_INTEGRITY,COMPLETE,CANCELLED,RETURNED }
    public final UUID id,channel,owner,well;
    public UUID sourceNode;
    public final ResourceLocation dimension;
    public final BlockPos wellPos;
    public final int target,duration,energyPerCycle,waterPerCycle,generationVersion,deepCrustVersion;
    public int elapsed,energyRemaining,waterRemaining,depth,samplesClaimed;
    public double integrity=100;
    public State state=State.ACTIVE;
    public ItemStack vehicle,shield;
    public long lastTick;
    public final List<DeepObservation> observations=new ArrayList<>();
    public CompoundTag received=new CompoundTag();
    public ProbeMission(UUID id,UUID channel,UUID owner,UUID well,UUID node,ResourceLocation dimension,BlockPos wellPos,int target,int duration,int energyPerCycle,int waterPerCycle,int version,ItemStack vehicle,ItemStack shield,long time){
        this(id,channel,owner,well,node,dimension,wellPos,target,duration,energyPerCycle,waterPerCycle,version,1,vehicle,shield,time);
    }
    /** The launch freezes both models; legacy callers explicitly keep the original deep crust. */
    public ProbeMission(UUID id,UUID channel,UUID owner,UUID well,UUID node,ResourceLocation dimension,BlockPos wellPos,int target,int duration,int energyPerCycle,int waterPerCycle,int version,int deepVersion,ItemStack vehicle,ItemStack shield,long time){
        if(version<1||deepVersion<1)throw new IllegalArgumentException("Invalid probe geology version");
        this.id=id;this.channel=channel;this.owner=owner;this.well=well;sourceNode=node;this.dimension=dimension;this.wellPos=wellPos.immutable();this.target=target;this.duration=duration;this.energyPerCycle=energyPerCycle;this.waterPerCycle=waterPerCycle;generationVersion=version;deepCrustVersion=deepVersion;this.vehicle=vehicle.copy();this.shield=shield.copy();energyRemaining=energyPerCycle*duration;waterRemaining=waterPerCycle*duration;lastTick=time;
    }
    private boolean supportedGeology(){return generationVersion==1&&deepCrustVersion==1||generationVersion==2&&(deepCrustVersion==1||deepCrustVersion==2);}
    public static int duration(int target){return 6+(int)Math.ceil(target/200000.0);}
    public boolean running(){return state==State.ACTIVE||state==State.PAUSED_WELL||state==State.PAUSED_RATING||state==State.PAUSED_INTEGRITY;}
    public void tick(MinecraftServer server,long now){
        if(!running()||now-lastTick<20)return;lastTick=now;
        var level=server.getLevel(ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,dimension));if(level==null){state=State.PAUSED_WELL;return;}
        if(!supportedGeology()){state=State.PAUSED_WELL;return;}
        var data=GeologySavedData.get(level);var existing=data.existingWell(wellPos.getX(),wellPos.getZ());
        if(existing.isEmpty()||!existing.get().id.equals(well)||existing.get().sealed||existing.get().status.failed()||existing.get().active||existing.get().depth<target||existing.get().casingDepth<target||existing.get().drillPipeDepth<target||data.generationVersion()!=generationVersion){state=State.PAUSED_WELL;return;}
        var column=GeologyGenerator.generate(level.getSeed(),wellPos.getX(),wellPos.getZ(),generationVersion,deepCrustVersion);var grade=CasingGrade.of(shield);
        if(grade==null||column.temperatureAt(target)>grade.temperature()||column.pressureAt(target)>grade.pressure()||CasingSafety.warning(existing.get(),column)!=null){state=State.PAUSED_RATING;return;}
        if(integrity<50){state=State.PAUSED_INTEGRITY;return;}
        if(energyRemaining<energyPerCycle||waterRemaining<waterPerCycle){state=State.CANCELLED;return;}
        state=State.ACTIVE;energyRemaining-=energyPerCycle;waterRemaining-=waterPerCycle;elapsed++;depth=Math.min(target,Math.max(0,elapsed-3)*200000);
        integrity=Math.max(0,integrity-Math.min(.65,column.cell().fracture()*.4+Math.max(0,column.temperatureAt(depth)-1800)*.00005+column.pressureAt(depth)*.000001));
        int wear=Math.clamp(1+(int)column.temperatureAt(depth)/1000,1,8);if(vehicle.isDamageableItem())vehicle.setDamageValue(Math.min(vehicle.getMaxDamage(),vehicle.getDamageValue()+wear));
        if(vehicle.isDamageableItem()&&vehicle.getDamageValue()>=vehicle.getMaxDamage()){integrity=0;state=State.PAUSED_INTEGRITY;return;}
        for(int point:waypoints(column))if(depth>=point&&observations.stream().noneMatch(o->o.depth()==point))observations.add(DeepObservation.measure(id,well,"autonomous_probe",dimension,wellPos,point,column.rockAt(point),column,(int)integrity,now,level.getSeed()));
        if(elapsed>=duration){depth=target;state=State.COMPLETE;}
    }
    private Set<Integer> waypoints(GeologicalColumn column){Set<Integer> points=new TreeSet<>();points.add(target);for(int d:new int[]{(int)column.province().mohoDepthMetres()+1000,420000,661000,2891000,5151000})if(d<=target)points.add(d);return points;}
    /** Recovery copies acquired provenance, even when the recovery equipment belongs to a newer world model. */
    public ItemStack sampleItem(ServerLevel recoveryLevel,int index){
        if(index<0||index>=observations.size())return ItemStack.EMPTY;var sample=observations.get(index);
        if(!id.equals(sample.mission())||!well.equals(sample.well()))return ItemStack.EMPTY;
        var core=SampleProvenance.core(sample.rock(),recoveryLevel,sample.pos(),sample.depth(),"autonomous_probe",well);
        var root=core.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();var origin=root.getCompound("earths_core_sample");
        origin.putString("dimension",sample.dimension().toString());origin.putInt("generationVersion",sample.generationVersion());origin.putInt("deepCrustVersion",sample.deepCrustVersion());core.set(DataComponents.CUSTOM_DATA,CustomData.of(root));return core;
    }
    public CompoundTag summary(){var t=new CompoundTag();t.putUUID("id",id);t.putUUID("well",well);t.putString("dimension",dimension.toString());t.putLong("wellPos",wellPos.asLong());t.putInt("target",target);t.putInt("depth",depth);t.putInt("elapsed",elapsed);t.putInt("duration",duration);t.putInt("integrity",(int)integrity);t.putInt("energyRemaining",energyRemaining);t.putInt("waterRemaining",waterRemaining);t.putInt("state",state.ordinal());t.putInt("samples",observations.size());t.putInt("generationVersion",generationVersion);t.putInt("deepCrustVersion",deepCrustVersion);return t;}
    public CompoundTag save(HolderLookup.Provider lookup){var t=summary();t.putUUID("channel",channel);t.putUUID("owner",owner);t.putUUID("sourceNode",sourceNode);t.putInt("energyPerCycle",energyPerCycle);t.putInt("waterPerCycle",waterPerCycle);t.putDouble("integrityExact",integrity);t.putLong("lastTick",lastTick);t.putInt("samplesClaimed",samplesClaimed);if(!vehicle.isEmpty())t.put("vehicle",vehicle.save(lookup));if(!shield.isEmpty())t.put("shield",shield.save(lookup));var list=new ListTag();observations.forEach(o->list.add(o.save()));t.put("observations",list);t.put("received",received);return t;}
    public static Optional<ProbeMission> load(CompoundTag t,HolderLookup.Provider lookup){try{
        var dim=ResourceLocation.tryParse(t.getString("dimension"));int target=t.getInt("target"),duration=t.getInt("duration"),cost=t.getInt("energyPerCycle"),water=t.getInt("waterPerCycle");if(dim==null||!t.hasUUID("id")||!t.hasUUID("channel")||!t.hasUUID("owner")||!t.hasUUID("well")||!t.hasUUID("sourceNode")||target<1||target>EarthProfile.RADIUS||duration<1||duration>64||cost<1||cost>2000||water<1||water>100)return Optional.empty();
        var m=new ProbeMission(t.getUUID("id"),t.getUUID("channel"),t.getUUID("owner"),t.getUUID("well"),t.getUUID("sourceNode"),dim,BlockPos.of(t.getLong("wellPos")),target,duration,cost,water,t.contains("generationVersion")?t.getInt("generationVersion"):1,t.contains("deepCrustVersion")?t.getInt("deepCrustVersion"):1,ItemStack.parseOptional(lookup,t.getCompound("vehicle")),ItemStack.parseOptional(lookup,t.getCompound("shield")),t.getLong("lastTick"));m.elapsed=Math.clamp(t.getInt("elapsed"),0,duration);m.depth=Math.clamp(t.getInt("depth"),0,target);m.energyRemaining=Math.clamp(t.getInt("energyRemaining"),0,cost*duration);m.waterRemaining=Math.clamp(t.getInt("waterRemaining"),0,water*duration);double integrity=t.contains("integrityExact")?t.getDouble("integrityExact"):t.getInt("integrity");m.integrity=Double.isFinite(integrity)?Math.clamp(integrity,0,100):0;m.state=State.values()[Math.clamp(t.getInt("state"),0,State.values().length-1)];for(var value:t.getList("observations",Tag.TAG_COMPOUND)){if(m.observations.size()>=12)break;DeepObservation.load((CompoundTag)value).filter(o->m.id.equals(o.mission())&&m.well.equals(o.well())).ifPresent(m.observations::add);}m.samplesClaimed=Math.clamp(t.getInt("samplesClaimed"),0,m.observations.size());m.received=t.getCompound("received").copy();return Optional.of(m);
    }catch(IllegalArgumentException ignored){return Optional.empty();}}
}
