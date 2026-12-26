package com.liulichaoxi.earthscore.drilling;

import net.minecraft.nbt.CompoundTag;

/** Only installed supports are persisted; generated lithology is queried when needed. */
public record WellSection(double top,double bottom,CasingGrade grade){
    public WellSection{if(!Double.isFinite(top)||!Double.isFinite(bottom)||top<0||bottom<=top||bottom>6371000)throw new IllegalArgumentException("Invalid well section");}
    public CompoundTag save(){var t=new CompoundTag();t.putDouble("top",top);t.putDouble("bottom",bottom);t.putString("grade",grade.name());return t;}
    public static WellSection load(CompoundTag t){return new WellSection(t.getDouble("top"),t.getDouble("bottom"),CasingGrade.valueOf(t.getString("grade")));}
}
