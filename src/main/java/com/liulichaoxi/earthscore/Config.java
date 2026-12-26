package com.liulichaoxi.earthscore;
import net.neoforged.neoforge.common.ModConfigSpec;
public final class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    public static final ModConfigSpec.BooleanValue INFINITE_RESERVOIRS = BUILDER.comment("Finite shared reservoirs are the default.").define("infiniteReservoirs", false);
    public static final ModConfigSpec.DoubleValue DRILL_RATE = BUILDER.comment("Base virtual drilling speed in metres per second.").defineInRange("drillMetresPerSecond", 18.0, 1.0, 100.0);
    public static final ModConfigSpec.IntValue MAX_DEPTH = BUILDER.comment("Phase one virtual depth limit.").defineInRange("maxDepthMetres", 5000, 500, 5000);
    public static final ModConfigSpec.BooleanValue ACCIDENTS = BUILDER.comment("Pressure, casing and temperature failures have warnings.").define("enableAccidents", true);
    public static final ModConfigSpec.BooleanValue DEEP_EXPLORATION=BUILDER.comment("Enable discovery-gated deep engineering after the first 5 km.").define("enableDeepExploration",true);
    public static final ModConfigSpec.IntValue EXPLORATION_LIMIT=BUILDER.comment("Virtual exploration ceiling in metres; independent from the legacy basic rig limit.").defineInRange("explorationLimitMetres",6371000,5000,6371000);
    public static final ModConfigSpec.BooleanValue DRILL_PIPE_REQUIRED=BUILDER.comment("Consume drill-pipe supplies from the nearby controller. Legacy wells retain deployed pipes.").define("requireDrillPipe",true);
    public static final ModConfigSpec.BooleanValue INDUCED_SEISMICITY=BUILDER.comment("Over-injection causes monitored warnings and well damage, never random block explosions.").define("inducedSeismicity",true);
    public static final ModConfigSpec.DoubleValue FE_MULTIPLIER=BUILDER.defineInRange("feConsumptionMultiplier",1.0,.1,10);
    public static final ModConfigSpec.DoubleValue SURVEY_ACCURACY=BUILDER.defineInRange("surveyAccuracyMultiplier",1.0,.5,1.5);
    public static final ModConfigSpec.BooleanValue RESEARCH_REQUIRED=BUILDER.define("requireEngineeringDiscovery",true);
    public static final ModConfigSpec.IntValue NEW_WORLD_GENERATION=BUILDER.comment("Fixed when a brand-new world first loads; existing worlds retain their stored version.").defineInRange("newWorldGeologyVersion",2,1,2);
    public static final ModConfigSpec.IntValue NEW_WORLD_DEEP_CRUST=BUILDER.comment("Virtual rock types below 5 km and above the local Moho. Only brand-new version-2 worlds select this value; existing worlds without a stored sub-version retain legacy rock types.").defineInRange("newWorldDeepCrustVersion",2,1,2);
    public static final ModConfigSpec.BooleanValue REGIONAL_ORE_BONUS=BUILDER.comment("Additional province-aware veins in newly generated chunks of version-2 worlds. Base ore placements are retained.").define("regionalOreBonuses",true);
    public static final java.util.Map<String,ModConfigSpec.BooleanValue> MINERAL_GENERATION=new java.util.LinkedHashMap<>();
    static{BUILDER.push("mineralGeneration");for(String mineral:java.util.List.of("bauxite","cassiterite","galena","sphalerite","pentlandite","chromite","wolframite","molybdenite"))MINERAL_GENERATION.put(mineral,BUILDER.define(mineral,true));BUILDER.pop();}
    public static final ModConfigSpec SPEC = BUILDER.build();
    private Config() {}
}
