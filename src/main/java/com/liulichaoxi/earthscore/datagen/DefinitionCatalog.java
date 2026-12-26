package com.liulichaoxi.earthscore.datagen;

import com.google.gson.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.resources.ResourceLocation;

/** Authoring definitions belong to the development checkout, never a published resource pack. */
final class DefinitionCatalog {
    private final Path directory;
    DefinitionCatalog(){
        var configured=System.getProperty("earths_core.datagenDefinitions");
        if(configured==null||configured.isBlank())throw new IllegalStateException("Use the configured dev.ps1 data run; no definition directory was supplied");
        directory=Path.of(configured).toAbsolutePath().normalize();
        if(!Files.isDirectory(directory))throw new IllegalStateException("No authoring definitions: "+directory);
    }
    SortedMap<ResourceLocation,JsonObject> entries(String file){
        if(!file.matches("[a-z_]+"))throw new IllegalArgumentException("Unsupported definition category");
        var path=directory.resolve(file+".json");var result=new TreeMap<ResourceLocation,JsonObject>();
        try(var reader=Files.newBufferedReader(path)){
            var root=JsonParser.parseReader(reader).getAsJsonObject();
            for(var row:root.entrySet()){
                var id=ResourceLocation.parse(row.getKey().contains(":")?row.getKey():"earths_core:"+row.getKey());
                if(result.putIfAbsent(id,row.getValue().getAsJsonObject().deepCopy())!=null)throw new IllegalArgumentException("Duplicate definition "+id);
            }
        }catch(IOException|JsonParseException failure){throw new IllegalStateException("Cannot read authoring definitions: "+path,failure);}
        return Collections.unmodifiableSortedMap(result);
    }
    JsonObject baseline(){
        var path=directory.getParent().resolve("compatibility/baseline-0.14.json");
        try(var reader=Files.newBufferedReader(path)){return JsonParser.parseReader(reader).getAsJsonObject();}
        catch(IOException|JsonParseException failure){throw new IllegalStateException("Cannot read the independently captured signed baseline",failure);}
    }
    JsonObject changes(){
        var path=directory.getParent().resolve("compatibility/reviewed-changes.json");
        try(var reader=Files.newBufferedReader(path)){return JsonParser.parseReader(reader).getAsJsonObject();}
        catch(IOException|JsonParseException failure){throw new IllegalStateException("Cannot read the explicit reviewed data changes",failure);}
    }
}
