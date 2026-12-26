package com.liulichaoxi.earthscore.geology;
/** Identity and volume are shared by all boreholes intersecting the reservoir in its 512-block cell. */
public record Reservoir(String id, FluidKind fluid, int topMetres, int bottomMetres, long initialVolumeMb) {
    public boolean contains(double depth) { return depth >= topMetres && depth <= bottomMetres; }
}
