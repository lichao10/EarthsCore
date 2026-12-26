package com.liulichaoxi.earthscore.telemetry;

import com.liulichaoxi.earthscore.geology.*;
import com.liulichaoxi.earthscore.registry.ModContent;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import java.util.*;

/** A real acquisition result, never an archive of all generated geology. Conditions are representative measurements. */
public record DeepObservation(UUID id,UUID mission,UUID well,String source,ResourceLocation dimension,BlockPos pos,
    int depth,RockType rock,int temperature,int pressure,int temperatureError,int pressureError,int integrity,int generationVersion,long time,int deepCrustVersion,Tag magnetic){
    public DeepObservation(UUID id,UUID mission,UUID well,String source,ResourceLocation dimension,BlockPos pos,
        int depth,RockType rock,int temperature,int pressure,int temperatureError,int pressureError,int integrity,int generationVersion,long time,int deepCrustVersion){
        this(id,mission,well,source,dimension,pos,depth,rock,temperature,pressure,temperatureError,pressureError,integrity,generationVersion,time,deepCrustVersion,null);
    }
    public DeepObservation(UUID id,UUID mission,UUID well,String source,ResourceLocation dimension,BlockPos pos,
        int depth,RockType rock,int temperature,int pressure,int temperatureError,int pressureError,int integrity,int generationVersion,long time){
        this(id,mission,well,source,dimension,pos,depth,rock,temperature,pressure,temperatureError,pressureError,integrity,generationVersion,time,1);
    }
    // Future provenance remains opaque; existing measurement values and identities are preserved.
    public DeepObservation{pos=pos.immutable();if(deepCrustVersion<1)throw new IllegalArgumentException("Invalid deep-crust provenance version");magnetic=magnetic==null?null:magnetic.copy();}
    @Override public Tag magnetic(){return magnetic==null?null:magnetic.copy();}
    public static DeepObservation measure(UUID mission,UUID well,String source,ResourceLocation dimension,BlockPos pos,int depth,RockType rock,GeologicalColumn column,int integrity,long time){
        double bias=GeologyGenerator.noise(0xA912+rock.ordinal()*71L,pos.getX()+depth,pos.getZ(),128)-.5;
        int p=(int)Math.round(column.pressureAt(depth)),u=Math.max(1,(int)Math.ceil(p*.02));
        return new DeepObservation(UUID.randomUUID(),mission,well,source,dimension,pos,depth,rock,(int)Math.round(column.temperatureAt(depth)+bias*40),Math.max(0,p+(int)(bias*u)),25,u,integrity,column.generationVersion(),time,column.deepCrustVersion());
    }
    /** Only new, actually funded acquisition paths call this overload. Loading/viewing never backfills a field. */
    public static DeepObservation measure(UUID mission,UUID well,String source,ResourceLocation dimension,BlockPos pos,int depth,RockType rock,GeologicalColumn column,int integrity,long time,long seed){
        var old=measure(mission,well,source,dimension,pos,depth,rock,column,integrity,time);
        if(!CoreMagneticField.coreDepth(depth)||rock!=RockType.LIQUID_IRON_NICKEL)return old;
        return new DeepObservation(old.id,old.mission,old.well,old.source,old.dimension,old.pos,old.depth,old.rock,old.temperature,old.pressure,old.temperatureError,old.pressureError,old.integrity,old.generationVersion,old.time,old.deepCrustVersion,CoreMagneticField.measure(seed,pos.getX(),pos.getZ(),depth,integrity,time).save());
    }
    public static RockType material(BlockState state){
        for(var entry:ModContent.DEEP_ROCKS.entrySet())if(state.is(entry.getValue()))return entry.getKey();
        if(state.is(ModContent.CORE_MELT_BLOCK))return RockType.LIQUID_IRON_NICKEL;
        if(state.is(Blocks.GRANITE))return RockType.GRANITE;if(state.is(Blocks.SANDSTONE)||state.is(Blocks.RED_SANDSTONE))return RockType.SANDSTONE;
        if(state.is(Blocks.DEEPSLATE)||state.is(Blocks.TUFF))return RockType.SHALE;if(state.is(Blocks.CALCITE))return RockType.LIMESTONE;
        if(state.is(Blocks.BASALT)||state.is(Blocks.POLISHED_BASALT)||state.is(Blocks.SMOOTH_BASALT))return RockType.BASALT;return null;
    }
    public CompoundTag save(){var t=new CompoundTag();t.putUUID("id",id);if(mission!=null)t.putUUID("mission",mission);if(well!=null)t.putUUID("well",well);t.putString("source",source);t.putString("dimension",dimension.toString());t.putLong("pos",pos.asLong());t.putInt("depth",depth);t.putString("rock",rock.name());t.putInt("temperature",temperature);t.putInt("pressure",pressure);t.putInt("temperatureError",temperatureError);t.putInt("pressureError",pressureError);t.putInt("integrity",integrity);t.putInt("generationVersion",generationVersion);t.putInt("deepCrustVersion",deepCrustVersion);t.putLong("time",time);if(magnetic!=null)t.put("magnetic",magnetic.copy());return t;}
    public static Optional<DeepObservation> load(CompoundTag t){try{var dim=ResourceLocation.tryParse(t.getString("dimension"));int depth=t.getInt("depth");if(!t.hasUUID("id")||dim==null||depth<0||depth>EarthProfile.RADIUS||t.getString("source").length()>64)return Optional.empty();return Optional.of(new DeepObservation(t.getUUID("id"),t.hasUUID("mission")?t.getUUID("mission"):null,t.hasUUID("well")?t.getUUID("well"):null,t.getString("source"),dim,BlockPos.of(t.getLong("pos")),depth,RockType.valueOf(t.getString("rock")),Math.clamp(t.getInt("temperature"),0,8000),Math.clamp(t.getInt("pressure"),0,450000),Math.clamp(t.getInt("temperatureError"),1,1000),Math.clamp(t.getInt("pressureError"),1,50000),Math.clamp(t.getInt("integrity"),0,100),Math.clamp(t.getInt("generationVersion"),1,2),t.getLong("time"),t.contains("deepCrustVersion")?t.getInt("deepCrustVersion"):1,t.contains("magnetic")?t.get("magnetic").copy():null));}catch(IllegalArgumentException ignored){return Optional.empty();}}
}
