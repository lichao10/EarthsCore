package com.liulichaoxi.earthscore.geology;
import java.util.List;
import java.util.ArrayList;
import java.util.Optional;
/** Pure, versioned generation: smooth fields replace independent per-block random rolls. */
public final class GeologyGenerator {
    public static final int MVP_DEPTH = 5000;
    public static final int GENERATION_VERSION = 2;
    public static final int RESERVOIR_CELL_SIZE = 512;
    private GeologyGenerator() {}
    public static GeologicalColumn generate(long seed, int x, int z) {
        double basin = noise(seed ^ 0x9e3779b97f4a7c15L, x, z, 2048);
        double heat = noise(seed ^ 0x5DEECE66DL, x, z, 1536);
        GeoProvinceType type = heat > 0.69 ? GeoProvinceType.GEOTHERMAL_ANOMALY
                : basin > 0.46 ? GeoProvinceType.SEDIMENTARY_BASIN : GeoProvinceType.CONTINENTAL_CRUST;
        GeoProvince province = new GeoProvince(type, 27000 + 16000 * noise(seed + 4, x, z, 4096), 44 + 112 * heat * heat);
        GeoCell cell = new GeoCell(Math.floorDiv(x, 128), Math.floorDiv(z, 128),
                0.18 + 0.66 * noise(seed + 5, x, z, 256), 1.05 + 0.17 * noise(seed + 6, x, z, 512), 22 + heat * heat * 58);
        double a = Math.rint(100 + 540 * noise(seed + 11, x, z, 512));
        double b = Math.rint(a + 180 + 1300 * basin);
        double c = Math.rint(b + 200 + 1100 * noise(seed + 13, x, z, 1024));
        List<Stratum> strata = List.of(new Stratum(0, a, RockType.SANDSTONE), new Stratum(a, b, RockType.SHALE),
                new Stratum(b, c, RockType.LIMESTONE), new Stratum(c, MVP_DEPTH, RockType.GRANITE));
        Optional<Reservoir> reservoir = reservoir(seed, x, z);
        if (reservoir.isPresent() && reservoir.get().fluid() != FluidKind.HOT_WATER) {
            Reservoir r = reservoir.get();
            List<Stratum> sedimentaryBed = new ArrayList<>();
            for (Stratum layer : strata) {
                double top = layer.topMetres(), bottom = layer.bottomMetres();
                double roof = r.topMetres() - 80, floor = r.bottomMetres();
                if (bottom <= roof || top >= floor) sedimentaryBed.add(layer);
                else {
                    if (top < roof) sedimentaryBed.add(new Stratum(top, roof, layer.rock()));
                    if (Math.max(top, roof) < Math.min(bottom, r.topMetres())) sedimentaryBed.add(new Stratum(Math.max(top, roof), Math.min(bottom, r.topMetres()), RockType.SHALE));
                    if (Math.max(top, r.topMetres()) < Math.min(bottom, floor)) sedimentaryBed.add(new Stratum(Math.max(top, r.topMetres()), Math.min(bottom, floor), RockType.SANDSTONE));
                    if (bottom > floor) sedimentaryBed.add(new Stratum(floor, bottom, layer.rock()));
                }
            }
            strata = List.copyOf(sedimentaryBed);
        }
        return new GeologicalColumn(x, z, province, cell, strata, reservoir);
    }
    /** Explicit generations keep legacy callers deterministic; world callers select their saved version. */
    public static GeologicalColumn generate(long seed,int x,int z,int version){return switch(version){case 1->generate(seed,x,z);case 2->TectonicGeology.generate(seed,x,z);default->throw new IllegalArgumentException("Unsupported geology generation");};}
    /** An independent opt-in sub-version never changes shallow geology, reservoirs, temperatures or pressures. */
    public static GeologicalColumn generate(long seed,int x,int z,int version,int deepCrustVersion){
        DeepCrustProfile.requireVersion(deepCrustVersion);
        if(version!=2&&deepCrustVersion!=DeepCrustProfile.LEGACY_VERSION)throw new IllegalArgumentException("Regional deep crust requires geology V2");
        var shallow=generate(seed,x,z,version);
        if(deepCrustVersion==DeepCrustProfile.LEGACY_VERSION)return shallow;
        return new GeologicalColumn(x,z,shallow.province(),shallow.cell(),shallow.strata(),shallow.reservoir(),shallow.fault(),
            version,deepCrustVersion,DeepCrustProfile.regional(seed,shallow));
    }
    private static Optional<Reservoir> reservoir(long seed, int x, int z) {
        int cx = Math.floorDiv(x, RESERVOIR_CELL_SIZE), cz = Math.floorDiv(z, RESERVOIR_CELL_SIZE);
        double centerX = (double) cx * RESERVOIR_CELL_SIZE + 256, centerZ = (double) cz * RESERVOIR_CELL_SIZE + 256;
        double basin = noise(seed ^ 0x9e3779b97f4a7c15L, centerX, centerZ, 2048);
        double heat = noise(seed ^ 0x5DEECE66DL, centerX, centerZ, 1536);
        double chance = unit(hash(seed + 29, cx, cz));
        FluidKind kind;
        if (heat > 0.63 && chance < 0.75) kind = FluidKind.HOT_WATER;
        else if (basin > 0.46 && chance < 0.67) kind = chance < 0.32 ? FluidKind.OIL : FluidKind.NATURAL_GAS;
        else return Optional.empty();
        int top = 550 + (int) (unit(hash(seed + 31, cx, cz)) * 3400);
        int bottom = top + 120 + (int) (unit(hash(seed + 33, cx, cz)) * 300);
        long volume = 600_000 + (long) (unit(hash(seed + 35, cx, cz)) * 1_400_000);
        return Optional.of(new Reservoir("v1:" + cx + ":" + cz + ":" + kind.id(), kind, top, bottom, volume));
    }
    public static double noise(long seed, double x, double z, int scale) {
        double gx = x / scale, gz = z / scale;
        long ix = (long) Math.floor(gx), iz = (long) Math.floor(gz);
        double tx = smooth(gx - ix), tz = smooth(gz - iz);
        return lerp(lerp(unit(hash(seed, ix, iz)), unit(hash(seed, ix + 1, iz)), tx),
                lerp(unit(hash(seed, ix, iz + 1)), unit(hash(seed, ix + 1, iz + 1)), tx), tz);
    }
    private static double smooth(double t) { return t * t * (3 - 2 * t); }
    private static double lerp(double a, double b, double t) { return a + (b - a) * t; }
    private static double unit(long value) { return (value >>> 11) * 0x1.0p-53; }
    private static long hash(long seed, long x, long z) {
        long n = seed ^ (x * 0x632BE59BD9B4E019L) ^ (z * 0x9E3779B97F4A7C15L);
        n = (n ^ (n >>> 30)) * 0xbf58476d1ce4e5b9L;
        n = (n ^ (n >>> 27)) * 0x94d049bb133111ebL;
        return n ^ (n >>> 31);
    }
}
