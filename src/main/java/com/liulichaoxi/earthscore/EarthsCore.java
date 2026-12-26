package com.liulichaoxi.earthscore;

import com.liulichaoxi.earthscore.command.DeepEarthCommands;
import com.liulichaoxi.earthscore.item.*;
import com.liulichaoxi.earthscore.registry.*;
import com.liulichaoxi.earthscore.machine.MachineKind;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.capabilities.*;
import org.slf4j.Logger;

@Mod(EarthsCore.MODID)
public final class EarthsCore {
    public static final String MODID = "earths_core";
    public static final Logger LOGGER = LogUtils.getLogger();
    public EarthsCore(IEventBus bus, ModContainer container) {
        Moditems.register(bus);
        ModContent.register(bus);
        ModFluids.register(bus);
        ModProcessing.register(bus);
        ModGeology.register(bus);
        com.liulichaoxi.earthscore.robotics.ModRovers.register(bus);
        ModCreativeModeTabs.register(bus);
        bus.addListener(EarthsCore::capabilities);
        bus.addListener(com.liulichaoxi.earthscore.menu.ArchiveNetwork::register);
        bus.addListener(com.liulichaoxi.earthscore.logging.KnownSectionNetwork::register);
        bus.addListener(com.liulichaoxi.earthscore.logging.WellLogReportNetwork::register);
        bus.addListener(com.liulichaoxi.earthscore.logging.KnownSectionDocumentNetwork::register);
        bus.addListener(com.liulichaoxi.earthscore.telemetry.RelayResidency::register);
        NeoForge.EVENT_BUS.addListener(DeepEarthCommands::register);
        NeoForge.EVENT_BUS.addListener(com.liulichaoxi.earthscore.world.DeepRealms::hazardTick);
        NeoForge.EVENT_BUS.addListener(com.liulichaoxi.earthscore.survey.GeologicalHammer::sample);
        NeoForge.EVENT_BUS.addListener(com.liulichaoxi.earthscore.geology.GeologyWorlds::load);
        NeoForge.EVENT_BUS.addListener(com.liulichaoxi.earthscore.geology.GeologyWorlds::unload);
        NeoForge.EVENT_BUS.addListener(com.liulichaoxi.earthscore.drilling.RigBlueprints::register);
        NeoForge.EVENT_BUS.addListener(com.liulichaoxi.earthscore.telemetry.TelemetryEvents::tick);
        container.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        LOGGER.info("Earth's Core: geology, survey and engineering initialized");
    }
    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModContent.MACHINE_ENTITY.get(),
                (m, side) -> m.ports.energy(m.kind().energySink() || m.kind().energySource() ? m.energy : null,side));
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModContent.MACHINE_ENTITY.get(), (m, side) ->
                switch (m.kind()) { case WELLHEAD,PRODUCTION_WELLHEAD,INJECTION_WELLHEAD,HEAT_EXCHANGER,STEAM_TURBINE,COOLING_TOWER,MUD_PUMP, COOLING_UNIT,ACTIVE_COOLER,FUEL_GENERATOR,TURBINE_GENERATOR,GEOTHERMAL_GENERATOR,STORAGE_TANK,GAS_SEPARATOR,STIMULATION_PUMP,PROBE_LAUNCHER,MISSION_CONTROL,DEEP_RELAY,DEEP_OBSERVATORY,HABITAT_CONTROLLER,PRESSURE_FEEDTHROUGH,ROVER_DOCK,DEEP_CARGO_PORT,WELL_LOGGER,COMPLETION_MANIFOLD,CORE_MINER -> m.ports.fluids(m.fluidCapability(side),side); default -> null; });
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModContent.MACHINE_ENTITY.get(), (m, side) -> m.ports.items(m.kind().conduit() ? null : m.automationItems,side));
    }
}
