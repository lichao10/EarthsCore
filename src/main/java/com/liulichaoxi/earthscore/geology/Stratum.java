package com.liulichaoxi.earthscore.geology;
public record Stratum(double topMetres, double bottomMetres, RockType rock) {
    public Stratum {
        if (topMetres < 0 || bottomMetres <= topMetres) throw new IllegalArgumentException("Invalid stratum interval");
    }
    public boolean contains(double depth) { return depth >= topMetres && depth < bottomMetres; }
}
