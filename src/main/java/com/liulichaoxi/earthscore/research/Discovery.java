package com.liulichaoxi.earthscore.research;

import com.liulichaoxi.earthscore.geology.*;
public enum Discovery {
    DEEP_CRUST,MANTLE,TRANSITION,LOWER_MANTLE,OUTER_CORE,INNER_CORE,EARTH_CENTER;
    public String key(){return "research.earths_core."+name().toLowerCase(java.util.Locale.ROOT);}
    public static double threshold(Discovery discovery,GeologicalColumn column){return switch(discovery){
        case DEEP_CRUST->5000;case MANTLE->column.province().mohoDepthMetres();case TRANSITION->EarthProfile.TRANSITION_TOP;
        case LOWER_MANTLE->EarthProfile.LOWER_MANTLE_TOP;case OUTER_CORE->EarthProfile.OUTER_CORE_TOP;
        case INNER_CORE->EarthProfile.INNER_CORE_TOP;case EARTH_CENTER->EarthProfile.RADIUS;
    };}
}
