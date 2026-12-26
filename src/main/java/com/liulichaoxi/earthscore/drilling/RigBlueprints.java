package com.liulichaoxi.earthscore.drilling;

import com.google.gson.*;
import com.liulichaoxi.earthscore.EarthsCore;
import com.liulichaoxi.earthscore.machine.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.*;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import java.util.*;

/** Data-pack rig layouts. The original standard rig stays available as a compatibility fallback. */
public final class RigBlueprints extends SimpleJsonResourceReloadListener {
    public record Part(int x,int y,int z,ResourceLocation block){
        public Part{if(Math.abs(x)>8||Math.abs(z)>8||y<-3||y>16)throw new IllegalArgumentException("Rig offset exceeds loaded local area");}
    }
    public record Nearby(MachineKind kind,int radius,int count){
        public Nearby{if(radius<1||radius>8||count<1||count>8)throw new IllegalArgumentException("Invalid nearby rig requirement");}
    }
    public record Blueprint(ResourceLocation id,String name,List<Part> parts,List<Nearby> nearby){
        public Blueprint{parts=List.copyOf(parts);nearby=List.copyOf(nearby);if(parts.isEmpty()||parts.size()>128||nearby.size()>8)throw new IllegalArgumentException("Invalid rig size");}
        public boolean matches(MachineBlockEntity well){
            int turns=switch(well.getBlockState().getValue(MachineBlock.FACING)){case EAST->1;case SOUTH->2;case WEST->3;default->0;};
            for(var part:parts){int x=part.x,z=part.z;for(int turn=0;turn<turns;turn++){int prior=x;x=-z;z=prior;}BlockPos p=well.getBlockPos().offset(x,part.y,z);if(!well.getLevel().isLoaded(p)||!BuiltInRegistries.BLOCK.getKey(well.getLevel().getBlockState(p).getBlock()).equals(part.block))return false;}
            for(var requirement:nearby)if(well.nearbyAll(requirement.kind,requirement.radius).size()<requirement.count)return false;return true;
        }
    }
    private static final ResourceLocation STANDARD_ID=ResourceLocation.fromNamespaceAndPath("earths_core","standard");
    private static final Blueprint STANDARD=new Blueprint(STANDARD_ID,"rig.earths_core.standard",List.of(
        new Part(0,1,0,id("top_drive")),new Part(0,2,0,id("derrick")),new Part(0,3,0,id("derrick")),new Part(0,4,0,id("derrick"))),List.of(new Nearby(MachineKind.DRILL_CONTROLLER,3,1)));
    private static volatile Map<ResourceLocation,Blueprint> loaded=Map.of(STANDARD_ID,STANDARD);
    public RigBlueprints(){super(new Gson(),"rig_blueprint");}
    private static ResourceLocation id(String name){return ResourceLocation.fromNamespaceAndPath("earths_core",name);}
    public static void register(AddReloadListenerEvent event){event.addListener(new RigBlueprints());}
    public static List<Blueprint> all(){return loaded.values().stream().sorted(Comparator.comparing(p->p.id.toString())).toList();}
    public static Blueprint get(String name){var id=ResourceLocation.tryParse(name);return id==null?STANDARD:loaded.get(id);}
    public static boolean valid(MachineBlockEntity well){var chosen=get(well.well().blueprint);return chosen!=null&&(chosen.matches(well)||chosen.id.equals(STANDARD_ID)&&STANDARD.matches(well));}
    public static String next(String name){var list=all();int index=0;for(int i=0;i<list.size();i++)if(list.get(i).id.toString().equals(name))index=i;return list.get((index+1)%list.size()).id.toString();}
    public static Blueprint parse(ResourceLocation id,JsonObject json){
        List<Part> parts=new ArrayList<>();for(JsonElement value:GsonHelper.getAsJsonArray(json,"parts")){var p=value.getAsJsonObject();parts.add(new Part(GsonHelper.getAsInt(p,"x",0),GsonHelper.getAsInt(p,"y",0),GsonHelper.getAsInt(p,"z",0),ResourceLocation.parse(GsonHelper.getAsString(p,"block"))));}
        List<Nearby> nearby=new ArrayList<>();if(json.has("nearby"))for(JsonElement value:json.getAsJsonArray("nearby")){var p=value.getAsJsonObject();nearby.add(new Nearby(MachineKind.valueOf(GsonHelper.getAsString(p,"machine").toUpperCase(Locale.ROOT)),GsonHelper.getAsInt(p,"radius",3),GsonHelper.getAsInt(p,"count",1)));}
        return new Blueprint(id,GsonHelper.getAsString(json,"name","rig."+id.getNamespace()+"."+id.getPath()),parts,nearby);
    }
    @Override protected void apply(Map<ResourceLocation,JsonElement> entries,ResourceManager resources,ProfilerFiller profiler){
        Map<ResourceLocation,Blueprint> next=new HashMap<>();next.put(STANDARD_ID,STANDARD);
        entries.forEach((id,json)->{try{next.put(id,parse(id,json.getAsJsonObject()));}catch(Exception e){EarthsCore.LOGGER.error("Invalid rig blueprint {}: {}",id,e.getMessage());}});loaded=Map.copyOf(next);EarthsCore.LOGGER.info("Loaded {} rig blueprints",loaded.size());
    }
}
