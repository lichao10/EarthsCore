package com.liulichaoxi.earthscore.research;

import com.liulichaoxi.earthscore.geology.RockType;
import com.liulichaoxi.earthscore.world.DeepLayer;
import java.util.*;

public enum ScientificProjectType {
    CRUST_SURVEY,MOHO_PROJECT,THERMAL_PROJECT,MANTLE_ENGINEERING,INNER_CORE_EXPEDITION,EARTH_ARCHIVE,WELL_CONTROL,HYDROCARBON_PROJECT;
    public static final int ORIGINAL_REQUIREMENTS_VERSION=1;
    // These are a historical catalogue, not all values of an extensible registry or enum.
    private static final List<RockType> ORIGINAL_ARCHIVE_ROCKS=List.of(
            RockType.SANDSTONE,RockType.SHALE,RockType.LIMESTONE,RockType.GRANITE,
            RockType.PERIDOTITE,RockType.RINGWOODITE,RockType.BRIDGMANITE,
            RockType.LIQUID_IRON_NICKEL,RockType.IRON_NICKEL,RockType.BASALT,
            RockType.GNEISS,RockType.SCHIST,RockType.ECLOGITE,
            RockType.FERROPERICLASE,RockType.POST_PEROVSKITE);
    private static final List<ScientificProjectType> ORIGINAL_ARCHIVE_PROJECTS=List.of(
            CRUST_SURVEY,MOHO_PROJECT,THERMAL_PROJECT,MANTLE_ENGINEERING,INNER_CORE_EXPEDITION);
    private static final List<DeepLayer> ORIGINAL_ARCHIVE_REALMS=List.of(
            DeepLayer.MANTLE,DeepLayer.LOWER_MANTLE,DeepLayer.OUTER_CORE,DeepLayer.INNER_CORE);
    public String id(){return name().toLowerCase(java.util.Locale.ROOT);}
    public String key(){return "science.earths_core.type."+id();}
    public boolean channelRequired(){return this==MANTLE_ENGINEERING||this==INNER_CORE_EXPEDITION;}
    /** All current project types, including newly planned Earth Archives, remain reachable in old worlds. */
    public int initialRequirementsVersion(){return ORIGINAL_REQUIREMENTS_VERSION;}
    public boolean supportsRequirements(int version){return version==ORIGINAL_REQUIREMENTS_VERSION;}
    private static void requireOriginal(int version){if(version!=ORIGINAL_REQUIREMENTS_VERSION)throw new IllegalArgumentException("Unsupported scientific requirements version: "+version);}
    public static List<RockType> archiveRocks(int version){requireOriginal(version);return ORIGINAL_ARCHIVE_ROCKS;}
    public static List<ScientificProjectType> archiveProjects(int version){requireOriginal(version);return ORIGINAL_ARCHIVE_PROJECTS;}
    public static List<DeepLayer> archiveRealms(int version){requireOriginal(version);return ORIGINAL_ARCHIVE_REALMS;}
    /** Future regional results need an explicit reachable catalogue; appending content never upgrades V1. */
    public Map<String,Integer> goalRequirements(int version){
        requireOriginal(version);
        return switch(this){
            case CRUST_SURVEY->Map.of("four_methods",4,"sedimentary_analysis",1,"basement_analysis",1);
            case MOHO_PROJECT->Map.of("moho_methods",2,"rated_moho_well",1,"moho_mantle_core",1);
            case THERMAL_PROJECT->Map.of("thermal_production",1000,"heat_exchange",1000,"turbine_generation",90000,"working_water_return",1000,"thermal_analysis",1);
            case MANTLE_ENGINEERING->Map.of("field_peridotite",1,"received_peridotite",1,"field_ringwoodite",1,"received_ringwoodite",1,"field_bridgmanite",1,"received_bridgmanite",1,"phase_material_experiment",1,"core_shield_experiment",1);
            case INNER_CORE_EXPEDITION->Map.of("received_liquid_core",1,"received_solid_core",1,"received_center",1,"liquid_core_analysis",1,"solid_core_analysis",1,"survival_center_visit",1,"received_inner_base",1);
            case WELL_CONTROL->Map.of("controlled_metres",500,"controlled_cycles",8,"rated_control_completion",1,"control_analysis",1);
            case HYDROCARBON_PROJECT->Map.of("hydrocarbon_production",1000,"hydrocarbon_separation",1000,"hydrocarbon_generation",12000,"hydrocarbon_analysis",1);
            case EARTH_ARCHIVE->{
                var goals=new LinkedHashMap<String,Integer>();
                for(var prerequisite:archiveProjects(version))goals.put("certified_"+prerequisite.id(),1);
                goals.put("all_field_rocks",archiveRocks(version).size());
                goals.put("four_survival_realms",archiveRealms(version).size());
                yield Collections.unmodifiableMap(goals);
            }
        };
    }
    public int goalCount(){return goalCount(ORIGINAL_REQUIREMENTS_VERSION);}
    public int goalCount(int version){return goalRequirements(version).size();}
}
