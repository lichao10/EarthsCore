package com.liulichaoxi.earthscore.survey;
import net.minecraft.nbt.CompoundTag;
public record SurveyRecord(int confidence, long surveyedAt) {
    public CompoundTag save() { CompoundTag t = new CompoundTag(); t.putInt("confidence", confidence); t.putLong("time", surveyedAt); return t; }
    public static SurveyRecord load(CompoundTag t) { return new SurveyRecord(Math.clamp(t.getInt("confidence"), 0, 100), t.getLong("time")); }
}
