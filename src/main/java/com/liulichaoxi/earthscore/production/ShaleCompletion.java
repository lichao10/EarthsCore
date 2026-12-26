package com.liulichaoxi.earthscore.production;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import java.util.UUID;

/** Only the player's work and frozen model versions are persisted; geological cells are regenerated. */
final class ShaleCompletion {
    static final int STAGES=4,STEPS_PER_STAGE=8,STEP_METRES=8,MAX_STEPS=STAGES*STEPS_PER_STAGE,MAX_WEAR=120;
    final UUID well;
    final int x,z,depth,generation,deep,catalog;
    final Direction direction;
    final CompoundTag original;
    int steps,fractures,flowback,wear,nextSource;
    long lastTick,paidFE,drillingWater,injectedWater,returnedWater,produced,maintenance;
    ShaleCompletion(UUID well,int x,int z,int depth,Direction direction,int generation,int deep,long tick){
        this.well=well;this.x=x;this.z=z;this.depth=depth;this.direction=direction;
        this.generation=generation;this.deep=deep;catalog=ShaleResource.CATALOG_VERSION;lastTick=tick;original=new CompoundTag();
    }
    private ShaleCompletion(CompoundTag t){
        original=t.copy();well=t.getUUID("well");x=t.getInt("x");z=t.getInt("z");depth=t.getInt("depth");
        direction=Direction.byName(t.getString("direction"));generation=t.getInt("generationVersion");deep=t.getInt("deepCrustVersion");catalog=t.getInt("catalogVersion");
        steps=t.getInt("steps");fractures=t.getInt("fractures");flowback=t.getInt("flowback");wear=t.getInt("wear");nextSource=t.getInt("nextSource");
        lastTick=t.getLong("lastTick");paidFE=t.getLong("paidFE");drillingWater=t.getLong("drillingWater");injectedWater=t.getLong("injectedWater");returnedWater=t.getLong("returnedWater");produced=t.getLong("produced");maintenance=t.getLong("maintenance");
        if(direction==null||direction.getAxis()==Direction.Axis.Y||Math.abs((long)x)>29_999_700||Math.abs((long)z)>29_999_700
                ||depth<ShaleResource.MIN_DEPTH||depth>ShaleResource.MAX_DEPTH||generation<1||generation>2||deep<1||deep>2||generation==1&&deep!=1
                ||catalog!=ShaleResource.CATALOG_VERSION||steps<0||steps>MAX_STEPS||fractures<0||fractures>STAGES||fractures>0&&steps<MAX_STEPS
                ||flowback<0||flowback>fractures*500||wear<0||wear>MAX_WEAR||nextSource<0||nextSource>=MAX_STEPS
                ||lastTick<0||paidFE<0||drillingWater!=steps*25L||injectedWater!=fractures*1000L
                ||returnedWater<0||returnedWater+flowback!=fractures*500L||produced<0||maintenance<0)
            throw new IllegalArgumentException("Invalid or unsupported shale completion ledger");
        if(returnedWater>0&&fractures<STAGES||produced>0&&(fractures<STAGES||flowback!=0)
                ||produced==0&&(wear!=0||nextSource!=0||maintenance!=0))throw new IllegalArgumentException("Impossible shale work phases");
    }
    static ShaleCompletion load(CompoundTag t){
        for(String key:java.util.List.of("x","z","depth","generationVersion","deepCrustVersion","catalogVersion","steps","fractures","flowback","wear","nextSource"))
            if(!t.contains(key,net.minecraft.nbt.Tag.TAG_INT))throw new IllegalArgumentException("Missing completion integer "+key);
        for(String key:java.util.List.of("lastTick","paidFE","drillingWater","injectedWater","returnedWater","produced","maintenance"))
            if(!t.contains(key,net.minecraft.nbt.Tag.TAG_LONG))throw new IllegalArgumentException("Missing completion counter "+key);
        if(!t.hasUUID("well"))throw new IllegalArgumentException("Missing well identity");
        return new ShaleCompletion(t);
    }
    int pathX(int metres){return x+direction.getStepX()*metres;}
    int pathZ(int metres){return z+direction.getStepZ()*metres;}
    CompoundTag save(){
        var t=original.copy();t.putUUID("well",well);t.putInt("x",x);t.putInt("z",z);t.putInt("depth",depth);t.putString("direction",direction.getName());
        t.putInt("generationVersion",generation);t.putInt("deepCrustVersion",deep);t.putInt("catalogVersion",catalog);
        t.putInt("steps",steps);t.putInt("fractures",fractures);t.putInt("flowback",flowback);t.putInt("wear",wear);t.putInt("nextSource",nextSource);
        t.putLong("lastTick",lastTick);t.putLong("paidFE",paidFE);t.putLong("drillingWater",drillingWater);t.putLong("injectedWater",injectedWater);t.putLong("returnedWater",returnedWater);t.putLong("produced",produced);t.putLong("maintenance",maintenance);return t;
    }
}
