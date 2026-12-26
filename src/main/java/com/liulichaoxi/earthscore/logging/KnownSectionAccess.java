package com.liulichaoxi.earthscore.logging;

import com.liulichaoxi.earthscore.geology.GeologySavedData;
import com.liulichaoxi.earthscore.machine.MachineKind;
import com.liulichaoxi.earthscore.menu.EngineeringMenu;
import com.liulichaoxi.earthscore.research.ScientificData;
import com.liulichaoxi.earthscore.survey.SurveyEvidence;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Authenticated bounded access to saved evidence. No column, seed, Moho or resource generator is consulted. */
public final class KnownSectionAccess {
    public static final int MAX_DISTANCE=8192,REQUEST_INTERVAL=20,MAX_RESPONSE_BYTES=256*1024;
    public enum Status { OK,INVALID_MENU,UNAUTHORIZED,INVALID_SELECTION,OUT_OF_RANGE,RATE_LIMITED,CAPACITY_EXCEEDED }
    public record Result(Status status,Snapshot snapshot){}
    public record Candidate(UUID id,int x,int z,String name,int drilledDepth,boolean hasLog){
        private CompoundTag save(){var t=new CompoundTag();t.putUUID("id",id);t.putUUID("well",id);t.putInt("x",x);t.putInt("z",z);
            t.putLong("pos",BlockPos.asLong(x,0,z));t.putBoolean("positionIsColumnOnly",true);t.putString("name",name);t.putInt("drilledDepth",drilledDepth);t.putBoolean("hasLog",hasLog);return t;}
    }
    public record CandidateResult(Status status,List<Candidate> candidates){
        public CandidateResult{candidates=List.copyOf(candidates);}
        public CompoundTag save(){var t=new CompoundTag();t.putInt("status",status.ordinal());var rows=new ListTag();candidates.forEach(c->rows.add(c.save()));t.put("candidates",rows);t.putInt("candidateLimit",64);t.putBoolean("nearestSavedWellsOnly",true);return t;}
    }
    public record Snapshot(KnownSectionBuilder.Section section,CompoundTag sources){
        public Snapshot{sources=sources.copy();}
        @Override public CompoundTag sources(){return sources.copy();}
        public CompoundTag save(){var t=new CompoundTag();t.put("section",section.save());t.put("sources",sources.copy());return t;}
    }
    private record Gate(UUID actor,long time){}
    private record Context(Status status,EngineeringMenu menu){}
    private static final Map<EngineeringMenu,Gate> LAST_REQUEST=new WeakHashMap<>();
    private KnownSectionAccess(){}

    public static CandidateResult candidates(ServerPlayer actor,int menuId){
        var context=context(actor,menuId);if(context.status!=Status.OK)return new CandidateResult(context.status,List.of());
        var menu=context.menu;if(!gate(actor,menu))return new CandidateResult(Status.RATE_LIMITED,List.of());
        var data=menu.machine.data();var p=menu.machine.getBlockPos();var logs=WellLogSavedData.get(actor.serverLevel());var result=new ArrayList<Candidate>();
        for(var entry:data.nearbyWells(p.getX(),p.getZ())){
            if(!inRange(p,entry.x(),entry.z())||!inBorder(actor,entry.x(),entry.z())||!validDepth(entry.well().depth))continue;
            result.add(new Candidate(entry.well().id,entry.x(),entry.z(),entry.well().projectName,(int)entry.well().depth,
                logs.forWell(entry.well().id).stream().flatMap(r->r.points().stream()).anyMatch(point->point.dimension().equals(actor.serverLevel().dimension().location())
                    &&point.wellPos().getX()==entry.x()&&point.wellPos().getZ()==entry.z()&&point.depth()<=entry.well().depth)));
        }
        return new CandidateResult(Status.OK,result);
    }

    public static Result request(ServerPlayer actor,int menuId,UUID left,UUID right,int maxDepth){
        var context=context(actor,menuId);if(context.status!=Status.OK)return new Result(context.status,null);
        var menu=context.menu;if(!gate(actor,menu))return new Result(Status.RATE_LIMITED,null);
        if(left==null||right==null||left.equals(right)||maxDepth<5000||maxDepth>WellLogPoint.MAX_DEPTH)return new Result(Status.INVALID_SELECTION,null);
        var data=menu.machine.data();var at=menu.machine.getBlockPos();var entries=data.nearbyWells(at.getX(),at.getZ());
        var first=entries.stream().filter(e->e.well().id.equals(left)).findFirst();var second=entries.stream().filter(e->e.well().id.equals(right)).findFirst();
        if(first.isEmpty()||second.isEmpty())return new Result(Status.INVALID_SELECTION,null);
        var a=first.get();var b=second.get();
        if(!inRange(at,a.x(),a.z())||!inRange(at,b.x(),b.z())||!inRange(new BlockPos(a.x(),0,a.z()),b.x(),b.z())
                ||!inBorder(actor,a.x(),a.z())||!inBorder(actor,b.x(),b.z()))return new Result(Status.OUT_OF_RANGE,null);
        if(!validDepth(a.well().depth)||!validDepth(b.well().depth))return new Result(Status.INVALID_SELECTION,null);
        try{
            var metadata=new CompoundTag();metadata.putBoolean("remoteObservationsIncluded",false);metadata.putBoolean("remoteExcluded",true);
            metadata.putString("remotePolicy","not_included_in_first_crust_section");metadata.putBoolean("truncated",false);
            var exact=LocatedAnalysisData.get(actor.serverLevel());metadata.putBoolean("exactCapacityReached",exact.atCapacity());
            var legacy=ScientificData.get(actor.serverLevel()).fieldAnalyses();var sourceRows=new ListTag();
            var logs=WellLogSavedData.get(actor.serverLevel());var conflicts=new HashMap<UUID,Set<Integer>>();
            var leftWell=well(actor,a,maxDepth,logs,exact,legacy,sourceRows,conflicts);var rightWell=well(actor,b,maxDepth,logs,exact,legacy,sourceRows,conflicts);
            var surveys=surveys(data,a,b,maxDepth,sourceRows);
            metadata.put("records",sourceRows);metadata.putInt("legacySampleCount",countKind(sourceRows,"historical_aggregate_point"));
            metadata.putInt("exactSampleCount",countKind(sourceRows,"located_analysis"));metadata.putInt("wellLogPointCount",leftWell.points().size()+rightWell.points().size());
            var section=KnownSectionBuilder.build(leftWell,rightWell,maxDepth,surveys);
            metadata.put("jointInterpretation",KnownSectionInterpretation.build(section,conflicts).save());
            var snapshot=new Snapshot(section,metadata);
            if(encodedSize(snapshot.save())>MAX_RESPONSE_BYTES)return new Result(Status.CAPACITY_EXCEEDED,null);
            return new Result(Status.OK,snapshot);
        }catch(Capacity failure){return new Result(Status.CAPACITY_EXCEEDED,null);}
        catch(IllegalArgumentException failure){return new Result(Status.INVALID_SELECTION,null);}
    }

    private static Context context(ServerPlayer actor,int menuId){
        if(actor==null||!(actor.containerMenu instanceof EngineeringMenu menu)||menu.containerId!=menuId
                ||menu.viewer!=actor||!(menu.kind()==MachineKind.GEOLOGICAL_TERMINAL||menu.kind()==MachineKind.ENGINEERING_CONSOLE)
                ||!actor.serverLevel().dimension().equals(Level.OVERWORLD)||menu.machine.getLevel()!=actor.serverLevel()
                ||!actor.serverLevel().getServer().isSameThread()||!menu.stillValid(actor))return new Context(Status.INVALID_MENU,null);
        if(actor.isSpectator()||!actor.isAlive())return new Context(Status.UNAUTHORIZED,null);
        if(!actor.serverLevel().getWorldBorder().isWithinBounds(menu.machine.getBlockPos()))return new Context(Status.OUT_OF_RANGE,null);
        return new Context(Status.OK,menu);
    }
    private static boolean gate(ServerPlayer actor,EngineeringMenu menu){
        long now=actor.serverLevel().getGameTime();var previous=LAST_REQUEST.get(menu);
        if(previous!=null&&previous.actor.equals(actor.getUUID())&&now>=previous.time&&now-previous.time<REQUEST_INTERVAL)return false;
        LAST_REQUEST.put(menu,new Gate(actor.getUUID(),now));return true;
    }
    private static boolean validDepth(double depth){return Double.isFinite(depth)&&depth>0&&depth<=6_371_000;}
    private static boolean inRange(BlockPos from,int x,int z){
        long dx=(long)from.getX()-x,dz=(long)from.getZ()-z;
        return Math.abs(dx)<=MAX_DISTANCE&&Math.abs(dz)<=MAX_DISTANCE&&dx*dx+dz*dz<=(long)MAX_DISTANCE*MAX_DISTANCE;
    }
    private static boolean inBorder(ServerPlayer actor,int x,int z){return actor.serverLevel().getWorldBorder().isWithinBounds(new BlockPos(x,0,z));}

    private static KnownSectionBuilder.Well well(ServerPlayer actor,GeologySavedData.WellEntry entry,int maxDepth,
            WellLogSavedData logs,LocatedAnalysisData exact,List<CompoundTag> legacy,ListTag sourceRows,Map<UUID,Set<Integer>> conflicts){
        var dimension=actor.serverLevel().dimension().location();var id=entry.well().id;int depth=(int)entry.well().depth;
        var points=new LinkedHashMap<UUID,WellLogPoint>();
        for(var run:logs.forWell(id))for(var point:run.points()){
            if(point.dimension().equals(dimension)&&point.wellPos().getX()==entry.x()&&point.wellPos().getZ()==entry.z()
                    &&point.depth()<=Math.min(depth,maxDepth)){var old=points.put(point.id(),point);
                if(old!=null&&!KnownSectionInterpretation.sameMeasurement(old,point))conflicts.computeIfAbsent(id,k->new HashSet<>()).add(point.depth());
                if(points.size()>WellLogRun.MAX_POINTS)throw new Capacity();}
        }
        var pos=points.isEmpty()?new BlockPos(entry.x(),0,entry.z()):points.values().iterator().next().wellPos();
        if(points.values().stream().anyMatch(p->!p.wellPos().equals(pos)))throw new IllegalArgumentException("Historical source positions differ");
        for(var point:points.values()){
            var row=new CompoundTag();row.putUUID("id",point.id());row.putString("kind","well_log");row.putUUID("run",point.run());row.putUUID("well",id);
            row.putInt("generationVersion",point.generationVersion());row.putInt("deepCrustVersion",point.deepCrustVersion());row.putInt("measurementVersion",point.measurementVersion());row.putLong("time",point.time());sourceRows.add(row);
        }
        var samples=new LinkedHashMap<UUID,KnownSectionBuilder.Sample>();int unsupported=0;
        for(var value:exact.forWell(dimension,id)){
            if(value.x()!=entry.x()||value.z()!=entry.z()||value.depth()>Math.min(depth,maxDepth))continue;
            if(!value.supported()){unsupported++;continue;}
            samples.putIfAbsent(value.id(),value.sample());if(samples.size()>KnownSectionBuilder.MAX_SAMPLES)throw new Capacity();
            var row=value.save();row.putString("kind","located_analysis");row.putBoolean("historicalAggregate",false);sourceRows.add(row);
        }
        for(var aggregate:legacy){
            var candidate=LocatedAnalysisData.historicalPoint(aggregate);if(candidate.isEmpty())continue;var value=candidate.get();
            if(!Objects.equals(value.well(),id)||!value.dimension().equals(dimension)||value.x()!=entry.x()||value.z()!=entry.z()
                    ||value.depth()>Math.min(depth,maxDepth)||samples.containsKey(value.id()))continue;
            if(!value.supported()){unsupported++;continue;}
            samples.put(value.id(),value.sample());if(samples.size()>KnownSectionBuilder.MAX_SAMPLES)throw new Capacity();
            var row=value.save();row.putString("kind","historical_aggregate_point");row.putBoolean("historicalAggregate",true);
            row.putUUID("aggregateId",aggregate.getUUID("recordId"));row.putBoolean("notAContinuousDepthRange",true);sourceRows.add(row);
        }
        if(samples.size()>KnownSectionBuilder.MAX_SAMPLES)throw new Capacity();
        var identity=new CompoundTag();identity.putUUID("id",id);identity.putString("kind","well_identity");identity.putBoolean("positionIsColumnOnly",points.isEmpty());identity.putInt("unsupportedSourceCount",unsupported);sourceRows.add(identity);
        return new KnownSectionBuilder.Well(id,dimension,pos,entry.well().projectName,depth,List.copyOf(points.values()),List.copyOf(samples.values()));
    }
    private static List<KnownSectionBuilder.Survey> surveys(GeologySavedData data,GeologySavedData.WellEntry left,
            GeologySavedData.WellEntry right,int maxDepth,ListTag sourceRows){
        var result=new LinkedHashMap<UUID,KnownSectionBuilder.Survey>();
        var readings=new ArrayList<SurveyEvidence>();readings.addAll(data.evidence(left.x(),left.z()));readings.addAll(data.evidence(right.x(),right.z()));
        for(var reading:readings){
            int limit=reading.method().sensitivityDepth(reading.profile()),top=reading.minDepth(),bottom=Math.min(reading.maxDepth(),limit);
            if(top<0||top>bottom||top>maxDepth||reading.time()<0)continue;
            var tag=reading.save();int generation=tag.getInt("generationVersion"),deep=tag.contains("deepCrustVersion")?tag.getInt("deepCrustVersion"):1;
            if(generation<1||generation>2||deep<1||deep>2||generation==1&&deep!=1)continue;
            UUID id=UUID.nameUUIDFromBytes(("earths_core:section_survey/"+reading.id()+"/"+reading.method()+"/"+reading.profile()+"/"+reading.cellX()+"/"+reading.cellZ()).getBytes(StandardCharsets.UTF_8));
            if(result.containsKey(id))continue;
            var survey=new KnownSectionBuilder.Survey(id,reading.method().id(),reading.minX(),reading.maxX(),reading.minZ(),reading.maxZ(),
                top,bottom,reading.estimate(),reading.uncertainty(),reading.confidence(),reading.time());
            if(!survey.covers(new BlockPos(left.x(),0,left.z()))&&!survey.covers(new BlockPos(right.x(),0,right.z())))continue;
            result.put(id,survey);tag.putUUID("acquisitionId",reading.id());tag.putUUID("id",id);tag.putString("kind","surface_survey");tag.putInt("deepCrustVersion",deep);
            tag.putInt("effectiveMinDepth",top);tag.putInt("effectiveMaxDepth",bottom);tag.putBoolean("correlatedAcquisitionFamily",true);sourceRows.add(tag);
        }
        if(result.size()>KnownSectionBuilder.MAX_SURVEYS)throw new Capacity();return List.copyOf(result.values());
    }
    private static int countKind(ListTag records,String kind){return (int)records.stream().filter(v->((CompoundTag)v).getString("kind").equals(kind)).count();}
    private static int encodedSize(CompoundTag tag){
        try{var bytes=new java.io.ByteArrayOutputStream();net.minecraft.nbt.NbtIo.write(tag,new java.io.DataOutputStream(bytes));return bytes.size();}
        catch(java.io.IOException failure){throw new IllegalArgumentException("Cannot encode bounded known section",failure);}
    }
    private static final class Capacity extends RuntimeException{}
}
