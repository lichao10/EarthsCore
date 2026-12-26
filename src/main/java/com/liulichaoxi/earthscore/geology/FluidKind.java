package com.liulichaoxi.earthscore.geology;
public enum FluidKind {
    OIL, NATURAL_GAS, HOT_WATER,CORE_MELT,FORMATION_WATER,BRINE,WELL_FLUID,STEAM,EXHAUST_STEAM;
    public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
    public String translationKey() { return "fluid.earths_core." + id(); }
}
