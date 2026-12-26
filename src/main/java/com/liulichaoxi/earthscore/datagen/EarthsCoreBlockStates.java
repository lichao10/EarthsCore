package com.liulichaoxi.earthscore.datagen;

import com.google.gson.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

/** Preserve authored volume models while validating every real state, rotation, condition and model reference. */
final class EarthsCoreBlockStates implements DataProvider {
    private final PackOutput.PathProvider paths;
    private final DefinitionCatalog definitions;
    private final ExistingFileHelper existing;
    EarthsCoreBlockStates(PackOutput output,DefinitionCatalog definitions,ExistingFileHelper existing){
        paths=output.createPathProvider(PackOutput.Target.RESOURCE_PACK,"blockstates");this.definitions=definitions;this.existing=existing;
    }
    @Override public CompletableFuture<?> run(CachedOutput output){
        var futures=new ArrayList<CompletableFuture<?>>();
        definitions.entries("blockstates").forEach((id,json)->{
            var block=BuiltInRegistries.BLOCK.getOptional(id).orElseThrow(()->new IllegalArgumentException("Unregistered blockstate "+id));
            if(json.has("variants")==json.has("multipart"))throw new IllegalArgumentException("Exactly one blockstate format is required: "+id);
            for(var state:block.getStateDefinition().getPossibleStates()){
                int matching=0;
                if(json.has("variants")){
                    for(var row:json.getAsJsonObject("variants").entrySet()){
                        var condition=new JsonObject();
                        if(!row.getKey().isEmpty())for(String term:row.getKey().split(",")){
                            var parts=term.split("=",-1);
                            if(parts.length!=2||condition.has(parts[0]))throw new IllegalArgumentException("Invalid variant: "+id+" "+row.getKey());
                            condition.addProperty(parts[0],parts[1]);
                        }
                        if(matches(state,condition)){matching++;models(row.getValue());}
                    }
                    if(matching!=1)throw new IllegalArgumentException("Uncovered or ambiguous variant: "+state);
                }else{
                    for(var part:json.getAsJsonArray("multipart")){
                        var row=part.getAsJsonObject();
                        if(!row.has("when")||matches(state,row.getAsJsonObject("when"))){matching++;models(row.get("apply"));}
                    }
                    if(matching==0)throw new IllegalArgumentException("Uncovered multipart state: "+state);
                }
            }
            futures.add(DataProvider.saveStable(output,json,paths.json(id)));
        });
        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }
    private boolean matches(BlockState state,JsonObject condition){
        boolean result=true;
        for(var row:condition.entrySet()){
            if(row.getKey().equals("OR")||row.getKey().equals("AND")){
                var checks=new ArrayList<Boolean>();for(var child:row.getValue().getAsJsonArray())checks.add(matches(state,child.getAsJsonObject()));
                if(checks.isEmpty())throw new IllegalArgumentException("Empty compound blockstate condition");
                result &= row.getKey().equals("OR")?checks.stream().anyMatch(Boolean::booleanValue):checks.stream().allMatch(Boolean::booleanValue);
            }else{
                var property=state.getBlock().getStateDefinition().getProperty(row.getKey());
                if(property==null)throw new IllegalArgumentException("Unknown property "+row.getKey()+" on "+state.getBlock());
                String actual=value(state,property);boolean accepted=false;
                for(String candidate:row.getValue().getAsString().split("\\|",-1)){
                    if(property.getValue(candidate).isEmpty())throw new IllegalArgumentException("Unknown property value "+candidate+" on "+state.getBlock());
                    accepted|=candidate.equals(actual);
                }
                result &= accepted;
            }
        }
        return result;
    }
    private static <T extends Comparable<T>> String value(BlockState state,Property<T> property){return property.getName(state.getValue(property));}
    private void models(JsonElement value){
        if(value.isJsonArray()){
            if(value.getAsJsonArray().isEmpty())throw new IllegalArgumentException("Empty blockstate model choice");
            for(var item:value.getAsJsonArray())models(item);return;
        }
        var object=value.getAsJsonObject();var id=ResourceLocation.parse(object.get("model").getAsString());
        if(!existing.exists(id,PackType.CLIENT_RESOURCES,".json","models"))throw new IllegalArgumentException("Missing authored model "+id);
        for(String axis:List.of("x","y"))if(object.has(axis)&&Math.floorMod(object.get(axis).getAsInt(),90)!=0)throw new IllegalArgumentException("Invalid quarter-turn rotation for "+id);
        if(object.has("weight")&&object.get("weight").getAsInt()<1)throw new IllegalArgumentException("Nonpositive model weight "+id);
    }
    @Override public String getName(){return "Earth's Core exhaustive authored block states";}
}
