package com.liulichaoxi.earthscore.client;

import com.liulichaoxi.earthscore.survey.SurveyMethod;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import java.util.Locale;

/** Formats only observed evidence supplied by the server. */
public final class SurveyText {
    public static Component value(SurveyMethod method,int estimate,int uncertainty){
        return Component.translatable("gui.earths_core.survey_value."+method.name().toLowerCase(Locale.ROOT),number(estimate,method.scale()),number(uncertainty,method.scale()));
    }
    private static String number(int value,int scale){return scale==1?String.valueOf(value):String.format(Locale.ROOT,"%.1f",value/(double)scale);}
    public static Component value(CompoundTag record){try{return value(SurveyMethod.valueOf(record.getString("method")),record.getInt("estimate"),record.getInt("uncertainty"));}catch(IllegalArgumentException ignored){return Component.translatable("gui.earths_core.unknown");}}
    public static Component method(CompoundTag record){return Component.translatable("survey.earths_core.method."+record.getString("method").toLowerCase(Locale.ROOT));}
    public static Component metadata(CompoundTag record){
        return Component.translatable("gui.earths_core.survey_metadata",Component.translatable("block.earths_core."+record.getString("source")),record.getInt("minX"),record.getInt("maxX"),record.getInt("minZ"),record.getInt("maxZ"),record.getInt("minDepth"),record.getInt("maxDepth"),record.getInt("confidence"),record.getInt("interference"),record.getLong("time")/20,record.getInt("generationVersion"));
    }
    private SurveyText(){}
}
