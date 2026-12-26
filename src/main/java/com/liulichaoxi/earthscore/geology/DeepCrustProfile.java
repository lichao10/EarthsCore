package com.liulichaoxi.earthscore.geology;

import java.util.ArrayList;
import java.util.List;

/** Pure, static virtual lithology. It neither generates physical blocks nor stores unexplored geology. */
public record DeepCrustProfile(int version, double middleTopMetres, double lowerTopMetres, List<Stratum> strata) {
    public static final int LEGACY_VERSION = 1, REGIONAL_VERSION = 2;
    private static final double[] MIDDLE = {.29, .36, .24, .25, .32};
    private static final double[] LOWER = {.71, .76, .62, .65, .73};

    public DeepCrustProfile {
        requireVersion(version);
        strata = List.copyOf(strata);
        if (strata.isEmpty() || strata.size() > 8) throw new IllegalArgumentException("Invalid deep-crust intervals");
        double last = GeologyGenerator.MVP_DEPTH;
        for (var bed : strata) {
            if (!Double.isFinite(bed.topMetres()) || !Double.isFinite(bed.bottomMetres())
                || bed.rock() == null || bed.topMetres() != last)
                throw new IllegalArgumentException("Deep-crust intervals must be finite and continuous");
            last = bed.bottomMetres();
        }
        if (!Double.isFinite(middleTopMetres) || !Double.isFinite(lowerTopMetres)
            || middleTopMetres < GeologyGenerator.MVP_DEPTH || middleTopMetres > lowerTopMetres || lowerTopMetres > last)
            throw new IllegalArgumentException("Invalid deep-crust contacts");
        if (version == REGIONAL_VERSION && (middleTopMetres - GeologyGenerator.MVP_DEPTH < 500
            || lowerTopMetres - middleTopMetres < 500 || last - lowerTopMetres < 500))
            throw new IllegalArgumentException("Regional crust requires separated contacts");
    }

    public static int requireVersion(int version) {
        if (version != LEGACY_VERSION && version != REGIONAL_VERSION)
            throw new IllegalArgumentException("Unsupported deep-crust generation: " + version);
        return version;
    }

    public static DeepCrustProfile legacy(double mohoDepthMetres) {
        return new DeepCrustProfile(LEGACY_VERSION, mohoDepthMetres, mohoDepthMetres,
            List.of(new Stratum(GeologyGenerator.MVP_DEPTH, mohoDepthMetres, RockType.GRANITE)));
    }

    /** Uses the unchanged V2 province weights, not an independent random roll for each GeoCell. */
    public static DeepCrustProfile regional(long seed, GeologicalColumn shallow) {
        if (shallow.generationVersion() != 2) throw new IllegalArgumentException("Regional deep crust requires geology V2");
        int x = shallow.x(), z = shallow.z();
        double moho = shallow.province().mohoDepthMetres(), span = moho - GeologyGenerator.MVP_DEPTH;
        double[] weights = TectonicGeology.provinceWeights(seed, x, z);
        double middleFraction = 0, lowerFraction = 0;
        for (int i = 0; i < weights.length; i++) {
            middleFraction += weights[i] * MIDDLE[i];
            lowerFraction += weights[i] * LOWER[i];
        }
        middleFraction += .06 * (GeologyGenerator.noise(seed + 0xD1431L, x, z, 2048) - .5);
        lowerFraction += .08 * (GeologyGenerator.noise(seed + 0xD1437L, x, z, 3072) - .5);
        double offset = shallow.fault().layerOffsetMetres() * .25;
        double middle = Math.clamp(GeologyGenerator.MVP_DEPTH + span * middleFraction + offset,
            GeologyGenerator.MVP_DEPTH + 500, moho - 1000);
        double lower = Math.clamp(GeologyGenerator.MVP_DEPTH + span * lowerFraction + offset,
            middle + 500, moho - 500);

        // Facies contacts are contours of continuous regional fields. Their depths do not reset at province labels.
        double mafic = weights[2] + weights[3], orogenic = weights[4];
        RockType middleRock = mafic > .42 ? RockType.GABBRO : orogenic > .55 ? RockType.SCHIST : RockType.GNEISS;
        RockType lowerRock = orogenic > .55 && moho > 36_000 ? RockType.ECLOGITE
            : mafic > .64 ? RockType.GABBRO : RockType.GRANULITE;
        var layers = new ArrayList<Stratum>();
        layers.add(new Stratum(GeologyGenerator.MVP_DEPTH, middle, shallow.rockAt(GeologyGenerator.MVP_DEPTH)));
        layers.add(new Stratum(middle, lower, middleRock));
        layers.add(new Stratum(lower, moho, lowerRock));

        // A finite solid mafic sill tapers to zero thickness at its smooth regional envelope.
        double strength = Math.max(0, (mafic - .20) / .80)
            * (.35 + .65 * GeologyGenerator.noise(seed + 0xD1441L, x, z, 2048));
        double centre = GeologyGenerator.MVP_DEPTH + span * (.20 + .12 * GeologyGenerator.noise(seed + 0xD1447L, x, z, 3072));
        double halfWidth = span * .065 * strength;
        double sillTop = Math.max(GeologyGenerator.MVP_DEPTH + 500, centre - halfWidth);
        double sillBottom = Math.min(lower - 500, centre + halfWidth);
        if (sillTop < sillBottom) layers = replace(layers, sillTop, sillBottom, RockType.GABBRO);
        return new DeepCrustProfile(REGIONAL_VERSION, middle, lower, layers);
    }

    private static ArrayList<Stratum> replace(List<Stratum> beds, double top, double bottom, RockType rock) {
        var result = new ArrayList<Stratum>();
        for (var bed : beds) {
            if (bed.bottomMetres() <= top || bed.topMetres() >= bottom) result.add(bed);
            else {
                if (bed.topMetres() < top) result.add(new Stratum(bed.topMetres(), top, bed.rock()));
                result.add(new Stratum(Math.max(bed.topMetres(), top), Math.min(bed.bottomMetres(), bottom), rock));
                if (bed.bottomMetres() > bottom) result.add(new Stratum(bottom, bed.bottomMetres(), bed.rock()));
            }
        }
        // Adjacent equal facies are one bed, including where the sill crosses a main contact.
        var merged = new ArrayList<Stratum>();
        for (var bed : result) {
            if (!merged.isEmpty() && merged.getLast().rock() == bed.rock()) {
                var previous = merged.removeLast();
                merged.add(new Stratum(previous.topMetres(), bed.bottomMetres(), bed.rock()));
            } else merged.add(bed);
        }
        return merged;
    }

    public double mohoDepthMetres() { return strata.getLast().bottomMetres(); }

    /** The caller selects the crust interval; Moho itself belongs to the existing mantle profile. */
    public RockType rockAt(double depth) {
        if (!Double.isFinite(depth) || depth < GeologyGenerator.MVP_DEPTH || depth >= mohoDepthMetres())
            throw new IllegalArgumentException("Depth outside deep crust");
        return strata.stream().filter(bed -> bed.contains(depth)).findFirst().orElseThrow().rock();
    }
}
