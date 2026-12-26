package com.liulichaoxi.earthscore.drilling;
public enum WellMode { DRILL, PRODUCTION, INJECTION;
    public String key() { return "well.earths_core.mode." + name().toLowerCase(java.util.Locale.ROOT); }
}
