package com.liulichaoxi.earthscore.research;

import com.liulichaoxi.earthscore.drilling.*;
import com.liulichaoxi.earthscore.geology.GeologySavedData;
import com.liulichaoxi.earthscore.machine.*;
import com.liulichaoxi.earthscore.registry.ModContent;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import java.util.*;

/** Regional operating certificates use actual receipts, with well-linked analysis and frozen results. */
public final class EngineeringWorkProjects {
    private static ScientificData.Goal amount(String key,long value,int target,List<CompoundTag> sources){return new ScientificData.Goal(key,(int)Math.min(Integer.MAX_VALUE,Math.max(0,value)),target,sources);}
    private static List<CompoundTag> analyses(ServerLevel level,CompoundTag well,List<CompoundTag> acquired,boolean reservoir){
        if(!well.hasUUID("well"))return List.of();var entries=new LinkedHashMap<UUID,com.liulichaoxi.earthscore.logging.LocatedAnalysisData.Entry>();
        for(var entry:com.liulichaoxi.earthscore.logging.LocatedAnalysisData.get(level).forWell(level.dimension().location(),well.getUUID("well")))entries.put(entry.id(),entry);
        for(var aggregate:acquired)com.liulichaoxi.earthscore.logging.LocatedAnalysisData.historicalPoint(aggregate).ifPresent(e->entries.putIfAbsent(e.id(),e));
        return entries.values().stream().filter(e->e.supported()&&e.source().equals("borehole")&&well.getUUID("well").equals(e.well())&&e.dimension().equals(level.dimension().location())&&e.x()==well.getInt("x")&&e.z()==well.getInt("z")&&e.generationVersion()==well.getInt("generationVersion")&&e.deepCrustVersion()==well.getInt("deepCrustVersion")&&(reservoir?e.depth()>=well.getInt("top")&&e.depth()<=well.getInt("bottom"):e.depth()>=100)).map(com.liulichaoxi.earthscore.logging.LocatedAnalysisData.Entry::save).toList();
    }
    private static boolean completedWell(ServerLevel level,CompoundTag record){
        if(!record.hasUUID("well")||!record.contains("pos"))return false;var pos=BlockPos.of(record.getLong("pos"));if(!level.isLoaded(pos)||!(level.getBlockEntity(pos) instanceof MachineBlockEntity m)||!m.kind().wellhead())return false;
        var w=m.well();if(!w.id.equals(record.getUUID("well"))||w.mode!=WellMode.DRILL||w.active||w.status.failed()||w.integrity<80||w.depth<500||w.casingDepth<w.depth||w.drillPipeDepth<w.depth||CasingSafety.warning(w,m.column())!=null||!m.validRig())return false;
        double pressure=w.depth*.00981*w.mudWeight;if(pressure<m.column().porePressureAt(w.depth)||pressure>m.column().fracturePressureAt(w.depth))return false;
        for(var p:BlockPos.betweenClosed(pos.offset(-1,-1,-1),pos.offset(1,1,1)))if(level.isLoaded(p)&&level.getBlockState(p).is(ModContent.BOP.get()))return true;return false;
    }
    private static List<CompoundTag> completion(ServerLevel level,CompoundTag record){
        if(!completedWell(level,record))return List.of();var m=(MachineBlockEntity)level.getBlockEntity(BlockPos.of(record.getLong("pos")));var w=m.well();var snapshot=record.copy();snapshot.putInt("completionDepth",(int)w.depth);snapshot.putDouble("completionCasingDepth",w.casingDepth);snapshot.putInt("completionPipeDepth",w.drillPipeDepth);snapshot.putInt("completionIntegrity",(int)w.integrity);snapshot.putDouble("completionMudWeight",w.mudWeight);snapshot.putBoolean("completionRatingsPassed",true);snapshot.putBoolean("completionBop",true);snapshot.putBoolean("completionRig",true);snapshot.putLong("completionAt",level.getGameTime());var sections=new ListTag();w.sections.forEach(s->sections.add(s.save()));snapshot.put("completionSections",sections);return List.of(snapshot);
    }
    public static List<ScientificData.Goal> assess(ServerLevel level,ScientificData.Project project,List<CompoundTag> acquired){
        var data=EngineeringWorkData.get(level);var goals=new ArrayList<ScientificData.Goal>();
        if(project.type==ScientificProjectType.WELL_CONTROL){
            var candidates=data.records(project,"controlled_drilling");
            var record=candidates.stream().max(Comparator.comparingDouble(t->Math.min(500,t.getDouble("controlledMetres"))+Math.min(8,t.getLong("controlledCycles"))*10+(completedWell(level,t)?100:0)+(!analyses(level,t,acquired,false).isEmpty()?100:0))).orElse(new CompoundTag());var refs=record.isEmpty()?List.<CompoundTag>of():List.of(record);
            goals.add(amount("controlled_metres",(long)record.getDouble("controlledMetres"),500,refs));goals.add(amount("controlled_cycles",record.getLong("controlledCycles"),8,refs));var completed=completion(level,record);goals.add(amount("rated_control_completion",completed.size(),1,completed));var samples=analyses(level,record,acquired,false);goals.add(amount("control_analysis",samples.size(),1,samples));
        }else if(project.type==ScientificProjectType.HYDROCARBON_PROJECT){
            var production=data.records(project,"hydrocarbon_production");var record=production.stream().max(Comparator.comparingLong(t->Math.min(1000,t.getLong("producedMb"))+(!analyses(level,t,acquired,true).isEmpty()?1000:0))).orElse(new CompoundTag());var refs=record.isEmpty()?List.<CompoundTag>of():List.of(record);
            goals.add(amount("hydrocarbon_production",record.getLong("producedMb"),1000,refs));var separation=data.records(project,"hydrocarbon_separation");goals.add(amount("hydrocarbon_separation",separation.stream().mapToLong(t->t.getLong("feedMb")).sum(),1000,separation));var generation=data.records(project,"hydrocarbon_generation");goals.add(amount("hydrocarbon_generation",generation.stream().mapToLong(t->t.getLong("generatedFE")).sum(),12000,generation));var samples=analyses(level,record,acquired,true);goals.add(amount("hydrocarbon_analysis",samples.size(),1,samples));
        }
        return List.copyOf(goals);
    }
    private EngineeringWorkProjects(){}
}
