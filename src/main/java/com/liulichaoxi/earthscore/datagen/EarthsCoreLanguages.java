package com.liulichaoxi.earthscore.datagen;

import com.liulichaoxi.earthscore.EarthsCore;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.common.data.LanguageProvider;

/** Text remains editable as bilingual authoring data; native LanguageProvider rejects repeated output keys. */
final class EarthsCoreLanguages extends LanguageProvider {
    private final DefinitionCatalog definitions;
    private final String locale;
    EarthsCoreLanguages(PackOutput output,DefinitionCatalog definitions,String locale){
        super(output,EarthsCore.MODID,locale);this.definitions=definitions;this.locale=locale;
    }
    @Override protected void addTranslations(){
        var pairs=definitions.entries("languages");
        var first=pairs.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(EarthsCore.MODID,"en_us"));
        var second=pairs.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(EarthsCore.MODID,"zh_cn"));
        if(first==null||second==null||!first.keySet().equals(second.keySet()))throw new IllegalArgumentException("Bilingual keys must match");
        var language=pairs.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(EarthsCore.MODID,locale));
        language.entrySet().forEach(row->{
            if(!row.getValue().isJsonPrimitive()||!row.getValue().getAsJsonPrimitive().isString())throw new IllegalArgumentException("Translation must be text: "+row.getKey());
            String value=row.getValue().getAsString();if(value.contains("\\n"))throw new IllegalArgumentException("Literal escaped newline: "+row.getKey());
            add(row.getKey(),value);
        });
    }
}
