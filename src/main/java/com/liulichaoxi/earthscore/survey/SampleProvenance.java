package com.liulichaoxi.earthscore.survey;

import com.liulichaoxi.earthscore.geology.*;
import com.liulichaoxi.earthscore.registry.ModContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import java.util.*;

/** A measured sample keeps its real origin. Legacy untagged samples remain usable, with unknown location. */
public final class SampleProvenance {
    public record Origin(RockType rock,ResourceLocation dimension,int x,int z,int depth,String source,UUID well,int generationVersion,int deepCrustVersion){
        public Origin(RockType rock,ResourceLocation dimension,int x,int z,int depth,String source,UUID well,int generationVersion){this(rock,dimension,x,z,depth,source,well,generationVersion,1);}
        // Provenance is opaque: preserve positive future versions without selecting another geology model.
        public Origin{if(deepCrustVersion<1)throw new IllegalArgumentException("Invalid deep-crust provenance version");}
    }
    public static ItemStack core(RockType rock,ServerLevel level,BlockPos pos,double depth,String source,UUID well){
        var stack=new ItemStack(ModContent.CORES.get(rock).get());var t=new CompoundTag();t.putString("rock",rock.name());t.putString("dimension",level.dimension().location().toString());t.putInt("x",pos.getX());t.putInt("z",pos.getZ());t.putInt("depth",Math.clamp((int)Math.round(depth),0,EarthProfile.RADIUS));t.putString("source",source);t.putInt("generationVersion",GeologySavedData.get(level).generationVersion());t.putInt("deepCrustVersion",GeologySavedData.get(level).deepCrustVersion());if(well!=null)t.putUUID("well",well);
        var root=new CompoundTag();root.put("earths_core_sample",t);stack.set(DataComponents.CUSTOM_DATA,CustomData.of(root));return stack;
    }
    public static Optional<Origin> origin(ItemStack stack){
        var custom=stack.get(DataComponents.CUSTOM_DATA);if(custom==null)return Optional.empty();var root=custom.copyTag();var t=root.contains("earths_core_sample")?root.getCompound("earths_core_sample"):root.getCompound("earths_core_analysis");
        try{var rock=RockType.valueOf(t.getString("rock"));var dim=ResourceLocation.tryParse(t.getString("dimension"));int depth=t.getInt("depth");if(dim==null||depth<0||depth>EarthProfile.RADIUS||!t.contains("x")||!t.contains("z")||t.getString("source").isBlank()||t.getString("source").equals("robot_sampler")&&(!t.hasUUID("robot")||!t.hasUUID("task")||!t.contains("y")))return Optional.empty();return Optional.of(new Origin(rock,dim,t.getInt("x"),t.getInt("z"),depth,t.getString("source"),t.hasUUID("well")?t.getUUID("well"):null,Math.clamp(t.getInt("generationVersion"),1,2),t.contains("deepCrustVersion")?t.getInt("deepCrustVersion"):1));}catch(IllegalArgumentException ignored){return Optional.empty();}
    }
    public static ItemStack report(ItemStack sample,RockType rock,ServerLevel laboratory,BlockPos lab){
        var report=new ItemStack(ModContent.INDUSTRIAL_MATERIALS.get("geological_report").get());report.set(DataComponents.CUSTOM_NAME,Component.translatable(rock.translationKey()));var tag=new CompoundTag();tag.putString("rock",rock.name());tag.putLong("analyzedAt",laboratory.getGameTime());tag.putLong("laboratory",lab.asLong());tag.putString("laboratoryDimension",laboratory.dimension().location().toString());
        origin(sample).filter(o->o.rock()==rock).ifPresent(o->{tag.putString("dimension",o.dimension().toString());tag.putInt("x",o.x());tag.putInt("z",o.z());tag.putInt("depth",o.depth());tag.putString("source",o.source());tag.putInt("generationVersion",o.generationVersion());tag.putInt("deepCrustVersion",o.deepCrustVersion());if(o.well()!=null)tag.putUUID("well",o.well());});
        var original=sample.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getCompound("earths_core_sample");if(tag.getString("source").equals("robot_sampler")){for(String key:java.util.List.of("y","robot","task"))if(original.contains(key))tag.put(key,original.get(key).copy());}var root=new CompoundTag();root.put("earths_core_analysis",tag);report.set(DataComponents.CUSTOM_DATA,CustomData.of(root));return report;
    }
    private SampleProvenance(){}
}
