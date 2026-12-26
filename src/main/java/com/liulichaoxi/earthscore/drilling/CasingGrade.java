package com.liulichaoxi.earthscore.drilling;

import com.liulichaoxi.earthscore.registry.ModContent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Ratings describe this virtual engineering model, including clearly-labelled future supports. */
public enum CasingGrade {
    BASIC(500,450,80),PRESSURE(5000,1300,6000),THERMAL(250000,1900,50000),
    MANTLE(750000,4800,160000),CORE(1000000,7000,400000),LEGACY(6371000,7000,400000);
    private final int coverage,temperature,pressure;
    CasingGrade(int coverage,int temperature,int pressure){this.coverage=coverage;this.temperature=temperature;this.pressure=pressure;}
    public int coverage(){return coverage;}public int temperature(){return temperature;}public int pressure(){return pressure;}
    public String id(){return name().toLowerCase(java.util.Locale.ROOT);}
    public String key(){return "casing.earths_core."+id();}
    public Item item(){return switch(this){case BASIC->ModContent.CASING.get();case PRESSURE->ModContent.PRESSURE_CASING.get();case THERMAL->ModContent.THERMAL_CASING.get();case MANTLE->ModContent.MANTLE_CASING.get();case CORE->ModContent.CORE_CASING.get();case LEGACY->ModContent.CASING.get();};}
    public static CasingGrade of(ItemStack stack){for(var grade:values())if(grade!=LEGACY&&stack.is(grade.item()))return grade;return null;}
}
