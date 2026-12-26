package com.liulichaoxi.earthscore.client;

import com.liulichaoxi.earthscore.machine.MachineKind;
import com.liulichaoxi.earthscore.registry.ModContent;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;

import java.util.*;

final class FieldGuideDiagrams {
    private int left, top;
    private net.minecraft.client.gui.Font font;
    private final List<Icon> icons = new ArrayList<>();

    private record Icon(ItemStack stack, int x, int y, int size) {}

    private void icon(Item item, int x, int y, int size) {
        icons.add(new Icon(new ItemStack(item), left + x, top + y, size));
    }

    private void machine(MachineKind kind, int x, int y, int size) {
        icon(ModContent.MACHINES.get(kind).get().asItem(), x, y, size);
    }

    private void label(GuiGraphics g, String key, int x, int y) {
        g.drawString(
                font,
                UiText.ellipsize(
                        font,
                        Component.translatable("guide.earths_core.diagram." + key).getString(),
                        400 - 12 - x),
                left + x,
                top + Math.min(191, y),
                UiTheme.INK,
                false);
    }

    private void wire(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(left + x, top + y, left + x + w, top + y + h, color);
    }

    void draw(GuiGraphics g, int page, int left, int top, net.minecraft.client.gui.Font font) {
        this.left = left;
        this.top = top;
        this.font = font;
        icons.clear();
        if (page == 77) {
            machine(MachineKind.WELLHEAD, 222, 43, 46);
            icon(
                    ModContent.CORES.get(com.liulichaoxi.earthscore.geology.RockType.GRANITE).get(),
                    279,
                    55,
                    23);
            machine(MachineKind.CORE_ANALYZER, 320, 43, 48);
            icon(ModContent.INDUSTRIAL_MATERIALS.get("geological_report").get(), 331, 103, 24);
            machine(MachineKind.CORE_MINER, 317, 136, 51);
            machine(MachineKind.ITEM_PIPE, 278, 148, 26);
            icon(Items.BARREL, 225, 142, 40);
            wire(g, 269, 65, 9, 2, UiTheme.AMBER);
            wire(g, 304, 65, 14, 2, UiTheme.AMBER);
            wire(g, 342, 92, 2, 10, UiTheme.AMBER);
            wire(g, 342, 128, 2, 8, UiTheme.AMBER);
            wire(g, 265, 160, 12, 2, UiTheme.TEAL);
            wire(g, 304, 160, 12, 2, UiTheme.TEAL);
        } else if (page == 76) {
            machine(MachineKind.CORE_ANALYZER, 222, 49, 48);
            machine(MachineKind.CORE_MINER, 319, 49, 54);
            machine(MachineKind.WELLHEAD, 222, 139, 48);
            machine(MachineKind.ITEM_PIPE, 319, 139, 48);
            wire(g, 269, 78, 47, 2, UiTheme.AMBER);
            wire(g, 346, 106, 2, 29, UiTheme.TEAL);
        } else if (page == 75) {
            machine(MachineKind.STORAGE_TANK, 222, 54, 48);
            machine(MachineKind.FLUID_PIPE, 278, 65, 38);
            machine(MachineKind.MUD_PUMP, 332, 54, 48);
            icon(ModContent.ENGINEERING_WRENCH.get(), 238, 140, 43);
            machine(MachineKind.COOLING_UNIT, 321, 134, 52);
            wire(g, 263, 83, 66, 2, UiTheme.TEAL);
        } else if (page == 74) {
            machine(MachineKind.FUEL_GENERATOR, 225, 53, 57);
            machine(MachineKind.TURBINE_GENERATOR, 317, 53, 57);
            icon(ModContent.OIL_CAN.get(), 230, 140, 43);
            icon(ModContent.GAS_CAN.get(), 321, 140, 43);
            wire(g, 278, 84, 37, 2, UiTheme.AMBER);
        } else if (page == 73) {
            machine(MachineKind.WELLHEAD, 225, 53, 57);
            machine(MachineKind.DRILL_CONTROLLER, 317, 53, 57);
            machine(MachineKind.MUD_PUMP, 225, 141, 57);
            icon(ModContent.TOP_DRIVE.get().asItem(), 317, 141, 47);
            wire(g, 278, 84, 37, 2, UiTheme.AMBER);
        } else if (page == 72) {
            machine(MachineKind.DEEP_CARGO_PORT, 225, 53, 57);
            machine(MachineKind.STORAGE_TANK, 317, 53, 57);
            machine(MachineKind.MUD_PUMP, 225, 141, 57);
            machine(MachineKind.FLUID_PIPE, 317, 141, 47);
            wire(g, 278, 84, 37, 2, UiTheme.TEAL);
        } else if (page == 71) {
            machine(MachineKind.WELL_LOGGER, 224, 49, 55);
            machine(MachineKind.WELL_LOGGER, 318, 49, 55);
            machine(MachineKind.GEOLOGICAL_TERMINAL, 225, 139, 54);
            machine(MachineKind.CORE_ANALYZER, 317, 139, 54);
            wire(g, 276, 79, 38, 2, UiTheme.AMBER);
            wire(g, 276, 165, 38, 2, UiTheme.TEAL);
        } else if (page == 70) {
            machine(MachineKind.DEEP_CARGO_PORT, 225, 53, 57);
            machine(MachineKind.STORAGE_TANK, 317, 53, 57);
            machine(MachineKind.HABITAT_CONTROLLER, 225, 141, 57);
            machine(MachineKind.FLUID_PIPE, 317, 141, 47);
            wire(g, 278, 84, 37, 2, UiTheme.TEAL);
        } else if (page == 69) {
            machine(MachineKind.PROBE_LAUNCHER, 222, 48, 48);
            machine(MachineKind.DEEP_OBSERVATORY, 317, 48, 48);
            icon(ModContent.ELECTROMAGNETIC_PROBE.get(), 224, 137, 45);
            machine(MachineKind.MISSION_CONTROL, 317, 133, 48);
            wire(g, 271, 73, 46, 2, UiTheme.AMBER);
            wire(g, 341, 99, 2, 34, UiTheme.TEAL);
        } else if (page == 68) {
            machine(MachineKind.WELLHEAD, 222, 48, 48);
            machine(MachineKind.MUD_PUMP, 317, 48, 48);
            machine(MachineKind.ACTIVE_COOLER, 222, 133, 48);
            machine(MachineKind.WELL_STABILIZER, 317, 133, 48);
            wire(g, 271, 73, 46, 2, UiTheme.AMBER);
            wire(g, 246, 100, 2, 32, UiTheme.TEAL);
        } else if (page == 67) {
            machine(MachineKind.PRODUCTION_WELLHEAD, 232, 59, 50);
            machine(MachineKind.PUMPJACK, 308, 59, 50);
            machine(MachineKind.GAS_SEPARATOR, 232, 137, 50);
            machine(MachineKind.STORAGE_TANK, 308, 137, 50);
            wire(g, 257, 110, 2, 25, UiTheme.AMBER);
            wire(g, 282, 161, 25, 2, UiTheme.TEAL);
        } else if (page == 66) {
            machine(MachineKind.ITEM_PIPE, 277, 100, 48);
            machine(MachineKind.PRESSURE_FEEDTHROUGH, 219, 45, 35);
            machine(MachineKind.PRESSURE_FEEDTHROUGH, 219, 149, 35);
            machine(MachineKind.ELECTRIC_FURNACE, 333, 45, 35);
            machine(MachineKind.ELECTRIC_FURNACE, 333, 149, 35);
            wire(g, 250, 69, 30, 2, UiTheme.AMBER);
            wire(g, 250, 167, 30, 2, UiTheme.AMBER);
            wire(g, 311, 69, 20, 2, UiTheme.TEAL);
            wire(g, 311, 167, 20, 2, UiTheme.TEAL);
        } else if (page == 65) {
            machine(MachineKind.ELECTRIC_FURNACE, 270, 93, 48);
            machine(MachineKind.ITEM_PIPE, 219, 104, 28);
            machine(MachineKind.ITEM_PIPE, 333, 104, 28);
            machine(MachineKind.FE_CABLE, 280, 47, 27);
            machine(MachineKind.FLUID_PIPE, 281, 160, 27);
            wire(g, 248, 117, 20, 2, UiTheme.AMBER);
            wire(g, 319, 117, 15, 2, UiTheme.TEAL);
        } else if (page == 64) {
            machine(MachineKind.WELLHEAD, 222, 48, 48);
            machine(MachineKind.DRILL_CONTROLLER, 317, 48, 48);
            machine(MachineKind.MUD_PUMP, 222, 133, 48);
            machine(MachineKind.ACTIVE_COOLER, 317, 133, 48);
            wire(g, 271, 73, 46, 2, UiTheme.AMBER);
            wire(g, 246, 100, 2, 32, UiTheme.TEAL);
        } else if (page == 63) {
            machine(MachineKind.PRODUCTION_WELLHEAD, 222, 48, 48);
            machine(MachineKind.PUMPJACK, 317, 48, 48);
            machine(MachineKind.GAS_SEPARATOR, 222, 133, 48);
            machine(MachineKind.STORAGE_TANK, 317, 133, 48);
            wire(g, 271, 73, 46, 2, UiTheme.AMBER);
            wire(g, 246, 100, 2, 32, UiTheme.TEAL);
        } else if (page == 61) {
            machine(MachineKind.WELLHEAD, 222, 48, 52);
            icon(ModContent.BOP.get().asItem(), 316, 53, 43);
            icon(ModContent.CASING.get(), 224, 132, 47);
            machine(MachineKind.CORE_ANALYZER, 315, 132, 47);
            wire(g, 274, 76, 43, 2, UiTheme.AMBER);
        } else if (page == 62) {
            machine(MachineKind.PRODUCTION_WELLHEAD, 222, 48, 48);
            machine(MachineKind.GAS_SEPARATOR, 317, 48, 48);
            machine(MachineKind.FUEL_GENERATOR, 222, 133, 48);
            icon(ModContent.PROJECT_DOSSIER.get(), 319, 140, 42);
            wire(g, 271, 73, 46, 2, UiTheme.AMBER);
            wire(g, 246, 100, 2, 32, UiTheme.TEAL);
        } else if (page == 27) {
            machine(MachineKind.SEISMOMETER, 225, 55, 44);
            machine(MachineKind.STIMULATION_PUMP, 318, 55, 46);
            icon(Items.GRAVEL, 225, 137, 43);
            machine(MachineKind.INJECTION_WELLHEAD, 318, 135, 48);
        } else if (page == 26) {
            machine(MachineKind.PRODUCTION_WELLHEAD, 224, 44, 43);
            machine(MachineKind.HEAT_EXCHANGER, 315, 44, 48);
            machine(MachineKind.STEAM_TURBINE, 266, 102, 46);
            machine(MachineKind.INJECTION_WELLHEAD, 224, 153, 40);
            machine(MachineKind.COOLING_TOWER, 317, 153, 42);
            wire(g, 268, 65, 47, 2, UiTheme.AMBER);
            wire(g, 268, 169, 47, 2, UiTheme.TEAL);
        } else if (page == 28) {
            for (int i = 0; i < 4; i++) {
                machine(MachineKind.DESCENT_CAPSULE, 226 + i % 2 * 95, 42 + i / 2 * 78, 40);
                g.drawString(
                        font,
                        UiText.ellipsize(
                                font,
                                Component.translatable(
                                                "realm.earths_core."
                                                        + new String[] {
                                                                    "mantle",
                                                                    "lower_mantle",
                                                                    "outer_core",
                                                                    "inner_core"
                                                                }
                                                                [i])
                                        .getString(),
                                95),
                        left + 211 + i % 2 * 96,
                        top + 89 + i / 2 * 78,
                        UiTheme.INK,
                        false);
            }
            wire(g, 271, 78, 49, 2, UiTheme.AMBER);
            wire(g, 271, 157, 49, 2, UiTheme.TEAL);
        } else if (page == 29) {
            int i = 0;
            for (var rock :
                    new com.liulichaoxi.earthscore.geology.RockType[] {
                        com.liulichaoxi.earthscore.geology.RockType.ECLOGITE,
                        com.liulichaoxi.earthscore.geology.RockType.FERROPERICLASE,
                        com.liulichaoxi.earthscore.geology.RockType.POST_PEROVSKITE
                    }) {
                icon(ModContent.DEEP_ROCKS.get(rock).get().asItem(), 221 + i * 52, 54, 39);
                icon(ModContent.CORES.get(rock).get(), 221 + i * 52, 121, 39);
                i++;
            }
            label(g, "phases", 232, 185);
        } else if (page == 25) {
            machine(MachineKind.PRODUCTION_WELLHEAD, 226, 49, 43);
            machine(MachineKind.GAS_SEPARATOR, 320, 49, 47);
            machine(MachineKind.FUEL_GENERATOR, 267, 107, 46);
            icon(ModContent.FORMATION_WATER_CAN.get(), 228, 159, 38);
            icon(ModContent.BRINE_CAN.get(), 323, 159, 38);
            wire(g, 270, 70, 49, 2, UiTheme.AMBER);
        } else if (page == 24) {
            icon(ModContent.MANTLE_CASING.get(), 225, 58, 48);
            icon(ModContent.CORE_CASING.get(), 318, 58, 48);
            icon(ModContent.REPAIR_KIT.get(), 265, 132, 58);
        } else if (page == 23) {
            for (int x : new int[] {225, 263, 301, 339})
                for (int y = 56; y <= 98; y += 21)
                    icon(ModContent.DERRICK.get().asItem(), x, y, 23);
            icon(ModContent.TOP_DRIVE.get().asItem(), 277, 123, 25);
            machine(MachineKind.WELLHEAD, 276, 151, 27);
            machine(MachineKind.DRILL_CONTROLLER, 228, 159, 28);
            label(g, "rig", 216, 191);
        } else if (page == 22) {
            int x = 224;
            for (var rock :
                    new com.liulichaoxi.earthscore.geology.RockType[] {
                        com.liulichaoxi.earthscore.geology.RockType.BASALT,
                        com.liulichaoxi.earthscore.geology.RockType.GNEISS,
                        com.liulichaoxi.earthscore.geology.RockType.SCHIST
                    }) {
                icon(ModContent.CORES.get(rock).get(), x, 65, 42);
                x += 53;
            }
            machine(MachineKind.GEOLOGICAL_TERMINAL, 267, 136, 52);
        } else if (page == 30) {
            machine(MachineKind.GRAVIMETER, 224, 49, 52);
            machine(MachineKind.MAGNETOMETER, 316, 49, 52);
            machine(MachineKind.ELECTROMAGNETIC_SURVEYOR, 268, 130, 54);
            label(g, "survey", 238, 193);
        } else if (page == 31) {
            machine(MachineKind.GEOLOGICAL_TERMINAL, 263, 53, 75);
            machine(MachineKind.SEISMOMETER, 225, 147, 43);
            machine(MachineKind.ELECTROMAGNETIC_SURVEYOR, 316, 147, 43);
        } else if (page == 32) {
            icon(
                    ModContent.CORES.get(com.liulichaoxi.earthscore.geology.RockType.GRANITE).get(),
                    224,
                    60,
                    46);
            machine(MachineKind.CORE_ANALYZER, 316, 55, 54);
            icon(ModContent.INDUSTRIAL_MATERIALS.get("geological_report").get(), 265, 139, 48);
            label(g, "discovery", 237, 191);
        } else if (page == 33) {
            machine(MachineKind.PROBE_LAUNCHER, 225, 55, 55);
            machine(MachineKind.MISSION_CONTROL, 317, 55, 55);
            icon(ModContent.ELECTROMAGNETIC_PROBE.get(), 224, 142, 45);
            icon(ModContent.CORE_CASING.get(), 317, 142, 45);
            wire(g, 277, 83, 38, 2, UiTheme.AMBER);
        } else if (page == 34) {
            machine(MachineKind.DEEP_RELAY, 225, 57, 57);
            machine(MachineKind.DEEP_OBSERVATORY, 317, 57, 57);
            icon(ModContent.TELEMETRY_LINKER.get(), 229, 143, 42);
            machine(MachineKind.FE_CABLE, 318, 150, 41);
        } else if (page == 35) {
            machine(MachineKind.DEEP_OBSERVATORY, 225, 57, 54);
            icon(ModContent.REPAIR_KIT.get(), 319, 62, 45);
            icon(ModContent.CORE_CASING.get(), 228, 148, 45);
            machine(MachineKind.MUD_PUMP, 317, 139, 52);
        } else if (page == 36) {
            icon(ModContent.MANTLE_PRESSURE_HULL.get().asItem(), 224, 57, 48);
            icon(ModContent.CORE_PRESSURE_HULL.get().asItem(), 317, 57, 48);
            machine(MachineKind.HABITAT_CONTROLLER, 225, 139, 53);
            icon(ModContent.PRESSURE_WINDOW.get().asItem(), 317, 144, 47);
        } else if (page == 37) {
            icon(ModContent.PRESSURE_HATCH.get().asItem(), 225, 55, 53);
            machine(MachineKind.PRESSURE_FEEDTHROUGH, 317, 57, 51);
            machine(MachineKind.FE_CABLE, 225, 149, 41);
            machine(MachineKind.FLUID_PIPE, 269, 149, 41);
            machine(MachineKind.ITEM_PIPE, 313, 149, 41);
        } else if (page == 38) {
            machine(MachineKind.HABITAT_CONTROLLER, 225, 56, 53);
            icon(ModContent.DEEP_MATERIALS.get("oxygen_cell").get(), 321, 64, 44);
            icon(ModContent.REPAIR_KIT.get(), 225, 144, 45);
            machine(MachineKind.MISSION_CONTROL, 317, 139, 51);
        } else if (page == 39) {
            machine(MachineKind.ENGINEERING_CONSOLE, 225, 57, 55);
            icon(ModContent.PROJECT_DOSSIER.get(), 320, 60, 48);
            machine(MachineKind.CORE_ANALYZER, 226, 146, 45);
            machine(MachineKind.HPHT_PRESS, 317, 143, 50);
        } else if (page == 40) {
            icon(
                    ModContent.CORES
                            .get(com.liulichaoxi.earthscore.geology.RockType.RINGWOODITE)
                            .get(),
                    225,
                    61,
                    45);
            machine(MachineKind.HPHT_PRESS, 317, 53, 57);
            icon(ModContent.TELEMETRY_LINKER.get(), 227, 143, 46);
            machine(MachineKind.MISSION_CONTROL, 317, 138, 54);
        } else if (page == 41) {
            icon(ModContent.PROJECT_DOSSIER.get(), 265, 52, 68);
            for (int i = 0; i < 4; i++)
                icon(
                        ModContent.CORES
                                .get(
                                        new com.liulichaoxi.earthscore.geology.RockType[] {
                                                    com.liulichaoxi.earthscore.geology.RockType
                                                            .PERIDOTITE,
                                                    com.liulichaoxi.earthscore.geology.RockType
                                                            .BRIDGMANITE,
                                                    com.liulichaoxi.earthscore.geology.RockType
                                                            .LIQUID_IRON_NICKEL,
                                                    com.liulichaoxi.earthscore.geology.RockType
                                                            .IRON_NICKEL
                                                }
                                                [i])
                                .get(),
                        219 + i * 41,
                        153,
                        35);
        } else if (page == 42) {
            icon(ModContent.PRESSURE_ROVER.get(), 224, 54, 59);
            machine(MachineKind.ROVER_DOCK, 316, 53, 57);
            icon(ModContent.CARBIDE_BIT.get(), 230, 148, 44);
            icon(ModContent.CORE_CASING.get(), 321, 143, 47);
        } else if (page == 43) {
            icon(ModContent.ROVER_ROUTE_CARD.get(), 226, 57, 49);
            icon(ModContent.PRESSURE_ROVER.get(), 315, 52, 60);
            machine(MachineKind.ROVER_DOCK, 226, 140, 52);
            icon(
                    ModContent.CORES.get(com.liulichaoxi.earthscore.geology.RockType.GRANITE).get(),
                    323,
                    148,
                    43);
            wire(g, 276, 82, 34, 2, UiTheme.AMBER);
        } else if (page == 44) {
            machine(MachineKind.ROVER_DOCK, 225, 54, 57);
            icon(ModContent.REPAIR_KIT.get(), 318, 61, 49);
            icon(ModContent.TELEMETRY_LINKER.get(), 226, 142, 47);
            icon(ModContent.PRESSURE_ROVER.get(), 317, 134, 61);
        } else if (page == 45) {
            machine(MachineKind.DEEP_CARGO_PORT, 225, 53, 59);
            machine(MachineKind.DEEP_CARGO_PORT, 317, 137, 59);
            wire(g, 251, 117, 85, 2, UiTheme.AMBER);
            icon(ModContent.TELEMETRY_LINKER.get(), 317, 57, 45);
        } else if (page == 46) {
            machine(MachineKind.DEEP_CARGO_PORT, 225, 54, 57);
            icon(ModContent.REPAIR_KIT.get(), 320, 62, 46);
            machine(MachineKind.FLUID_PIPE, 226, 143, 45);
            machine(MachineKind.ITEM_PIPE, 318, 143, 45);
        } else if (page == 47) {
            machine(MachineKind.HABITAT_CONTROLLER, 224, 53, 57);
            machine(MachineKind.DEEP_CARGO_PORT, 316, 53, 57);
            machine(MachineKind.FUEL_GENERATOR, 224, 141, 57);
            machine(MachineKind.MUD_PUMP, 316, 141, 57);
        } else if (page == 48) {
            icon(
                    ModContent.DEEP_ROCKS
                            .get(com.liulichaoxi.earthscore.geology.RockType.GABBRO)
                            .get()
                            .asItem(),
                    224,
                    53,
                    57);
            icon(
                    ModContent.DEEP_ROCKS
                            .get(com.liulichaoxi.earthscore.geology.RockType.GRANULITE)
                            .get()
                            .asItem(),
                    316,
                    53,
                    57);
            icon(
                    ModContent.CORES.get(com.liulichaoxi.earthscore.geology.RockType.GABBRO).get(),
                    230,
                    142,
                    43);
            icon(
                    ModContent.CORES
                            .get(com.liulichaoxi.earthscore.geology.RockType.GRANULITE)
                            .get(),
                    322,
                    142,
                    43);
        } else if (page == 49) {
            machine(MachineKind.WELL_LOGGER, 224, 47, 65);
            machine(MachineKind.WELLHEAD, 320, 53, 54);
            icon(ModContent.LOGGING_PROBE.get(), 231, 143, 42);
            icon(ModContent.WELL_LOG_REPORT.get(), 320, 143, 47);
            wire(g, 285, 80, 32, 2, UiTheme.AMBER);
        } else if (page == 50) {
            machine(MachineKind.GEOLOGICAL_TERMINAL, 262, 45, 61);
            machine(MachineKind.WELLHEAD, 225, 145, 45);
            machine(MachineKind.WELLHEAD, 325, 145, 45);
            wire(g, 249, 125, 2, 20, UiTheme.TEAL);
            wire(g, 347, 125, 2, 20, UiTheme.TEAL);
            for (int x = 250; x < 347; x += 8) wire(g, x, 127, 4, 1, UiTheme.AMBER);
        } else if (page == 51) {
            machine(MachineKind.COMPLETION_MANIFOLD, 224, 45, 68);
            machine(MachineKind.PRODUCTION_WELLHEAD, 320, 55, 52);
            icon(Items.GRAVEL, 230, 146, 42);
            icon(ModContent.CARBIDE_BIT.get(), 320, 146, 42);
            wire(g, 291, 78, 24, 2, UiTheme.AMBER);
        } else if (page == 52) {
            machine(MachineKind.COMPLETION_MANIFOLD, 260, 45, 60);
            machine(MachineKind.STORAGE_TANK, 224, 142, 48);
            machine(MachineKind.GAS_SEPARATOR, 320, 142, 48);
            wire(g, 246, 115, 2, 25, UiTheme.AMBER);
            wire(g, 247, 114, 24, 2, UiTheme.AMBER);
            wire(g, 333, 115, 2, 25, UiTheme.TEAL);
            wire(g, 313, 114, 20, 2, UiTheme.TEAL);
        } else if (page == 53) {
            machine(MachineKind.CORE_ANALYZER, 225, 50, 50);
            machine(MachineKind.WELL_LOGGER, 320, 50, 50);
            machine(MachineKind.PRODUCTION_WELLHEAD, 225, 140, 50);
            icon(ModContent.PROJECT_DOSSIER.get(), 320, 142, 45);
            wire(g, 274, 78, 42, 2, UiTheme.AMBER);
            wire(g, 250, 109, 2, 25, UiTheme.TEAL);
            wire(g, 276, 168, 40, 2, UiTheme.AMBER);
        } else if (page == 54) {
            machine(MachineKind.PRODUCTION_WELLHEAD, 216, 44, 38);
            machine(MachineKind.HEAT_EXCHANGER, 275, 44, 42);
            machine(MachineKind.INJECTION_WELLHEAD, 335, 44, 38);
            wire(g, 254, 65, 22, 2, UiTheme.AMBER);
            wire(g, 316, 65, 20, 2, UiTheme.TEAL);
            machine(MachineKind.STEAM_TURBINE, 233, 132, 46);
            machine(MachineKind.COOLING_TOWER, 320, 132, 46);
            wire(g, 296, 94, 2, 29, UiTheme.AMBER);
            wire(g, 272, 158, 45, 2, UiTheme.TEAL);
            label(g, "thermal_loops", 212, 191);
        } else if (page == 55) {
            machine(MachineKind.ENGINEERING_CONSOLE, 223, 44, 48);
            icon(ModContent.PROJECT_DOSSIER.get(), 315, 41, 62);
            wire(g, 273, 73, 39, 2, UiTheme.AMBER);
            var rocks =
                    new com.liulichaoxi.earthscore.geology.RockType[] {
                        com.liulichaoxi.earthscore.geology.RockType.PERIDOTITE,
                        com.liulichaoxi.earthscore.geology.RockType.BRIDGMANITE,
                        com.liulichaoxi.earthscore.geology.RockType.LIQUID_IRON_NICKEL,
                        com.liulichaoxi.earthscore.geology.RockType.IRON_NICKEL
                    };
            for (int i = 0; i < rocks.length; i++)
                icon(ModContent.CORES.get(rocks[i]).get(), 217 + i * 42, 140, 35);
            label(g, "earth_archive", 215, 191);
        } else if (page == 56) {
            icon(ModContent.CORE_SUBMERSIBLE.get(), 236, 44, 106);
            machine(MachineKind.ROVER_DOCK, 221, 146, 43);
            icon(ModContent.EMPTY_CAN.get(), 275, 149, 35);
            icon(
                    ModContent.CORES
                            .get(com.liulichaoxi.earthscore.geology.RockType.LIQUID_IRON_NICKEL)
                            .get(),
                    326,
                    146,
                    40);
            wire(g, 264, 166, 12, 2, UiTheme.TEAL);
            wire(g, 309, 166, 16, 2, UiTheme.AMBER);
        } else if (page == 57) {
            icon(
                    ModContent.CORES
                            .get(com.liulichaoxi.earthscore.geology.RockType.RINGWOODITE)
                            .get(),
                    219,
                    48,
                    42);
            machine(MachineKind.CORE_ANALYZER, 316, 42, 54);
            machine(MachineKind.HPHT_PRESS, 222, 135, 54);
            icon(ModContent.TRANSITION_ASSEMBLAGE.get(), 320, 140, 48);
            wire(g, 267, 76, 46, 2, UiTheme.AMBER);
            wire(g, 276, 162, 41, 2, UiTheme.TEAL);
        } else if (page == 58) {
            icon(ModContent.PHASE_INSULATION_LINER.get(), 246, 35, 90);
            machine(MachineKind.ROVER_DOCK, 221, 145, 44);
            icon(ModContent.CORE_SUBMERSIBLE.get(), 310, 138, 58);
            wire(g, 267, 168, 38, 2, UiTheme.TEAL);
        } else if (page == 59) {
            machine(MachineKind.FUEL_GENERATOR, 221, 45, 48);
            machine(MachineKind.METAL_WORKER, 316, 45, 48);
            wire(g, 270, 75, 42, 2, UiTheme.AMBER);
            icon(ModContent.INDUSTRIAL_MATERIALS.get("steel_ingot").get(), 222, 142, 43);
            icon(ModContent.PROJECT_DOSSIER.get(), 315, 140, 48);
            wire(g, 270, 166, 43, 2, UiTheme.TEAL);
        } else if (page == 60) {
            machine(MachineKind.WELLHEAD, 221, 44, 58);
            icon(ModContent.REPAIR_KIT.get(), 318, 52, 46);
            machine(MachineKind.ACTIVE_COOLER, 221, 140, 48);
            icon(ModContent.THERMAL_BIT.get(), 320, 143, 43);
            wire(g, 280, 77, 32, 2, UiTheme.AMBER);
            wire(g, 273, 164, 42, 2, UiTheme.TEAL);
        } else if (page >= 16) {
            MachineKind[] diagram =
                    switch (page) {
                        case 16 ->
                                new MachineKind[] {
                                    MachineKind.ELECTRIC_FURNACE,
                                    MachineKind.REFINERY,
                                    MachineKind.ALLOY_FURNACE,
                                    MachineKind.METAL_WORKER
                                };
                        case 17 ->
                                new MachineKind[] {
                                    MachineKind.SEISMIC_SOURCE,
                                    MachineKind.SEISMOMETER,
                                    MachineKind.SURVEY_STATION,
                                    MachineKind.GEOLOGICAL_TERMINAL
                                };
                        case 18, 21 ->
                                new MachineKind[] {
                                    MachineKind.CORE_ANALYZER,
                                    MachineKind.DRILL_CONTROLLER,
                                    MachineKind.ENGINEERING_CONSOLE,
                                    MachineKind.GEOLOGICAL_TERMINAL
                                };
                        case 19 ->
                                new MachineKind[] {
                                    MachineKind.PUMPJACK,
                                    MachineKind.STORAGE_TANK,
                                    MachineKind.GAS_SEPARATOR,
                                    MachineKind.STIMULATION_PUMP
                                };
                        default ->
                                new MachineKind[] {
                                    MachineKind.HPHT_PRESS,
                                    MachineKind.ACTIVE_COOLER,
                                    MachineKind.BATTERY,
                                    MachineKind.CORE_ANALYZER
                                };
                    };
            for (int i = 0; i < diagram.length; i++)
                machine(diagram[i], 225 + i % 2 * 91, 55 + i / 2 * 86, 56);
        } else if (page >= 8) {
            switch (page) {
                case 8 -> {
                    machine(MachineKind.GEOPHYSICAL_SCANNER, 228, 56, 53);
                    icon(ModContent.REINFORCED_BIT.get(), 316, 63, 43);
                    icon(ModContent.PRESSURE_CASING.get(), 277, 135, 48);
                    label(g, "deep_rig", 230, 195);
                }
                case 9 -> {
                    machine(MachineKind.TURBINE_GENERATOR, 220, 54, 53);
                    machine(MachineKind.ACTIVE_COOLER, 324, 54, 53);
                    machine(MachineKind.MUD_PUMP, 265, 133, 51);
                    wire(g, 269, 88, 54, 2, 0xffb48955);
                    label(g, "deep_rig", 230, 195);
                }
                case 10 -> {
                    machine(MachineKind.WELL_STABILIZER, 224, 55, 54);
                    icon(ModContent.THERMAL_BIT.get(), 323, 63, 43);
                    icon(
                            ModContent.CORES
                                    .get(com.liulichaoxi.earthscore.geology.RockType.PERIDOTITE)
                                    .get(),
                            270,
                            132,
                            46);
                    label(g, "phases", 240, 195);
                }
                case 11 -> {
                    int x = 226;
                    for (var rock :
                            new com.liulichaoxi.earthscore.geology.RockType[] {
                                com.liulichaoxi.earthscore.geology.RockType.RINGWOODITE,
                                com.liulichaoxi.earthscore.geology.RockType.BRIDGMANITE
                            }) {
                        icon(ModContent.CORES.get(rock).get(), x, 60, 48);
                        x += 92;
                    }
                    icon(ModContent.DEEP_MATERIALS.get("phase_ceramic").get(), 228, 139, 43);
                    icon(ModContent.DEEP_MATERIALS.get("core_shield_alloy").get(), 320, 139, 43);
                    label(g, "phases", 240, 195);
                }
                case 12 -> {
                    machine(MachineKind.PLASMA_DRIVE, 224, 50, 55);
                    icon(ModContent.PLASMA_BIT.get(), 325, 60, 40);
                    icon(ModContent.ELECTROMAGNETIC_PROBE.get(), 274, 129, 51);
                    label(g, "center", 236, 195);
                }
                case 13 -> {
                    icon(ModContent.PRESSURE_HELMET.get(), 224, 62, 46);
                    icon(ModContent.PRESSURE_SUIT.get(), 315, 55, 55);
                    machine(MachineKind.LIFE_SUPPORT_STATION, 224, 136, 48);
                    icon(ModContent.DEEP_MATERIALS.get("oxygen_cell").get(), 322, 141, 43);
                    label(g, "protection", 243, 197);
                }
                case 14 -> {
                    machine(MachineKind.DESCENT_CAPSULE, 245, 46, 100);
                    label(g, "journey", 233, 190);
                }
                default -> {
                    int x = 225;
                    for (var rock :
                            new com.liulichaoxi.earthscore.geology.RockType[] {
                                com.liulichaoxi.earthscore.geology.RockType.LIQUID_IRON_NICKEL,
                                com.liulichaoxi.earthscore.geology.RockType.IRON_NICKEL
                            }) {
                        icon(ModContent.CORES.get(rock).get(), x, 60, 50);
                        x += 92;
                    }
                    icon(ModContent.ELECTROMAGNETIC_PROBE.get(), 272, 137, 50);
                    label(g, "center", 235, 195);
                }
            }
        } else if (page == 1) {
            for (int row = 0; row < 3; row++)
                icon(ModContent.DERRICK.get().asItem(), 279, 28 + row * 24, 25);
            icon(ModContent.TOP_DRIVE.get().asItem(), 278, 100, 27);
            machine(MachineKind.WELLHEAD, 278, 128, 28);
            machine(MachineKind.DRILL_CONTROLLER, 242, 126, 27);
            icon(ModContent.BOP.get().asItem(), 316, 126, 25);
            machine(MachineKind.MUD_PUMP, 219, 158, 30);
            machine(MachineKind.COOLING_UNIT, 257, 158, 30);
            machine(MachineKind.FUEL_GENERATOR, 316, 158, 32);
            label(g, "derrick", 316, 36);
            label(g, "top_drive", 311, 107);
            label(g, "wellhead", 313, 118);
            wire(g, 274, 172, 48, 2, 0xffb48955);
            label(g, "rig", 216, 195);
        } else if (page == 0) {
            machine(MachineKind.FUEL_GENERATOR, 215, 67, 42);
            machine(MachineKind.SEISMOMETER, 332, 67, 42);
            machine(MachineKind.FE_CABLE, 269, 77, 28);
            wire(g, 253, 88, 16, 2, 0xffb48955);
            wire(g, 297, 88, 34, 2, 0xffb48955);
            label(g, "generator", 215, 118);
            label(g, "survey", 333, 118);
            for (int i = 0; i < 4; i++) {
                var m = ModContent.MINERALS.get(i);
                icon(m.raw().get(), 219 + i * 39, 150, 28);
            }
            label(g, "prospect", 218, 187);
        } else if (page == 2 || page == 3) {
            machine(MachineKind.MUD_PUMP, 220, 65, 40);
            machine(MachineKind.FLUID_PIPE, 273, 79, 30);
            machine(MachineKind.COOLING_UNIT, 324, 65, 44);
            label(g, "pump", 219, 115);
            label(g, "cooler", 321, 115);
            icon(ModContent.CARBIDE_BIT.get(), 226, 142, 35);
            icon(ModContent.CASING.get(), 281, 142, 36);
            icon(ModContent.BOP.get().asItem(), 336, 141, 35);
            label(g, "safety", 221, 185);
        } else if (page == 4 || page == 7) {
            for (int i = 0; i < 4; i++)
                icon(
                        ModContent.CORES
                                .get(com.liulichaoxi.earthscore.geology.RockType.values()[i])
                                .get(),
                        221 + i * 39,
                        71,
                        32);
            machine(MachineKind.ENGINEERING_CONSOLE, 265, 127, 55);
            label(g, "cores", 218, 115);
            label(g, "discovery", 236, 192);
        } else if (page == 5) {
            machine(MachineKind.WELLHEAD, 218, 60, 45);
            machine(MachineKind.FLUID_PIPE, 274, 76, 30);
            machine(MachineKind.FUEL_GENERATOR, 326, 60, 45);
            label(g, "wellhead", 218, 115);
            label(g, "generator", 321, 115);
            icon(ModContent.OIL_CAN.get(), 228, 145, 33);
            icon(ModContent.GAS_CAN.get(), 282, 145, 33);
            icon(ModContent.HOT_WATER_CAN.get(), 336, 145, 33);
            label(g, "resources", 220, 191);
        } else {
            machine(MachineKind.WELLHEAD, 221, 52, 39);
            machine(MachineKind.WELLHEAD, 337, 52, 39);
            machine(MachineKind.GEOTHERMAL_GENERATOR, 276, 114, 50);
            label(g, "production", 212, 96);
            label(g, "injection", 331, 96);
            label(g, "geothermal", 269, 177);
            wire(g, 239, 101, 2, 57, 0xffcf8a50);
            wire(g, 240, 156, 35, 2, 0xffcf8a50);
            wire(g, 325, 156, 34, 2, 0xff73a5b8);
            wire(g, 357, 101, 2, 57, 0xff73a5b8);
        }
        for (Icon i : icons) {
            g.pose().pushPose();
            g.pose().translate(i.x(), i.y(), 0);
            float scale = i.size() / 16f;
            g.pose().scale(scale, scale, scale);
            g.renderItem(i.stack(), 0, 0);
            g.pose().popPose();
        }
    }

    ItemStack itemAt(double x, double y) {
        for (Icon icon : icons) {
            if (x >= icon.x && x < icon.x + icon.size && y >= icon.y && y < icon.y + icon.size)
                return icon.stack;
        }
        return ItemStack.EMPTY;
    }
}
