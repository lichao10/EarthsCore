package com.liulichaoxi.earthscore.datagen;

import com.liulichaoxi.earthscore.drilling.RigBlueprints;
import java.util.ArrayList;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.*;

/** The same parser used by real server reloads validates authored rigs and their registered block references. */
final class EarthsCoreRigBlueprints implements DataProvider {
    private final DefinitionCatalog definitions;
    private final PackOutput.PathProvider paths;
    EarthsCoreRigBlueprints(PackOutput output,DefinitionCatalog definitions){this.definitions=definitions;paths=output.createPathProvider(PackOutput.Target.DATA_PACK,"rig_blueprint");}
    @Override public CompletableFuture<?> run(CachedOutput output){
        var futures=new ArrayList<CompletableFuture<?>>();
        definitions.entries("rig_blueprints").forEach((id,json)->{
            var rig=RigBlueprints.parse(id,json);
            for(var part:rig.parts())if(!BuiltInRegistries.BLOCK.containsKey(part.block()))throw new IllegalArgumentException("Unknown rig block "+part.block());
            futures.add(DataProvider.saveStable(output,json,paths.json(id)));
        });
        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }
    @Override public String getName(){return "Earth's Core validated drilling blueprints";}
}
