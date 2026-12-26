package com.liulichaoxi.earthscore.geology;
public enum RockType {
    SANDSTONE(1.0), SHALE(0.8), LIMESTONE(1.2), GRANITE(2.1),PERIDOTITE(2.5),RINGWOODITE(3.2),BRIDGMANITE(4.0),LIQUID_IRON_NICKEL(1.4),IRON_NICKEL(5.0),
    BASALT(2.4),GNEISS(2.9),SCHIST(2.6),ECLOGITE(3.4),FERROPERICLASE(4.2),POST_PEROVSKITE(4.8),
    GABBRO(2.8),GRANULITE(3.1);
    private final double hardness;
    RockType(double hardness) { this.hardness = hardness; }
    public double hardness() { return hardness; }
    public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
    public String translationKey() { return "geology.earths_core.rock." + id(); }
    public int color(){return switch(this){case SANDSTONE->0xffbfa673;case SHALE->0xff68737b;case LIMESTONE->0xffb9b899;case GRANITE->0xffa78782;case PERIDOTITE->0xff697954;case RINGWOODITE->0xff6077ab;case BRIDGMANITE->0xff807087;case LIQUID_IRON_NICKEL->0xffbc794e;case IRON_NICKEL->0xffa9abad;case BASALT->0xff535d62;case GNEISS->0xffa2a095;case SCHIST->0xff748975;case ECLOGITE->0xff647b67;case FERROPERICLASE->0xffac8971;case POST_PEROVSKITE->0xffa5a0bd;case GABBRO->0xff62706b;case GRANULITE->0xffb28f85;};}
}
