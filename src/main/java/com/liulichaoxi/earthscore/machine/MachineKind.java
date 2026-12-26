package com.liulichaoxi.earthscore.machine;

public enum MachineKind {
    WELLHEAD,
    DRILL_CONTROLLER,
    SEISMOMETER,
    FUEL_GENERATOR,
    MUD_PUMP,
    COOLING_UNIT,
    GEOTHERMAL_GENERATOR,
    ENGINEERING_CONSOLE,
    FE_CABLE,
    FLUID_PIPE,
    ITEM_PIPE,
    TURBINE_GENERATOR,
    ACTIVE_COOLER,
    WELL_STABILIZER,
    PLASMA_DRIVE,
    GEOPHYSICAL_SCANNER,
    DESCENT_CAPSULE,
    LIFE_SUPPORT_STATION,
    ELECTRIC_FURNACE,
    REFINERY,
    ALLOY_FURNACE,
    METAL_WORKER,
    BATTERY,
    STORAGE_TANK,
    SEISMIC_SOURCE,
    SURVEY_STATION,
    GEOLOGICAL_TERMINAL,
    CORE_ANALYZER,
    HPHT_PRESS,
    PUMPJACK,
    GAS_SEPARATOR,
    STIMULATION_PUMP,
    PRODUCTION_WELLHEAD,
    INJECTION_WELLHEAD,
    HEAT_EXCHANGER,
    STEAM_TURBINE,
    COOLING_TOWER,
    GRAVIMETER,
    MAGNETOMETER,
    ELECTROMAGNETIC_SURVEYOR,
    PROBE_LAUNCHER,
    MISSION_CONTROL,
    DEEP_RELAY,
    DEEP_OBSERVATORY,
    HABITAT_CONTROLLER,
    PRESSURE_FEEDTHROUGH,
    ROVER_DOCK,
    DEEP_CARGO_PORT,
    WELL_LOGGER,
    COMPLETION_MANIFOLD,
    CORE_MINER;

    public String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    public boolean energySource() {
        return this == FUEL_GENERATOR
                || this == GEOTHERMAL_GENERATOR
                || this == TURBINE_GENERATOR
                || this == STEAM_TURBINE
                || this == BATTERY
                || this == PRESSURE_FEEDTHROUGH;
    }

    public boolean energySink() {
        return !conduit()
                && this != FUEL_GENERATOR
                && this != GEOTHERMAL_GENERATOR
                && this != TURBINE_GENERATOR
                && this != STEAM_TURBINE
                && this != DRILL_CONTROLLER
                && this != STORAGE_TANK;
    }

    public boolean wellhead() {
        return this == WELLHEAD || this == PRODUCTION_WELLHEAD || this == INJECTION_WELLHEAD;
    }

    public boolean thermalPlant() {
        return this == HEAT_EXCHANGER
                || this == STEAM_TURBINE
                || this == COOLING_TOWER
                || this == GAS_SEPARATOR;
    }

    public boolean surveyInstrument() {
        return this == GRAVIMETER || this == MAGNETOMETER || this == ELECTROMAGNETIC_SURVEYOR;
    }

    public boolean telemetry() {
        return this == PROBE_LAUNCHER
                || this == MISSION_CONTROL
                || this == DEEP_RELAY
                || this == DEEP_OBSERVATORY
                || this == HABITAT_CONTROLLER
                || this == ROVER_DOCK
                || this == DEEP_CARGO_PORT;
    }

    public boolean processing() {
        return this == REFINERY
                || this == ALLOY_FURNACE
                || this == METAL_WORKER
                || this == HPHT_PRESS;
    }

    public boolean recipeMachine() {
        return processing() || this == ELECTRIC_FURNACE || this == CORE_ANALYZER;
    }

    public boolean batchMachine() {
        return recipeMachine() || this == CORE_MINER;
    }

    public boolean conduit() {
        return this == FE_CABLE || this == FLUID_PIPE || this == ITEM_PIPE;
    }
}
