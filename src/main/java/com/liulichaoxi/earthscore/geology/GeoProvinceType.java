package com.liulichaoxi.earthscore.geology;
public enum GeoProvinceType {
    SEDIMENTARY_BASIN, CONTINENTAL_CRUST, GEOTHERMAL_ANOMALY,
    CRATON,RIFT_ZONE,VOLCANIC_PROVINCE,OROGENIC_BELT;
    public String translationKey() { return "geology.earths_core.province." + name().toLowerCase(java.util.Locale.ROOT); }
}
