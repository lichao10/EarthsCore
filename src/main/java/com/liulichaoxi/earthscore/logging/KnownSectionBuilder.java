package com.liulichaoxi.earthscore.logging;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import java.util.*;

/** Interprets acquired snapshots only. This API has no world, seed, column or reservoir query. */
public final class KnownSectionBuilder {
    public static final int SCHEMA=1,MAX_SAMPLES=64,MAX_SURVEYS=64,MAX_CURVE_GAP=2000,MAX_SAMPLE_GAP=5000;
    public record Sample(UUID id,UUID well,ResourceLocation dimension,int depth,String rock,int generationVersion,int deepCrustVersion,long time){
        public Sample{
            Objects.requireNonNull(id);Objects.requireNonNull(well);Objects.requireNonNull(dimension);
            if(depth<0||depth>60000||rock==null||!rock.matches("[a-z_]{1,48}")||time<0||!versions(generationVersion,deepCrustVersion))
                throw new IllegalArgumentException("Invalid located sample constraint");
        }
    }
    /** A previously acquired method's footprint and sensitivity, never an extension to the whole plot depth. */
    public record Survey(UUID id,String method,int minX,int maxX,int minZ,int maxZ,int minDepth,int maxDepth,int estimate,int error,int confidence,long time){
        public Survey{
            Objects.requireNonNull(id);
            if(method==null||!method.matches("[a-z_]{1,48}")||minX>maxX||minZ>maxZ||(long)maxX-minX>1024||(long)maxZ-minZ>1024
                    ||minDepth<0||maxDepth<minDepth||maxDepth>60000||error<1||confidence<0||confidence>100||time<0)
                throw new IllegalArgumentException("Invalid acquired survey constraint");
        }
        public boolean covers(BlockPos pos){return pos.getX()>=minX&&pos.getX()<=maxX&&pos.getZ()>=minZ&&pos.getZ()<=maxZ;}
    }
    public record Well(UUID id,ResourceLocation dimension,BlockPos pos,String name,int drilledDepth,List<WellLogPoint> points,List<Sample> samples){
        public Well{
            Objects.requireNonNull(id);Objects.requireNonNull(dimension);pos=Objects.requireNonNull(pos).immutable();
            if(name==null||name.length()>80||drilledDepth<0||drilledDepth>6371000||points.size()>WellLogRun.MAX_POINTS||samples.size()>MAX_SAMPLES)
                throw new IllegalArgumentException("Invalid bounded known well snapshot");
            points=List.copyOf(points);samples=List.copyOf(samples);
            final var sourcePos=pos;
            if(points.stream().anyMatch(p->!p.well().equals(id)||!p.dimension().equals(dimension)||!p.wellPos().equals(sourcePos)||p.depth()>drilledDepth)
                    ||samples.stream().anyMatch(s->!s.well().equals(id)||!s.dimension().equals(dimension)||s.depth()>drilledDepth))
                throw new IllegalArgumentException("Evidence belongs to another well or an undrilled interval");
        }
    }
    public record Curve(UUID first,UUID second,int fromDepth,int toDepth,boolean interpolation){}
    public record Contact(UUID shallower,UUID deeper,String fromRock,String toRock,int minDepth,int maxDepth,int generationVersion,int deepCrustVersion){}
    public record Correlation(Contact left,Contact right,int extraDepthUncertainty,boolean inferred){}
    public record Section(Well left,Well right,int maxDepth,List<Curve> leftCurves,List<Curve> rightCurves,
            List<Contact> leftContacts,List<Contact> rightContacts,List<Correlation> correlations,List<Survey> surveys){
        public Section{
            leftCurves=List.copyOf(leftCurves);rightCurves=List.copyOf(rightCurves);leftContacts=List.copyOf(leftContacts);
            rightContacts=List.copyOf(rightContacts);correlations=List.copyOf(correlations);surveys=List.copyOf(surveys);
        }
        /** Background is unknown; only named source constraints and explicitly inferred connections are encoded. */
        public CompoundTag save(){
            var t=new CompoundTag();t.putInt("schemaVersion",SCHEMA);t.putInt("maxDepth",maxDepth);t.putBoolean("unconstrainedBackgroundUnknown",true);
            t.put("left",wellTag(left));t.put("right",wellTag(right));t.put("leftCurves",curveTags(leftCurves));t.put("rightCurves",curveTags(rightCurves));
            t.put("leftContacts",contactTags(leftContacts));t.put("rightContacts",contactTags(rightContacts));
            var links=new ListTag();for(var link:correlations){var row=new CompoundTag();row.put("left",contactTag(link.left));row.put("right",contactTag(link.right));row.putInt("extraDepthUncertainty",link.extraDepthUncertainty);row.putBoolean("inferred",true);links.add(row);}t.put("correlations",links);
            var evidence=new ListTag();for(var s:surveys){var row=new CompoundTag();row.putUUID("id",s.id);row.putString("method",s.method);row.putInt("minX",s.minX);row.putInt("maxX",s.maxX);row.putInt("minZ",s.minZ);row.putInt("maxZ",s.maxZ);row.putInt("minDepth",s.minDepth);row.putInt("maxDepth",s.maxDepth);row.putInt("estimate",s.estimate);row.putInt("error",s.error);row.putInt("confidence",s.confidence);row.putLong("time",s.time);evidence.add(row);}t.put("surveys",evidence);return t;
        }
    }
    private KnownSectionBuilder(){}
    private static boolean versions(int generation,int deep){return generation>=1&&generation<=2&&deep>=1&&deep<=2&&(generation!=1||deep==1);}
    public static Section build(Well left,Well right,int maxDepth,List<Survey> authorizedSurveySnapshots){
        if(left.id.equals(right.id)||!left.dimension.equals(right.dimension)||maxDepth<5000||maxDepth>60000||authorizedSurveySnapshots.size()>MAX_SURVEYS)
            throw new IllegalArgumentException("Invalid two-well section selection");
        long dx=(long)left.pos.getX()-right.pos.getX(),dz=(long)left.pos.getZ()-right.pos.getZ();
        if(Math.abs(dx)>8192||Math.abs(dz)>8192||dx*dx+dz*dz>8192L*8192)throw new IllegalArgumentException("Wells are too far apart");
        var leftContacts=contacts(left,maxDepth);var rightContacts=contacts(right,maxDepth);var correlations=new ArrayList<Correlation>();
        int uncertainty=Math.max(50,(int)Math.ceil(Math.sqrt(dx*dx+dz*dz)*.1));
        for(var a:leftContacts){
            // Only an unambiguous comparable transition at both wells is eligible. Multiple repeated
            // transitions remain separate constraints instead of inventing a unique correspondence.
            var candidates=rightContacts.stream().filter(b->comparable(a,b)).toList();
            if(candidates.size()!=1||leftContacts.stream().filter(b->comparable(b,candidates.getFirst())).count()!=1)continue;
            correlations.add(new Correlation(a,candidates.getFirst(),uncertainty,true));
        }
        var surveys=new LinkedHashMap<UUID,Survey>();for(var s:authorizedSurveySnapshots)
            if(s.minDepth<=maxDepth&&(s.covers(left.pos)||s.covers(right.pos)))surveys.putIfAbsent(s.id,s);
        return new Section(left,right,maxDepth,curves(left,maxDepth),curves(right,maxDepth),leftContacts,rightContacts,correlations,List.copyOf(surveys.values()));
    }
    private static boolean comparable(Contact a,Contact b){return a.fromRock.equals(b.fromRock)&&a.toRock.equals(b.toRock)&&a.generationVersion==b.generationVersion&&a.deepCrustVersion==b.deepCrustVersion;}
    private static List<Curve> curves(Well well,int maxDepth){
        var byId=new LinkedHashMap<UUID,WellLogPoint>();well.points.forEach(p->{if(p.depth()<=maxDepth)byId.putIfAbsent(p.id(),p);});
        var points=byId.values().stream().sorted(Comparator.comparingInt(WellLogPoint::depth)).toList();var result=new ArrayList<Curve>();
        for(int i=1;i<points.size();i++){var a=points.get(i-1);var b=points.get(i);
            if(b.depth()>a.depth()&&b.depth()-a.depth()<=MAX_CURVE_GAP&&a.generationVersion()==b.generationVersion()
                    &&a.deepCrustVersion()==b.deepCrustVersion()&&a.measurementVersion()==b.measurementVersion())
                result.add(new Curve(a.id(),b.id(),a.depth(),b.depth(),true));}
        return List.copyOf(result);
    }
    private static List<Contact> contacts(Well well,int maxDepth){
        var byId=new LinkedHashMap<UUID,Sample>();well.samples.forEach(s->{if(s.depth<=maxDepth)byId.putIfAbsent(s.id,s);});
        var samples=byId.values().stream().sorted(Comparator.comparingInt(Sample::depth)).toList();var result=new ArrayList<Contact>();
        var conflicts=new HashSet<Integer>();
        for(var a:samples)for(var b:samples)if(a.depth==b.depth&&(!a.rock.equals(b.rock)||a.generationVersion!=b.generationVersion||a.deepCrustVersion!=b.deepCrustVersion))conflicts.add(a.depth);
        for(int i=1;i<samples.size();i++){var a=samples.get(i-1);var b=samples.get(i);
            if(conflicts.stream().anyMatch(d->d>=a.depth&&d<=b.depth))continue;
            if(b.depth>a.depth&&b.depth-a.depth<=MAX_SAMPLE_GAP&&!a.rock.equals(b.rock)&&a.generationVersion==b.generationVersion&&a.deepCrustVersion==b.deepCrustVersion)
                result.add(new Contact(a.id,b.id,a.rock,b.rock,a.depth,b.depth,a.generationVersion,a.deepCrustVersion));}
        return List.copyOf(result);
    }
    private static CompoundTag wellTag(Well w){
        var t=new CompoundTag();t.putUUID("well",w.id);t.putString("dimension",w.dimension.toString());t.putLong("pos",w.pos.asLong());t.putString("name",w.name);t.putInt("drilledDepth",w.drilledDepth);
        var points=new ListTag();w.points.forEach(p->points.add(p.save()));t.put("points",points);var samples=new ListTag();
        for(var s:w.samples){var v=new CompoundTag();v.putUUID("id",s.id);v.putInt("depth",s.depth);v.putString("rock",s.rock);v.putInt("generationVersion",s.generationVersion);v.putInt("deepCrustVersion",s.deepCrustVersion);v.putLong("time",s.time);samples.add(v);}t.put("samples",samples);return t;
    }
    private static ListTag curveTags(List<Curve> curves){var list=new ListTag();for(var curve:curves){var t=new CompoundTag();t.putUUID("first",curve.first);t.putUUID("second",curve.second);t.putInt("from",curve.fromDepth);t.putInt("to",curve.toDepth);t.putBoolean("interpolation",true);list.add(t);}return list;}
    private static CompoundTag contactTag(Contact c){var t=new CompoundTag();t.putUUID("shallower",c.shallower);t.putUUID("deeper",c.deeper);t.putString("fromRock",c.fromRock);t.putString("toRock",c.toRock);t.putInt("minDepth",c.minDepth);t.putInt("maxDepth",c.maxDepth);t.putInt("generationVersion",c.generationVersion);t.putInt("deepCrustVersion",c.deepCrustVersion);return t;}
    private static ListTag contactTags(List<Contact> contacts){var list=new ListTag();contacts.forEach(c->list.add(contactTag(c)));return list;}
}
