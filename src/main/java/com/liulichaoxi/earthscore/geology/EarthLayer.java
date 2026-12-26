package com.liulichaoxi.earthscore.geology;

public enum EarthLayer {
    CRUST, UPPER_MANTLE, TRANSITION_ZONE, LOWER_MANTLE, OUTER_CORE, INNER_CORE;
    public String key(){return "geology.earths_core.layer."+name().toLowerCase(java.util.Locale.ROOT);}
    public boolean liquid(){return this==OUTER_CORE;}
}
