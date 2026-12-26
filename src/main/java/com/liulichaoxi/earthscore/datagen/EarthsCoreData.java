package com.liulichaoxi.earthscore.datagen;

import com.liulichaoxi.earthscore.EarthsCore;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import net.minecraft.core.registries.Registries;

/** Opt-in build tooling. The complete datagen package is excluded from distributed jars. */
@EventBusSubscriber(modid = EarthsCore.MODID)
public final class EarthsCoreData {
    @SubscribeEvent public static void gather(GatherDataEvent event){
        var definitions=new DefinitionCatalog();
        if(event.includeServer())event.createDatapackRegistryObjects(EarthsCoreWorldgen.builder(definitions));
        if(event.includeServer())event.addProvider(new EarthsCoreRecipes(event.getGenerator().getPackOutput(),event.getLookupProvider(),definitions));
        if(event.includeServer()){
            var output=event.getGenerator().getPackOutput();var lookup=event.getLookupProvider();var existing=event.getExistingFileHelper();
            event.addProvider(new EarthsCoreLoot(output,lookup,definitions));
            event.addProvider(new EarthsCoreTags<>(output,Registries.BLOCK,lookup,existing,definitions,"block_tags"));
            event.addProvider(new EarthsCoreTags<>(output,Registries.ITEM,lookup,existing,definitions,"item_tags"));
            event.addProvider(new EarthsCoreRigBlueprints(output,definitions));
            event.addProvider(new EarthsCoreAdvancements(output,lookup,definitions));
        }
        if(event.includeClient())for(String locale:java.util.List.of("en_us","zh_cn"))event.addProvider(new EarthsCoreLanguages(event.getGenerator().getPackOutput(),definitions,locale));
        if(event.includeClient())event.addProvider(new EarthsCoreBlockStates(event.getGenerator().getPackOutput(),definitions,event.getExistingFileHelper()));
    }
    private EarthsCoreData(){}
}
