package com.liulichaoxi.earthscore.logging;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import java.util.*;

/** Bounded acquisition ledger. Physical payment and machine validation belong to the server runtime. */
public final class WellLogRun {
    public static final int SCHEMA=1,MIN_TARGET=500,DEFAULT_TARGET=5000,MAX_TARGET=60000,MAX_POINTS=64;
    public static final int START_FE=1000,POINT_FE=500,POINT_WATER=10,POINT_WEAR=1,PRINT_FE=250;
    public enum State { ACTIVE,PAUSED,CANCELLED,COMPLETE }
    public final UUID id,well,device,operator,tool;
    public final ResourceLocation dimension;
    public final BlockPos wellPos,devicePos;
    public final int generationVersion,deepCrustVersion,measurementVersion,targetDepth,startEnergy,pointEnergy;
    public final long startedAt;
    private final List<Integer> plan;
    private final List<WellLogPoint> points=new ArrayList<>();
    private State state=State.ACTIVE;
    private long lastStepAt,completedAt,energyPaid;
    private int waterPaid,wearPaid,printingEnergyPaid;
    private UUID printedReport;

    private WellLogRun(UUID id,UUID well,UUID device,UUID operator,UUID tool,ResourceLocation dimension,
            BlockPos wellPos,BlockPos devicePos,int generation,int deep,int measurement,int target,
            int startEnergy,int pointEnergy,long started){
        this.id=Objects.requireNonNull(id);this.well=Objects.requireNonNull(well);this.device=Objects.requireNonNull(device);
        this.operator=Objects.requireNonNull(operator);this.tool=Objects.requireNonNull(tool);this.dimension=Objects.requireNonNull(dimension);
        this.wellPos=Objects.requireNonNull(wellPos).immutable();this.devicePos=Objects.requireNonNull(devicePos).immutable();
        if(generation<1||generation>2||deep<1||deep>2||generation==1&&deep!=1||measurement!=WellLogPoint.MEASUREMENT_VERSION
                ||startEnergy<=0||pointEnergy<=0||started<0)throw new IllegalArgumentException("Unsupported well-log run");
        generationVersion=generation;deepCrustVersion=deep;measurementVersion=measurement;targetDepth=target;
        this.startEnergy=startEnergy;this.pointEnergy=pointEnergy;startedAt=lastStepAt=started;energyPaid=startEnergy;plan=depthPlan(target);
    }
    public static List<Integer> depthPlan(int target){
        if(target<MIN_TARGET||target>MAX_TARGET)throw new IllegalArgumentException("Well-log target outside 0.5-60 km");
        // Keep every released 5-60 km acquisition plan intact. New shallow runs add a paid
        // 500 m reference, so a natural thermal completion below 1 km can actually be logged.
        var result=new ArrayList<Integer>();if(target<DEFAULT_TARGET)result.add(MIN_TARGET);
        for(int d=1000;d<=target;d+=1000)result.add(d);
        if(target%1000!=0&&target!=MIN_TARGET)result.add(target);if(result.size()>MAX_POINTS)throw new IllegalArgumentException("Too many planned readings");return List.copyOf(result);
    }
    /** Invoke only after a complete server-side start preflight and the actual startup fee transaction. */
    public static WellLogRun started(UUID well,UUID device,UUID operator,UUID tool,ResourceLocation dimension,BlockPos wellPos,BlockPos devicePos,
            int generation,int deep,int target,int drilledDepth,int startEnergy,int pointEnergy,long now){
        if(drilledDepth<target)throw new IllegalArgumentException("Cannot log below the actual drilled depth");
        return new WellLogRun(UUID.randomUUID(),well,device,operator,tool,dimension,wellPos,devicePos,generation,deep,
                WellLogPoint.MEASUREMENT_VERSION,target,startEnergy,pointEnergy,now);
    }
    public List<Integer> plan(){return plan;}
    public List<WellLogPoint> points(){return List.copyOf(points);}
    public State state(){return state;}
    public int nextPoint(){return points.size();}
    public int nextDepth(){return nextPoint()<plan.size()?plan.get(nextPoint()):-1;}
    public long lastStepAt(){return lastStepAt;}
    public long completedAt(){return completedAt;}
    public long energyPaid(){return energyPaid;}
    public int waterPaid(){return waterPaid;}
    public int wearPaid(){return wearPaid;}
    public Optional<UUID> printedReport(){return Optional.ofNullable(printedReport);}
    public int printingEnergyPaid(){return printingEnergyPaid;}
    public boolean running(){return state==State.ACTIVE||state==State.PAUSED;}
    public boolean due(long now){return running()&&now>=lastStepAt&&now-lastStepAt>=20&&nextDepth()>0;}
    public void pause(){if(running())state=State.PAUSED;}
    public boolean cancel(){if(!running())return false;state=State.CANCELLED;return true;}
    public boolean accepts(WellLogPoint p,long now){
        return due(now)&&p!=null&&p.run().equals(id)&&p.well().equals(well)&&p.dimension().equals(dimension)
                &&p.wellPos().equals(wellPos)&&p.depth()==nextDepth()&&p.time()==now&&p.generationVersion()==generationVersion
                &&p.deepCrustVersion()==deepCrustVersion&&p.measurementVersion()==measurementVersion;
    }
    /** Runtime preflights accepts(), pays this point, then commits once on the same server thread. */
    public boolean recordPaidPoint(WellLogPoint p,long now,int paidEnergy,int paidWater,int paidWear){
        if(!accepts(p,now)||paidEnergy!=pointEnergy||paidWater!=POINT_WATER||paidWear!=POINT_WEAR)return false;
        points.add(p);energyPaid+=paidEnergy;waterPaid+=paidWater;wearPaid+=paidWear;lastStepAt=now;
        state=points.size()==plan.size()?State.COMPLETE:State.ACTIVE;if(state==State.COMPLETE)completedAt=now;return true;
    }
    /** Printing is separately preflighted with paper, power and whole output capacity before this flag is set. */
    public boolean markPrinted(UUID report,int paidEnergy){
        if(state!=State.COMPLETE||printedReport!=null||report==null||paidEnergy<=0)return false;
        printedReport=report;printingEnergyPaid=paidEnergy;return true;
    }
    public CompoundTag save(){
        var t=new CompoundTag();t.putInt("schemaVersion",SCHEMA);t.putUUID("id",id);t.putUUID("well",well);t.putUUID("device",device);t.putUUID("operator",operator);t.putUUID("tool",tool);
        t.putString("dimension",dimension.toString());t.putLong("wellPos",wellPos.asLong());t.putLong("devicePos",devicePos.asLong());
        t.putInt("generationVersion",generationVersion);t.putInt("deepCrustVersion",deepCrustVersion);t.putInt("measurementVersion",measurementVersion);t.putInt("targetDepth",targetDepth);
        t.putInt("startEnergy",startEnergy);t.putInt("pointEnergy",pointEnergy);t.putLong("startedAt",startedAt);t.putLong("lastStepAt",lastStepAt);t.putLong("completedAt",completedAt);
        t.putLong("energyPaid",energyPaid);t.putInt("waterPaid",waterPaid);t.putInt("wearPaid",wearPaid);t.putString("state",state.name());
        t.putIntArray("plan",plan.stream().mapToInt(Integer::intValue).toArray());t.putInt("nextPoint",points.size());var list=new ListTag();points.forEach(p->list.add(p.save()));t.put("points",list);
        if(printedReport!=null)t.putUUID("printedReport",printedReport);t.putInt("printingEnergyPaid",printingEnergyPaid);return t;
    }
    /** Invalid/future records stay unaccepted; no corrupt list is truncated into a completed free report. */
    public static Optional<WellLogRun> load(CompoundTag t){
        try{
            if(t.getInt("schemaVersion")!=SCHEMA)return Optional.empty();
            for(String key:List.of("id","well","device","operator","tool"))if(!t.hasUUID(key))return Optional.empty();
            var dimension=ResourceLocation.tryParse(t.getString("dimension"));if(dimension==null)return Optional.empty();
            var r=new WellLogRun(t.getUUID("id"),t.getUUID("well"),t.getUUID("device"),t.getUUID("operator"),t.getUUID("tool"),dimension,
                    BlockPos.of(t.getLong("wellPos")),BlockPos.of(t.getLong("devicePos")),t.getInt("generationVersion"),t.getInt("deepCrustVersion"),t.getInt("measurementVersion"),
                    t.getInt("targetDepth"),t.getInt("startEnergy"),t.getInt("pointEnergy"),t.getLong("startedAt"));
            if(!Arrays.equals(t.getIntArray("plan"),r.plan.stream().mapToInt(Integer::intValue).toArray()))return Optional.empty();
            if(!(t.get("points") instanceof ListTag list)||!list.isEmpty()&&list.getElementType()!=Tag.TAG_COMPOUND
                    ||list.size()>r.plan.size()||list.size()!=t.getInt("nextPoint"))return Optional.empty();
            for(var value:list){var point=WellLogPoint.load((CompoundTag)value).orElse(null);
                if(point==null||!r.recordPaidPoint(point,point.time(),r.pointEnergy,POINT_WATER,POINT_WEAR))return Optional.empty();}
            var state=State.valueOf(t.getString("state"));
            if(r.state==State.COMPLETE&&state!=State.COMPLETE||r.state!=State.COMPLETE&&state==State.COMPLETE
                    ||r.lastStepAt!=t.getLong("lastStepAt")||r.completedAt!=t.getLong("completedAt")
                    ||r.energyPaid!=t.getLong("energyPaid")||r.waterPaid!=t.getInt("waterPaid")||r.wearPaid!=t.getInt("wearPaid"))return Optional.empty();
            r.state=state;
            if(t.hasUUID("printedReport")){if(!r.markPrinted(t.getUUID("printedReport"),t.getInt("printingEnergyPaid")))return Optional.empty();}
            else if(t.getInt("printingEnergyPaid")!=0)return Optional.empty();
            return Optional.of(r);
        }catch(IllegalArgumentException|NullPointerException ignored){return Optional.empty();}
    }
}
