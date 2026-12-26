package com.liulichaoxi.earthscore.logging;

import net.minecraft.nbt.*;
import java.util.*;

/** Conservative interpretation of acquired snapshots. No world or generated geology is queried. */
public final class KnownSectionInterpretation {
    public static final int SCHEMA=1;
    public record Bounds(double lower,double upper){
        public Bounds {if(!Double.isFinite(lower)||!Double.isFinite(upper)||lower>upper)throw new IllegalArgumentException("Invalid interpretation bounds");}
        public int sign(){return lower>0?1:upper<0?-1:0;}
        private ListTag save(){var t=new ListTag();t.add(DoubleTag.valueOf(lower));t.add(DoubleTag.valueOf(upper));return t;}
    }
    public record Reading(WellLogPoint first,WellLogPoint last,int depth,Bounds temperature,Bounds pressure,Bounds sonic){
        public boolean interpolated(){return first.depth()!=last.depth();}
        private CompoundTag sources(){var t=new CompoundTag();t.putUUID("first",first.id());t.putUUID("last",last.id());
            // Endpoint IDs resolve to the complete immutable points already stored in the canonical section.
            // Do not duplicate times, versions and quality for every derived row in the bounded packet.
            t.putInt("from",first.depth());t.putInt("to",last.depth());t.putBoolean("interpolation",interpolated());return t;}
    }
    /** Status: 0 comparable, 1 left unavailable, 2 right unavailable, 3 incompatible versions. */
    public record Difference(int depth,int status,Reading left,Reading right,Bounds temperature,Bounds pressure,Bounds sonic){
        private CompoundTag save(){var t=new CompoundTag();t.putInt("depth",depth);t.putInt("status",status);
            if(left!=null)t.put("left",left.sources());if(right!=null)t.put("right",right.sources());
            if(status==0){t.put("temperature",temperature.save());t.put("pressure",pressure.save());t.put("sonic",sonic.save());}return t;}
    }
    public record Gradient(boolean left,Reading sources,Bounds temperature,Bounds pressure){
        private CompoundTag save(){var t=sources.sources();t.putBoolean("left",left);t.put("temperature",temperature.save());t.put("pressure",pressure.save());return t;}
    }
    public record Interpretation(UUID left,UUID right,List<Difference> differences,List<Gradient> gradients){
        public Interpretation{differences=List.copyOf(differences);gradients=List.copyOf(gradients);}
        public CompoundTag save(){var t=new CompoundTag();t.putInt("schemaVersion",SCHEMA);t.putUUID("leftWell",left);t.putUUID("rightWell",right);
            t.putString("differenceDirection","right_minus_left");t.putBoolean("errorBoundsNotConfidence",true);t.putInt("maxGap",KnownSectionBuilder.MAX_CURVE_GAP);
            var d=new ListTag();differences.forEach(r->d.add(r.save()));t.put("differences",d);var g=new ListTag();gradients.forEach(r->g.add(r.save()));t.put("gradients",g);return t;}
    }
    public static Interpretation build(KnownSectionBuilder.Section section){
        return build(section,Map.of());
    }
    public static Interpretation build(KnownSectionBuilder.Section section,Map<UUID,Set<Integer>> conflicts){
        var a=normalized(section.left(),section.maxDepth());var b=normalized(section.right(),section.maxDepth());
        for(int d:conflicts.getOrDefault(section.left().id(),Set.of()))if(a.containsKey(d))a.put(d,null);
        for(int d:conflicts.getOrDefault(section.right().id(),Set.of()))if(b.containsKey(d))b.put(d,null);
        var depths=new TreeSet<Integer>();depths.addAll(a.keySet());depths.addAll(b.keySet());var rows=new ArrayList<Difference>();
        for(int depth:depths){var left=at(a,depth);var right=at(b,depth);int status=left==null?1:right==null?2:!sameVersion(left.first,right.first)?3:0;
            rows.add(new Difference(depth,status,left,right,status==0?subtract(right.temperature,left.temperature):null,
                    status==0?subtract(right.pressure,left.pressure):null,status==0?subtract(right.sonic,left.sonic):null));}
        var gradients=new ArrayList<Gradient>();gradients(a,true,gradients);gradients(b,false,gradients);
        return new Interpretation(section.left().id(),section.right().id(),rows,gradients);
    }
    /** Null entries retain ambiguous depths as barriers, so interpolation cannot bridge over them. */
    private static NavigableMap<Integer,WellLogPoint> normalized(KnownSectionBuilder.Well well,int maxDepth){
        var result=new TreeMap<Integer,WellLogPoint>();var blocked=new HashSet<Integer>();
        for(var p:well.points()){
            if(p.depth()>maxDepth||blocked.contains(p.depth()))continue;
            var previous=result.get(p.depth());
            if(previous==null){result.put(p.depth(),p);continue;}
            if(!sameMeasurement(previous,p)){blocked.add(p.depth());result.put(p.depth(),null);continue;}
            if(p.time()<previous.time()||p.time()==previous.time()&&p.run().compareTo(previous.run())<0)result.put(p.depth(),p);
        }
        return result;
    }
    public static boolean sameMeasurement(WellLogPoint a,WellLogPoint b){
        return a.id().equals(b.id())&&a.temperature()==b.temperature()&&a.pressure()==b.pressure()&&a.sonic()==b.sonic()
            &&a.temperatureError()==b.temperatureError()&&a.pressureError()==b.pressureError()&&a.sonicError()==b.sonicError()
            &&a.quality()==b.quality()&&a.casingDepth()==b.casingDepth()&&a.integrity()==b.integrity();
    }
    private static boolean sameVersion(WellLogPoint a,WellLogPoint b){return a.generationVersion()==b.generationVersion()&&a.deepCrustVersion()==b.deepCrustVersion()&&a.measurementVersion()==b.measurementVersion();}
    private static Reading at(NavigableMap<Integer,WellLogPoint> points,int depth){
        var low=points.floorEntry(depth);var high=points.ceilingEntry(depth);
        if(low==null||high==null||low.getValue()==null||high.getValue()==null)return null;
        var a=low.getValue();var b=high.getValue();if(!validSegment(a,b))return null;
        double fraction=a.depth()==b.depth()?0:(double)(depth-a.depth())/(b.depth()-a.depth());
        return new Reading(a,b,depth,interpolate(a.temperature(),a.temperatureError(),b.temperature(),b.temperatureError(),fraction),
                interpolate(a.pressure(),a.pressureError(),b.pressure(),b.pressureError(),fraction),interpolate(a.sonic(),a.sonicError(),b.sonic(),b.sonicError(),fraction));
    }
    private static boolean validSegment(WellLogPoint a,WellLogPoint b){return b.depth()-a.depth()<=KnownSectionBuilder.MAX_CURVE_GAP&&sameVersion(a,b);}
    private static Bounds interpolate(double a,double ae,double b,double be,double f){
        // Weighted endpoints retain systematic uncertainty; duplicate sources never increase precision.
        return new Bounds((a-ae)*(1-f)+(b-be)*f,(a+ae)*(1-f)+(b+be)*f);
    }
    private static Bounds subtract(Bounds b,Bounds a){return new Bounds(b.lower-a.upper,b.upper-a.lower);}
    private static Bounds gradient(double a,double ae,double b,double be,int gap){return new Bounds(1000*((b-be)-(a+ae))/gap,1000*((b+be)-(a-ae))/gap);}
    private static void gradients(NavigableMap<Integer,WellLogPoint> points,boolean left,List<Gradient> out){
        WellLogPoint previous=null;
        for(var p:points.values()){
            if(previous!=null&&p!=null&&validSegment(previous,p)){
                var ref=new Reading(previous,p,p.depth(),null,null,null);int gap=p.depth()-previous.depth();
                out.add(new Gradient(left,ref,gradient(previous.temperature(),previous.temperatureError(),p.temperature(),p.temperatureError(),gap),
                        gradient(previous.pressure(),previous.pressureError(),p.pressure(),p.pressureError(),gap)));
            }
            previous=p;
        }
    }
    private KnownSectionInterpretation(){}
}
