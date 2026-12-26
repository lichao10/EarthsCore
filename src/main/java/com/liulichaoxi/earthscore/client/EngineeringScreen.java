package com.liulichaoxi.earthscore.client;

import com.liulichaoxi.earthscore.drilling.*;
import com.liulichaoxi.earthscore.geology.*;
import com.liulichaoxi.earthscore.machine.CoreSampling;
import com.liulichaoxi.earthscore.machine.MachineKind;
import com.liulichaoxi.earthscore.machine.ProductionBatch;
import com.liulichaoxi.earthscore.menu.EngineeringMenu;
import com.liulichaoxi.earthscore.research.Discovery;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class EngineeringScreen extends AbstractContainerScreen<EngineeringMenu> {
    private EngineeringArchivePanel archive;
    private KnownSectionPanel knownSection;
    private ThermalFieldPanel thermal;
    private AutomationPortPanel ports;
    private UiViewport viewport;
    private Button residencyButton, cargoReserveButton, cargoBatchButton;
    private Button batchButton, productionSwitch;
    private final java.util.List<AbstractWidget> normalWidgets = new java.util.ArrayList<>();
    private final java.util.List<HoverText> hoverText = new java.util.ArrayList<>();

    private record HoverText(Component text, int x, int y, int width, int height) {}

    public EngineeringScreen(EngineeringMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 320;
        imageHeight = 254;
        inventoryLabelY = 160;
    }

    @Override
    protected void init() {
        viewport = UiViewport.fit(width, height);
        width = viewport.width();
        height = viewport.height();
        super.init();
        normalWidgets.clear();
        residencyButton = cargoBatchButton = cargoReserveButton = null;
        batchButton = productionSwitch = null;
        if (menu.kind() == MachineKind.WELLHEAD) {
            button(0, "start_stop", 9, 100, 58);
            button(1, "mode", 70, 100, 52);
            button(2, "mud_plus", 125, 100, 44);
            button(3, "mud_minus", 172, 100, 44);
            button(4, "casing", 219, 100, 42);
            button(5, "repair", 264, 100, 47);
            button(6, "logging", 66, 130, 30);
            button(15, "project", 98, 130, 30);
            button(16, "project_mode", 130, 130, 30);
            button(17, "seal", 162, 130, 30);
            button(18, "injection", 194, 130, 30);
            button(19, "rig_layout", 190, 6, 61);
            var sample = button(CoreSampling.ACTION, "side_core", 12, 190, 60);
            sample.setTooltip(
                    Tooltip.create(
                            Component.translatable(
                                    "gui.earths_core.side_core_hint",
                                    CoreSampling.POWER,
                                    CoreSampling.WATER)));
        } else if (menu.kind().wellhead()) {
            button(0, "start_stop", 9, 100, 58);
            button(4, "casing", 70, 100, 59);
            button(5, "repair", 132, 100, 57);
            button(17, "seal", 192, 100, 57);
            if (menu.kind() == MachineKind.INJECTION_WELLHEAD)
                button(18, "injection", 252, 100, 59);
            button(6, "logging", 74, 130, 105);
        } else if (menu.kind() == MachineKind.DESCENT_CAPSULE) {
            button(8, "layer_up", 65, 130, 64);
            button(9, "layer_down", 132, 130, 64);
            button(7, "layer_travel", 199, 130, 72);
        } else if (menu.kind() == MachineKind.GEOLOGICAL_TERMINAL) {
            button(46, "previous", 75, 130, 65);
            button(47, "next", 143, 130, 65);
        } else if (menu.kind() == MachineKind.WELL_LOGGER) {
            button(60, "logging_start", 12, 100, 72);
            button(61, "logging_select", 88, 100, 72);
            button(62, "logging_target", 164, 100, 72);
            button(63, "logging_print", 240, 100, 67);
        } else if (menu.kind() == MachineKind.COMPLETION_MANIFOLD) {
            button(70, "shale_start", 12, 100, 72);
            button(71, "shale_select", 88, 100, 72);
            button(72, "shale_direction", 164, 100, 72);
            button(73, "shale_maintain", 240, 100, 67);
        } else if (menu.kind().surveyInstrument()) {
            button(0, "survey_acquire", 57, 130, 100);
            button(21, "survey_profile", 162, 130, 61);
        } else if (menu.kind() == MachineKind.PRESSURE_FEEDTHROUGH
                || menu.kind() == MachineKind.ENGINEERING_CONSOLE) {
        } else if (menu.kind() == MachineKind.ROVER_DOCK) {
            button(40, "rover_deploy", 12, 100, 56);
            button(41, "rover_task", 71, 100, 56);
            button(42, "rover_return", 130, 100, 56);
            button(43, "rover_collect", 189, 100, 56);
            button(45, "rover_repair", 248, 100, 59);
            button(0, "start_stop", 57, 130, 51);
            button(34, "rover_dock_shield", 111, 130, 52);
            button(44, "rover_shield", 166, 130, 55);
            button(46, "phase_liner_install", 13, 230, 60);
            residencyButton =
                    addRenderableWidget(
                            UiTheme.button(
                                    Component.translatable("gui.earths_core.residency"),
                                    leftPos + 214,
                                    topPos + 6,
                                    94,
                                    15,
                                    b -> {
                                        if (minecraft != null && minecraft.gameMode != null)
                                            minecraft.gameMode.handleInventoryButtonClick(
                                                    menu.containerId, 37);
                                    }));
            residencyButton.setTooltip(
                    Tooltip.create(Component.translatable("gui.earths_core.residency_hint")));
            normalWidgets.add(residencyButton);
        } else if (menu.kind() == MachineKind.DEEP_CARGO_PORT) {
            button(50, "cargo_send", 12, 100, 56);
            button(51, "cargo_target", 71, 100, 56);
            button(52, "cargo_cancel", 130, 100, 56);
            button(53, "cargo_reclaim", 189, 100, 56);
            button(54, "cargo_auto", 248, 100, 59);
            button(0, "start_stop", 57, 130, 39);
            button(34, "telemetry_shield", 99, 130, 39);
            button(35, "telemetry_repair", 141, 130, 39);
            button(55, "cargo_water", 183, 130, 40);
            cargoBatchButton =
                    addRenderableWidget(
                            UiTheme.button(
                                    Component.translatable(
                                            "gui.earths_core.cargo_batch", menu.value(243) / 1000),
                                    leftPos + 12,
                                    topPos + 193,
                                    60,
                                    18,
                                    b -> {
                                        if (minecraft != null && minecraft.gameMode != null)
                                            minecraft.gameMode.handleInventoryButtonClick(
                                                    menu.containerId, 57);
                                    }));
            normalWidgets.add(cargoBatchButton);
            cargoReserveButton =
                    addRenderableWidget(
                            UiTheme.button(
                                    Component.translatable(
                                            "gui.earths_core.cargo_reserve", menu.value(242)),
                                    leftPos + 226,
                                    topPos + 130,
                                    81,
                                    18,
                                    b -> {
                                        if (minecraft != null && minecraft.gameMode != null)
                                            minecraft.gameMode.handleInventoryButtonClick(
                                                    menu.containerId, 56);
                                    }));
            cargoReserveButton.setTooltip(
                    Tooltip.create(
                            Component.translatable("gui.earths_core.cargo_reserve_toggle_hint")));
            normalWidgets.add(cargoReserveButton);
            residencyButton =
                    addRenderableWidget(
                            UiTheme.button(
                                    Component.translatable("gui.earths_core.residency"),
                                    leftPos + 214,
                                    topPos + 6,
                                    94,
                                    15,
                                    b -> {
                                        if (minecraft != null && minecraft.gameMode != null)
                                            minecraft.gameMode.handleInventoryButtonClick(
                                                    menu.containerId, 37);
                                    }));
            residencyButton.setTooltip(
                    Tooltip.create(Component.translatable("gui.earths_core.residency_hint")));
            normalWidgets.add(residencyButton);
        } else if (menu.kind().telemetry()) {
            button(0, "start_stop", 57, 130, 60);
            button(34, "telemetry_shield", 120, 130, 50);
            button(35, "telemetry_repair", 173, 130, 49);
            if (com.liulichaoxi.earthscore.telemetry.RelayResidency.available(menu.kind())) {
                residencyButton =
                        addRenderableWidget(
                                UiTheme.button(
                                        Component.translatable("gui.earths_core.residency"),
                                        leftPos + 12,
                                        topPos + 100,
                                        77,
                                        18,
                                        b -> {
                                            if (minecraft != null && minecraft.gameMode != null)
                                                minecraft.gameMode.handleInventoryButtonClick(
                                                        menu.containerId, 37);
                                        }));
                residencyButton.setTooltip(
                        Tooltip.create(Component.translatable("gui.earths_core.residency_hint")));
                normalWidgets.add(residencyButton);
            }
            if (menu.kind() == MachineKind.PROBE_LAUNCHER) {
                button(30, "probe_launch", 12, 100, 58);
                button(31, "probe_cancel", 73, 100, 58);
                button(32, "probe_target", 134, 100, 58);
                button(33, "probe_collect", 195, 100, 55);
                button(36, "probe_resume", 253, 100, 55);
            }
        } else if (menu.kind() == MachineKind.CORE_MINER) {
            productionSwitch = button(0, "start_stop", 63, 130, 73);
            button(
                    com.liulichaoxi.earthscore.mining.CoreMinerRuntime.CHANGE_PROFILE,
                    "miner_change_profile",
                    140,
                    130,
                    82);
        } else if (menu.kind().recipeMachine()) {
            productionSwitch = button(0, "start_stop", 73, 130, 110);
            if (menu.kind() == MachineKind.HPHT_PRESS) {
                button(48, "lab_temperature", 15, 100, 90);
                button(49, "lab_pressure", 111, 100, 90);
            }
        } else {
            button(
                    0,
                    menu.kind() == MachineKind.SEISMOMETER
                                    || menu.kind() == MachineKind.GEOPHYSICAL_SCANNER
                                    || menu.kind() == MachineKind.SURVEY_STATION
                                    || menu.kind() == MachineKind.STIMULATION_PUMP
                            ? "survey"
                            : "start_stop",
                    74,
                    130,
                    105);
            if (menu.kind() == MachineKind.DRILL_CONTROLLER)
                button(20, "auto_support", 194, 100, 110);
        }
        if (menu.kind().batchMachine()) {
            batchButton = button(ProductionBatch.CHANGE, "batch_continuous", 207, 100, 100);
            batchButton.setTooltip(
                    Tooltip.create(Component.translatable("gui.earths_core.batch_hint")));
        }
        if (com.liulichaoxi.earthscore.menu.EngineeringArchive.available(menu)) {
            var b =
                    addRenderableWidget(
                            UiTheme.button(
                                    Component.translatable("gui.earths_core.atlas_open"),
                                    leftPos + 256,
                                    topPos + 6,
                                    53,
                                    15,
                                    w -> {
                                        if (thermal != null) thermal.show(false);
                                        archive.show(true);
                                        normalWidgets.forEach(widget -> widget.visible = false);
                                    }));
            normalWidgets.add(b);
        }
        if (sectionAvailable()) {
            var b =
                    addRenderableWidget(
                            UiTheme.button(
                                    Component.translatable("gui.earths_core.section_open"),
                                    leftPos + 196,
                                    topPos + 6,
                                    56,
                                    15,
                                    w -> {
                                        knownSection.show(true);
                                        archive.show(false);
                                        normalWidgets.forEach(widget -> widget.visible = false);
                                    }));
            normalWidgets.add(b);
        }
        if (ports == null) ports = new AutomationPortPanel(menu, font);
        ports.init(leftPos - 40, topPos, w -> addRenderableWidget(w));
        if (!menu.kind().conduit()) {
            var portButton =
                    addRenderableWidget(
                            UiTheme.button(
                                    Component.translatable("gui.earths_core.ports_open"),
                                    leftPos + 12,
                                    topPos + 172,
                                    60,
                                    15,
                                    b -> openPorts()));
            portButton.setTooltip(
                    Tooltip.create(
                            Component.translatable("gui.earths_core.ports_restriction_hint")));
            normalWidgets.add(portButton);
        }
        if (archive == null) archive = new EngineeringArchivePanel(menu, font);
        archive.init(leftPos - 40, topPos, w -> addRenderableWidget(w));
        if (knownSection == null) knownSection = new KnownSectionPanel(menu, font);
        knownSection.init(leftPos - 40, topPos, w -> addRenderableWidget(w));
        if (menu.kind().wellhead()) {
            if (thermal == null) thermal = new ThermalFieldPanel(menu, font);
            thermal.init(leftPos - 40, topPos, w -> addRenderableWidget(w));
            var b =
                    addRenderableWidget(
                            UiTheme.button(
                                    Component.translatable("gui.earths_core.thermal_open"),
                                    leftPos + 150,
                                    topPos + 6,
                                    35,
                                    15,
                                    w -> {
                                        openThermal();
                                    }));
            normalWidgets.add(b);
        }
        normalWidgets.forEach(
                w ->
                        w.visible =
                                !archive.open()
                                        && !knownSection.open()
                                        && !thermalOpen()
                                        && !portsOpen());
    }

    private boolean sectionAvailable() {
        return menu.kind() == MachineKind.GEOLOGICAL_TERMINAL
                || menu.kind() == MachineKind.ENGINEERING_CONSOLE;
    }

    private Button button(int id, String key, int x, int y, int w) {
        String display =
                switch (key) {
                    case "logging", "project", "project_mode", "seal", "injection" ->
                            "action_" + key;
                    default -> key;
                };
        var button =
                addRenderableWidget(
                        UiTheme.button(
                                Component.translatable("gui.earths_core." + display),
                                leftPos + x,
                                topPos + y,
                                w,
                                18,
                                b -> {
                                    if (minecraft != null && minecraft.gameMode != null)
                                        minecraft.gameMode.handleInventoryButtonClick(
                                                menu.containerId, id);
                                }));
        button.setTooltip(
                Tooltip.create(
                        Component.translatable(
                                key.equals("cargo_water")
                                        ? "gui.earths_core.cargo_water_reserve_hint"
                                        : "gui.earths_core." + key)));
        normalWidgets.add(button);
        return button;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        UiTheme.panel(
                g,
                menu.kind() == MachineKind.COMPLETION_MANIFOLD
                        ? "shale_panel"
                        : "engineering_panel",
                x,
                y,
                imageWidth,
                imageHeight);
        if (menu.kind() == MachineKind.COMPLETION_MANIFOLD) {
            for (int i = 0; i < 4; i++) {
                int bx = x + 17 + i * 72;
                g.fill(bx, y + 91, bx + 65, y + 94, 0xff233848);
                g.fill(
                        bx,
                        y + 91,
                        bx + 65 * Math.clamp(menu.value(201) - i * 8, 0, 8) / 8,
                        y + 92,
                        UiTheme.TEAL);
                if (menu.value(202) > i) g.fill(bx, y + 93, bx + 65, y + 94, UiTheme.AMBER);
            }
        }
        g.fill(x + 11, y + 154, x + 11 + 143 * menu.value(0) / 6400, y + 157, UiTheme.AMBER);
        int rightGauge =
                menu.kind().recipeMachine()
                        ? 143 * MachinePreview.openSlots(menu) / 4
                        : 143 * menu.value(1) / 16000;
        g.fill(x + 165, y + 154, x + 165 + rightGauge, y + 157, UiTheme.TEAL);
        for (int i = 1; i < 8; i++) {
            g.fill(x + 11 + i * 18, y + 154, x + 12 + i * 18, y + 157, 0xff583f30);
            g.fill(x + 165 + i * 18, y + 154, x + 166 + i * 18, y + 157, 0xff27515e);
        }
    }

    private void text(GuiGraphics g, Component text, int x, int y, int width, int color) {
        g.drawString(font, UiText.ellipsize(font, text.getString(), width), x, y, color, false);
        if (font.width(text) > width) hoverText.add(new HoverText(text, x, y, width, 10));
    }

    private void line(GuiGraphics g, String key, Object value, int x, int y) {
        text(
                g,
                Component.translatable("gui.earths_core." + key, value),
                x,
                y,
                y == 120
                        ? (x < 170 ? 151 : 127)
                        : menu.kind().wellhead() ? (x < 170 ? 145 : 133) : x == 15 ? 285 : 300 - x,
                UiTheme.DATA);
    }

    private void hint(
            GuiGraphics g, Component text, int x, int y, int width, int height, int color) {
        UiText.bounded(g, font, text, x, y, width, height, color);
        hoverText.add(new HoverText(text, x, y, width, height));
    }

    private Component unknown() {
        return Component.translatable("gui.earths_core.unknown");
    }

    private static String depth(int metres) {
        return metres < 10000
                ? metres + " m"
                : String.format(java.util.Locale.ROOT, "%.1f km", metres / 1000.0);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        hoverText.clear();
        text(
                g,
                title,
                18,
                7,
                sectionAvailable()
                        ? 172
                        : menu.kind() == MachineKind.ROVER_DOCK
                                        || menu.kind() == MachineKind.DEEP_CARGO_PORT
                                ? 187
                                : menu.kind().wellhead() ? 126 : 232,
                UiTheme.TITLE);
        line(g, "energy", menu.value(0) * 10, 10, 120);
        if (menu.kind().recipeMachine()) {
            line(g, "output_space", MachinePreview.openSlots(menu), 180, 120);
        } else {
            line(g, "tank", menu.value(1), 180, 120);
        }
        MachinePreview.draw(g, menu, this::text);
        if (menu.kind() == MachineKind.CORE_MINER) {
            CoreMinerPanel.draw(g, menu, this::text);
            ProductionPanel.drawBatch(g, menu, this::text);
        } else if (menu.kind() == MachineKind.COMPLETION_MANIFOLD) {
            int state =
                    Math.clamp(
                            menu.value(198),
                            0,
                            com.liulichaoxi.earthscore.production.ShaleManifoldRuntime.Status
                                            .values()
                                            .length
                                    - 1);
            int result =
                    Math.clamp(
                            menu.value(199),
                            0,
                            com.liulichaoxi.earthscore.production.ShaleDevelopmentData.Result
                                            .values()
                                            .length
                                    - 1);
            Component status =
                    state
                                    == com.liulichaoxi.earthscore.production.ShaleManifoldRuntime
                                            .Status.WORKING
                                            .ordinal()
                            ? Component.translatable(
                                    "gui.earths_core.shale_result_"
                                            + com.liulichaoxi.earthscore.production
                                                    .ShaleDevelopmentData.Result.values()[result]
                                                    .name()
                                                    .toLowerCase(java.util.Locale.ROOT))
                            : Component.translatable(
                                    "gui.earths_core.shale_state_"
                                            + com.liulichaoxi.earthscore.production
                                                    .ShaleManifoldRuntime.Status.values()[state]
                                                    .name()
                                                    .toLowerCase(java.util.Locale.ROOT));
            int observed = Math.clamp(menu.value(223), 0, 3);
            if (observed > 0)
                status =
                        Component.translatable("gui.earths_core.shale_source_" + observed)
                                .copy()
                                .append(" · ")
                                .append(status);
            text(g, status, 15, 29, 285, UiTheme.DATA);
            text(
                    g,
                    menu.value(206) == 1
                            ? Component.translatable(
                                    "gui.earths_core.shale_bound",
                                    EngineeringMenu.joinWords(menu.value(207), menu.value(208)),
                                    EngineeringMenu.joinWords(menu.value(209), menu.value(210)),
                                    menu.value(200))
                            : Component.translatable("gui.earths_core.shale_no_well"),
                    15,
                    42,
                    285,
                    UiTheme.TEAL);
            String[] directions = {"north", "east", "south", "west"};
            text(
                    g,
                    Component.translatable(
                            "gui.earths_core.shale_progress",
                            Component.translatable(
                                    "direction.earths_core."
                                            + directions[Math.clamp(menu.value(205), 0, 3)]),
                            menu.value(201),
                            menu.value(202),
                            menu.value(204)),
                    15,
                    55,
                    285,
                    UiTheme.AMBER);
            text(
                    g,
                    Component.translatable(
                            "gui.earths_core.shale_fluids",
                            menu.value(1),
                            menu.value(91),
                            menu.value(93)),
                    15,
                    68,
                    285,
                    UiTheme.DATA);
            text(
                    g,
                    Component.translatable(
                            "gui.earths_core.shale_account",
                            EngineeringMenu.joinWords(menu.value(215), menu.value(216)),
                            EngineeringMenu.joinWords(menu.value(217), menu.value(218)),
                            menu.value(219)),
                    15,
                    81,
                    285,
                    UiTheme.SECONDARY);
            hint(
                    g,
                    Component.translatable(
                            menu.value(214) == 1
                                    ? "gui.earths_core.shale_infinite_hint"
                                    : "gui.earths_core.shale_slots_hint"),
                    61,
                    131,
                    160,
                    17,
                    UiTheme.INK);
            UiText.bounded(
                    g,
                    font,
                    Component.translatable("gui.earths_core.shale_ports_short"),
                    13,
                    192,
                    57,
                    55,
                    UiTheme.INK);
            hoverText.add(
                    new HoverText(
                            Component.translatable("gui.earths_core.shale_ports_hint"),
                            13,
                            192,
                            57,
                            55));
        } else if (menu.kind() == MachineKind.WELL_LOGGER) {
            text(
                    g,
                    Component.translatable(
                            "gui.earths_core.logging_status",
                            Component.translatable(
                                    "gui.earths_core.logging_state_"
                                            + Math.clamp(menu.value(180), 0, 24))),
                    15,
                    29,
                    285,
                    UiTheme.DATA);
            text(
                    g,
                    menu.value(197) == 1
                            ? Component.translatable(
                                    "gui.earths_core.logging_selected",
                                    EngineeringMenu.joinWords(menu.value(192), menu.value(193)),
                                    menu.value(196),
                                    EngineeringMenu.joinWords(menu.value(194), menu.value(195)))
                            : Component.translatable("gui.earths_core.logging_no_well"),
                    15,
                    42,
                    285,
                    UiTheme.TEAL);
            text(
                    g,
                    Component.translatable(
                            "gui.earths_core.logging_depths",
                            depth(menu.value(183) & 65535),
                            depth(menu.value(185) & 65535)),
                    15,
                    55,
                    285,
                    UiTheme.AMBER);
            text(
                    g,
                    Component.translatable(
                            "gui.earths_core.logging_progress",
                            menu.value(181),
                            menu.value(182),
                            menu.value(189)),
                    15,
                    68,
                    285,
                    UiTheme.DATA);
            text(
                    g,
                    Component.translatable(
                            "gui.earths_core.logging_costs",
                            menu.value(186),
                            menu.value(187),
                            menu.value(188)),
                    15,
                    81,
                    285,
                    UiTheme.SECONDARY);
        } else if (menu.kind().wellhead()) {
            line(g, "depth", depth(menu.depthMetres()), 15, 29);
            line(
                    g,
                    "temperature",
                    String.format(
                            java.util.Locale.ROOT,
                            "%.1f/%.1f",
                            (menu.value(4) & 65535) / 10.0,
                            (menu.value(26) & 65535) / 10.0),
                    15,
                    42);
            line(
                    g,
                    "pressure",
                    menu.pressureMPa() > 1000
                            ? String.format(
                                    java.util.Locale.ROOT, "%.2f GPa", menu.pressureMPa() / 1000)
                            : String.format(java.util.Locale.ROOT, "%.2f MPa", menu.pressureMPa()),
                    15,
                    55);
            if (menu.kind() == MachineKind.WELLHEAD) {
                line(
                        g,
                        "mud_weight",
                        String.format(java.util.Locale.ROOT, "%.2f", menu.value(9) / 100.0),
                        15,
                        68);
                line(
                        g,
                        "mode_label",
                        Component.translatable(
                                menu.value(31) > 0
                                        ? EarthLayer.values()[menu.value(30)].key()
                                        : WellMode.values()[menu.value(11)].key()),
                        15,
                        81);
            } else {
                var facing =
                        menu.machine
                                .getBlockState()
                                .getValue(com.liulichaoxi.earthscore.machine.MachineBlock.FACING);
                var port =
                        menu.kind() == MachineKind.PRODUCTION_WELLHEAD
                                ? facing.getClockWise()
                                : facing.getCounterClockWise();
                line(
                        g,
                        "mode_label",
                        Component.translatable(WellMode.values()[menu.value(11)].key())
                                .copy()
                                .append(" / ")
                                .append(
                                        Component.translatable(
                                                "direction.earths_core." + port.getName())),
                        15,
                        68);
                if (menu.kind() == MachineKind.INJECTION_WELLHEAD)
                    line(g, "makeup_water", menu.value(91), 15, 81);
                else if (menu.value(2) == FluidKind.WELL_FLUID.ordinal() + 1)
                    text(
                            g,
                            Component.translatable(
                                    "gui.earths_core.mixture",
                                    menu.value(97),
                                    menu.value(98),
                                    menu.value(99)),
                            15,
                            81,
                            145,
                            UiTheme.TEAL);
                else line(g, "thermal_reserve", menu.value(101), 15, 81);
            }
            line(g, "integrity", menu.value(6), 170, 29);
            line(g, "wear", menu.value(7), 170, 42);
            line(g, "casing_depth", depth(menu.casingMetres()), 170, 55);
            line(
                    g,
                    "fluid",
                    menu.value(16) == 0
                            ? unknown()
                            : Component.translatable(
                                    FluidKind.values()[menu.value(16) - 1].translationKey()),
                    170,
                    68);
            text(
                    g,
                    Component.translatable(WellStatus.values()[menu.value(10)].key()),
                    170,
                    81,
                    133,
                    UiTheme.AMBER);
            hoverText.add(
                    new HoverText(
                            Component.translatable("gui.earths_core.diagnostics_hint"),
                            170,
                            81,
                            133,
                            12));
            if (menu.kind() == MachineKind.WELLHEAD) {
                int target = EngineeringMenu.joinWords(menu.value(46), menu.value(47));
                hint(
                        g,
                        Component.translatable(
                                "gui.earths_core.target_short",
                                target == 0
                                        ? Component.translatable("gui.earths_core.unlimited")
                                        : depth(target)),
                        13,
                        210,
                        57,
                        24,
                        UiTheme.INK);
                text(
                        g,
                        Component.translatable(
                                "gui.earths_core.mode_short",
                                Component.translatable(
                                        "gui.earths_core."
                                                + new String[] {"balanced", "careful", "fast"}
                                                        [menu.value(48)])),
                        13,
                        235,
                        57,
                        UiTheme.INK);
            } else
                hint(
                        g,
                        Component.translatable(
                                menu.kind() == MachineKind.PRODUCTION_WELLHEAD
                                        ? "gui.earths_core.production_role"
                                        : "gui.earths_core.injection_role"),
                        13,
                        210,
                        57,
                        34,
                        UiTheme.INK);
        } else if (menu.kind().thermalPlant()) {
            line(
                    g,
                    "plant_state",
                    Component.translatable(
                            "gui.earths_core.plant_state_" + Math.clamp(menu.value(85), 0, 10)),
                    15,
                    29);
            String[] ports =
                    switch (menu.kind()) {
                        case HEAT_EXCHANGER ->
                                new String[] {"hot_feed", "working_water", "return_water", "steam"};
                        case STEAM_TURBINE -> new String[] {"steam_feed", "exhaust_output"};
                        case COOLING_TOWER -> new String[] {"exhaust_feed", "condensate_output"};
                        default ->
                                new String[] {
                                    "mixed_feed", "oil_output", "gas_output", "water_output"
                                };
                    };
            for (int i = 0; i < ports.length; i++) port(g, ports[i], i, 45 + i * 12);
            int y = ports.length == 4 ? 98 : 77;
            text(
                    g,
                    Component.translatable(
                            "gui.earths_core.heat_flow", menu.value(87), menu.value(88)),
                    15,
                    y,
                    177,
                    UiTheme.AMBER);
            text(
                    g,
                    Component.translatable("gui.earths_core.heat_rejected", menu.value(89)),
                    194,
                    y,
                    112,
                    UiTheme.SECONDARY);
            if (menu.kind() == MachineKind.STEAM_TURBINE)
                line(g, "generated", menu.value(17), 15, 91);
            hint(
                    g,
                    Component.translatable(
                            "gui.earths_core."
                                    + (menu.kind() == MachineKind.GAS_SEPARATOR
                                            ? "separator"
                                            : menu.kind().id())
                                    + "_hint"),
                    15,
                    110,
                    285,
                    15,
                    UiTheme.SECONDARY);
        } else if (menu.kind() == MachineKind.HABITAT_CONTROLLER) {
            line(
                    g,
                    "habitat_state",
                    Component.translatable(
                            "gui.earths_core.habitat_state_" + Math.clamp(menu.value(139), 0, 12)),
                    15,
                    29);
            text(
                    g,
                    Component.translatable(
                            "gui.earths_core.habitat_room",
                            menu.value(142),
                            menu.value(143),
                            menu.value(144)),
                    15,
                    42,
                    285,
                    UiTheme.DATA);
            text(
                    g,
                    Component.translatable(
                            "gui.earths_core.habitat_air", menu.value(140), menu.value(141)),
                    15,
                    55,
                    285,
                    UiTheme.TEAL);
            text(
                    g,
                    Component.translatable(
                            "gui.earths_core.telemetry_protection",
                            menu.value(124),
                            menu.value(125) == 0
                                    ? unknown()
                                    : Component.translatable(
                                            CasingGrade.values()[
                                                    Math.clamp(menu.value(125) - 1, 0, 5)]
                                                    .key())),
                    15,
                    68,
                    285,
                    UiTheme.DATA);
            text(
                    g,
                    Component.translatable(
                            "gui.earths_core.habitat_cost",
                            menu.value(145),
                            menu.value(146),
                            menu.value(147)),
                    15,
                    81,
                    285,
                    UiTheme.AMBER);
            var record =
                    Component.translatable(
                            "gui.earths_core.habitat_record",
                            menu.value(148),
                            menu.value(149),
                            menu.value(150));
            text(g, record, 94, 100, 212, UiTheme.SECONDARY);
            hoverText.add(
                    new HoverText(
                            record.copy()
                                    .append("\n")
                                    .append(Component.translatable("gui.earths_core.habitat_hint")),
                            94,
                            100,
                            212,
                            10));
        } else if (menu.kind() == MachineKind.ROVER_DOCK) {
            boolean submersible =
                    menu.value(155) == 2
                            || menu.getSlot(0)
                                    .getItem()
                                    .is(
                                            com.liulichaoxi.earthscore.registry.ModContent
                                                    .CORE_SUBMERSIBLE);
            text(
                    g,
                    Component.translatable(
                            submersible
                                    ? "gui.earths_core.submersible_state"
                                    : "gui.earths_core.rover_state",
                            Component.translatable(
                                    "gui.earths_core.rover_state_"
                                            + Math.clamp(menu.value(154), 0, 13))),
                    15,
                    29,
                    285,
                    UiTheme.DATA);
            text(
                    g,
                    Component.translatable(
                            "gui.earths_core.rover_supplies",
                            menu.value(156) * 10,
                            menu.value(157),
                            menu.value(158)),
                    15,
                    42,
                    285,
                    UiTheme.TEAL);
            text(
                    g,
                    Component.translatable(
                            "gui.earths_core.rover_operation",
                            Component.translatable(
                                    "gui.earths_core.rover_phase_"
                                            + Math.clamp(menu.value(159), 0, 4)),
                            menu.value(160),
                            menu.value(161)),
                    15,
                    55,
                    285,
                    UiTheme.AMBER);
            text(
                    g,
                    Component.translatable(
                            "gui.earths_core.rover_ratings",
                            menu.value(125) == 0
                                    ? unknown()
                                    : Component.translatable(
                                            CasingGrade.values()[
                                                    Math.clamp(menu.value(125) - 1, 0, 5)]
                                                    .key()),
                            menu.value(162) == 0
                                    ? unknown()
                                    : Component.translatable(
                                            CasingGrade.values()[
                                                    Math.clamp(menu.value(162) - 1, 0, 5)]
                                                    .key())),
                    15,
                    68,
                    285,
                    UiTheme.DATA);
            var note =
                    menu.value(164) == 1
                            ? Component.translatable("gui.earths_core.phase_liner_active")
                            : Component.translatable(
                                    submersible
                                            ? "gui.earths_core.submersible_hint"
                                            : "gui.earths_core.rover_hint");
            hint(g, note, 15, 81, 285, 14, UiTheme.SECONDARY);
        } else if (menu.kind() == MachineKind.DEEP_CARGO_PORT) {
            if (cargoBatchButton != null) {
                cargoBatchButton.setMessage(
                        Component.translatable(
                                "gui.earths_core.cargo_batch", menu.value(243) / 1000));
                cargoBatchButton.setTooltip(
                        Tooltip.create(Component.translatable("gui.earths_core.cargo_batch_hint")));
            }
            if (cargoReserveButton != null) {
                cargoReserveButton.active = menu.value(242) > 0;
                cargoReserveButton.setMessage(
                        Component.translatable("gui.earths_core.cargo_reserve", menu.value(242)));
                int staged = menu.value(242);
                if (staged > 0 && menu.value(172) == 1)
                    staged +=
                            10
                                    + 60 * (menu.value(173) == 1 ? menu.value(243) / 1000 : 1)
                                    + (menu.value(173) == 1 ? menu.value(243) : 0);
                cargoReserveButton.setTooltip(
                        Tooltip.create(
                                Component.translatable("gui.earths_core.cargo_reserve_toggle_hint")
                                        .copy()
                                        .append("\n")
                                        .append(
                                                Component.translatable(
                                                        "gui.earths_core.cargo_auto_precharge",
                                                        staged))));
            }
            text(
                    g,
                    Component.translatable(
                            "gui.earths_core.cargo_status",
                            Component.translatable(
                                    "gui.earths_core.cargo_state_"
                                            + Math.clamp(menu.value(164), 0, 14))),
                    15,
                    29,
                    285,
                    UiTheme.DATA);
            var layer =
                    menu.value(171) == 0
                            ? null
                            : com.liulichaoxi.earthscore.world.DeepLayer.fromId(
                                    menu.value(171) - 1);
            text(
                    g,
                    Component.translatable(
                            "gui.earths_core.cargo_destination",
                            layer == null
                                    ? unknown()
                                    : Component.translatable(
                                            "realm.earths_core."
                                                    + layer.name()
                                                            .toLowerCase(java.util.Locale.ROOT)),
                            EngineeringMenu.joinWords(menu.value(175), menu.value(176)),
                            menu.value(179),
                            EngineeringMenu.joinWords(menu.value(177), menu.value(178))),
                    15,
                    42,
                    285,
                    UiTheme.TEAL);
            text(
                    g,
                    Component.translatable(
                            "gui.earths_core.cargo_manifest",
                            menu.value(166),
                            menu.value(170),
                            menu.value(169),
                            menu.value(174)),
                    15,
                    55,
                    285,
                    UiTheme.AMBER);
            text(
                    g,
                    Component.translatable(
                            "gui.earths_core.cargo_budget",
                            menu.value(167) * 10,
                            menu.value(168),
                            Component.translatable(menu.value(172) == 1 ? "gui.yes" : "gui.no"),
                            Component.translatable(menu.value(173) == 1 ? "gui.yes" : "gui.no")),
                    15,
                    68,
                    285,
                    UiTheme.DATA);
            hint(
                    g,
                    Component.translatable("gui.earths_core.cargo_hint"),
                    15,
                    81,
                    285,
                    14,
                    UiTheme.SECONDARY);
        } else if (menu.kind() == MachineKind.ENGINEERING_CONSOLE) {
            text(
                    g,
                    Component.translatable("science.earths_core.workbench"),
                    15,
                    29,
                    285,
                    UiTheme.DATA);
            hint(
                    g,
                    Component.translatable("science.earths_core.workbench_hint"),
                    15,
                    45,
                    285,
                    48,
                    UiTheme.SECONDARY);
        } else if (menu.kind() == MachineKind.PRESSURE_FEEDTHROUGH) {
            hint(
                    g,
                    Component.translatable("gui.earths_core.feedthrough_hint"),
                    15,
                    29,
                    285,
                    64,
                    UiTheme.DATA);
        } else if (menu.kind().telemetry()) {
            line(
                    g,
                    "telemetry_state",
                    Component.translatable(
                            "gui.earths_core.telemetry_state_"
                                    + Math.clamp(menu.value(122), 0, 11)),
                    15,
                    29);
            text(
                    g,
                    Component.translatable(
                            "gui.earths_core.telemetry_link",
                            Component.translatable(
                                    "gui.earths_core.telemetry_link_"
                                            + Math.clamp(menu.value(123), 0, 2)),
                            menu.value(133)),
                    15,
                    43,
                    285,
                    UiTheme.DATA);
            text(
                    g,
                    Component.translatable(
                            "gui.earths_core.telemetry_protection",
                            menu.value(124),
                            menu.value(125) == 0
                                    ? unknown()
                                    : Component.translatable(
                                            CasingGrade.values()[
                                                    Math.clamp(menu.value(125) - 1, 0, 5)]
                                                    .key())),
                    15,
                    57,
                    285,
                    UiTheme.DATA);
            if (menu.kind() == MachineKind.PROBE_LAUNCHER) {
                text(
                        g,
                        Component.translatable(
                                "gui.earths_core.probe_progress",
                                depth(EngineeringMenu.joinWords(menu.value(131), menu.value(132))),
                                depth(EngineeringMenu.joinWords(menu.value(126), menu.value(127))),
                                menu.value(129),
                                menu.value(130)),
                        15,
                        71,
                        285,
                        UiTheme.AMBER);
                text(
                        g,
                        Component.translatable(
                                "gui.earths_core.probe_state",
                                Component.translatable(
                                        "gui.earths_core.probe_state_" + menu.value(128)),
                                menu.value(135),
                                menu.value(134)),
                        15,
                        85,
                        285,
                        UiTheme.TEAL);
            } else {
                text(
                        g,
                        Component.translatable(
                                "gui.earths_core.telemetry_observations",
                                menu.value(134),
                                menu.value(129)),
                        15,
                        71,
                        285,
                        UiTheme.AMBER);
                text(
                        g,
                        Component.translatable("gui.earths_core.telemetry_hint"),
                        15,
                        86,
                        285,
                        UiTheme.SECONDARY);
            }
        } else if (menu.kind().surveyInstrument()) {
            line(
                    g,
                    "survey_state",
                    Component.translatable(
                            "gui.earths_core.survey_state_" + Math.clamp(menu.value(111), 0, 5)),
                    15,
                    29);
            text(
                    g,
                    Component.translatable(
                            "gui.earths_core.survey_settings",
                            Component.translatable(
                                    "gui.earths_core.survey_profile_" + menu.value(110)),
                            menu.value(114),
                            menu.value(121)),
                    15,
                    43,
                    285,
                    UiTheme.DATA);
            text(
                    g,
                    Component.translatable(
                            "gui.earths_core.survey_scope",
                            menu.value(120),
                            menu.value(120),
                            depth(menu.value(119))),
                    15,
                    57,
                    285,
                    UiTheme.DATA);
            text(
                    g,
                    Component.translatable(
                            "gui.earths_core.survey_progress", menu.value(112), menu.value(113)),
                    15,
                    71,
                    285,
                    UiTheme.AMBER);
            var method = com.liulichaoxi.earthscore.survey.SurveyMethod.forMachine(menu.kind());
            text(
                    g,
                    menu.value(117) == 0
                            ? Component.translatable("gui.earths_core.survey_no_result")
                            : Component.translatable(
                                    "gui.earths_core.survey_last",
                                    SurveyText.value(method, menu.value(115), menu.value(116)),
                                    menu.value(117)),
                    15,
                    85,
                    285,
                    UiTheme.TEAL);
            text(
                    g,
                    Component.translatable("gui.earths_core.survey_indirect"),
                    15,
                    99,
                    285,
                    UiTheme.SECONDARY);
        } else if (menu.kind() == MachineKind.DESCENT_CAPSULE) {
            var names =
                    new String[] {"surface", "mantle", "outer_core", "inner_core", "lower_mantle"};
            line(
                    g,
                    "current_layer",
                    menu.value(103) > 0
                            ? Component.translatable(
                                    "realm.earths_core."
                                            + names[Math.clamp(menu.value(103) - 1, 0, 4)])
                            : unknown(),
                    15,
                    29);
            line(
                    g,
                    "realm",
                    Component.translatable(
                            "realm.earths_core." + names[Math.clamp(menu.value(37), 0, 4)]),
                    15,
                    43);
            line(
                    g,
                    "boundary",
                    Component.translatable("gui.earths_core.boundary_" + menu.value(104)),
                    15,
                    57);
            text(
                    g,
                    Component.translatable(
                            "gui.earths_core.slice_conditions",
                            depth(EngineeringMenu.joinWords(menu.value(105), menu.value(106))),
                            menu.value(107),
                            String.format(java.util.Locale.ROOT, "%.1f", menu.value(108) / 10.0)),
                    15,
                    71,
                    285,
                    UiTheme.AMBER);
            text(
                    g,
                    Component.translatable("gui.earths_core.capsule_hint"),
                    15,
                    85,
                    285,
                    UiTheme.SECONDARY);
        } else if (menu.kind() == MachineKind.SEISMOMETER
                || menu.kind() == MachineKind.GEOPHYSICAL_SCANNER) {
            line(g, "confidence", menu.value(12), 15, 29);
            line(
                    g,
                    "province",
                    menu.value(20) == 0
                            ? unknown()
                            : Component.translatable(
                                    GeoProvinceType.values()[menu.value(20) - 1].translationKey()),
                    15,
                    42);
            text(
                    g,
                    menu.value(21) > 0
                            ? Component.translatable(
                                    "gui.earths_core.moho_candidate",
                                    String.format(
                                            java.util.Locale.ROOT, "%.1f", menu.value(21) / 10.0))
                            : Component.translatable("gui.earths_core.moho_unknown"),
                    15,
                    55,
                    285,
                    UiTheme.DATA);
            line(g, "heat_flow", menu.value(22), 15, 68);
            text(
                    g,
                    menu.value(12) == 0
                            ? unknown()
                            : menu.value(15) == 0
                                    ? Component.translatable("gui.earths_core.no_potential")
                                    : Component.translatable(
                                            "gui.earths_core.potential",
                                            menu.value(14),
                                            menu.value(15)),
                    15,
                    81,
                    285,
                    UiTheme.AMBER);
        } else if (menu.kind() == MachineKind.GEOLOGICAL_TERMINAL) {
            text(
                    g,
                    Component.translatable(
                            "gui.earths_core.archive",
                            menu.value(81) == 0
                                    ? Component.translatable("gui.earths_core.local_section")
                                    : menu.value(81) + " / " + menu.value(76)),
                    15,
                    29,
                    239,
                    UiTheme.DATA);
            text(
                    g,
                    Component.translatable(
                            "gui.earths_core.array_quality", menu.value(50), menu.value(51)),
                    15,
                    43,
                    239,
                    UiTheme.DATA);
            if (menu.value(81) > 0)
                text(
                        g,
                        Component.translatable(
                                "gui.earths_core.archive_well",
                                depth(EngineeringMenu.joinWords(menu.value(77), menu.value(78))),
                                menu.value(80)),
                        15,
                        57,
                        239,
                        UiTheme.DATA);
            else if (menu.value(50) > 0 && menu.value(15) > 0)
                text(
                        g,
                        Component.translatable(
                                "gui.earths_core.potential", menu.value(14), menu.value(15)),
                        15,
                        57,
                        239,
                        UiTheme.DATA);
            else if (menu.value(50) > 0)
                text(
                        g,
                        Component.translatable("gui.earths_core.no_potential"),
                        15,
                        57,
                        239,
                        UiTheme.DATA);
            if (menu.value(50) > 0) {
                for (int i = 0; i < 8; i++) {
                    int rock = menu.value(52 + i * 3);
                    if (rock <= 0 || rock > RockType.values().length) continue;
                    int from = menu.value(53 + i * 3), to = menu.value(54 + i * 3);
                    int y = 29 + from * 59 / 5000, end = 29 + to * 59 / 5000;
                    g.fill(262, y, 300, Math.max(y + 1, end), RockType.values()[rock - 1].color());
                    hoverText.add(
                            new HoverText(
                                    Component.translatable(
                                                    RockType.values()[rock - 1].translationKey())
                                            .copy()
                                            .append(" " + from + "–" + to + " m"),
                                    262,
                                    y,
                                    38,
                                    Math.max(1, end - y)));
                }
                text(
                        g,
                        Component.translatable("gui.earths_core.evidence"),
                        15,
                        76,
                        239,
                        UiTheme.AMBER);
            } else
                hint(
                        g,
                        Component.translatable("gui.earths_core.archive_empty"),
                        15,
                        72,
                        240,
                        20,
                        UiTheme.AMBER);
        } else if (menu.kind().recipeMachine()) {
            ProductionPanel.draw(g, menu, this::text);
        } else {
            line(
                    g,
                    "activity",
                    Component.translatable(
                            menu.value(24) == 0
                                    ? "gui.earths_core.disabled"
                                    : menu.kind() == MachineKind.DRILL_CONTROLLER
                                            ? menu.value(84) == 1
                                                    ? "gui.earths_core.auto_support_on"
                                                    : "gui.earths_core.auto_support_off"
                                            : menu.value(25) == 1
                                                    ? "gui.earths_core.ready"
                                                    : "gui.earths_core.waiting"),
                    15,
                    29);
            if (menu.kind() == MachineKind.FUEL_GENERATOR
                    || menu.kind() == MachineKind.TURBINE_GENERATOR) {
                line(g, "fuel_left", menu.value(23), 15, 44);
                line(g, "generated", menu.value(17), 15, 59);
                hint(
                        g,
                        Component.translatable("gui.earths_core.generator_hint"),
                        15,
                        72,
                        285,
                        20,
                        UiTheme.SECONDARY);
            } else if (menu.kind() == MachineKind.MUD_PUMP) {
                line(
                        g,
                        "water_source",
                        Component.translatable(
                                menu.value(25) == 1
                                        ? "gui.earths_core.connected"
                                        : "gui.earths_core.disconnected"),
                        15,
                        44);
                hint(
                        g,
                        Component.translatable("gui.earths_core.pump_hint"),
                        15,
                        60,
                        285,
                        30,
                        UiTheme.SECONDARY);
            } else if (menu.kind() == MachineKind.COOLING_UNIT
                    || menu.kind() == MachineKind.ACTIVE_COOLER) {
                hint(
                        g,
                        Component.translatable(
                                menu.kind() == MachineKind.ACTIVE_COOLER
                                        ? "gui.earths_core.active_cooler_hint"
                                        : "gui.earths_core.cooler_hint"),
                        15,
                        47,
                        285,
                        44,
                        UiTheme.SECONDARY);
            } else if (menu.kind() == MachineKind.WELL_STABILIZER
                    || menu.kind() == MachineKind.PLASMA_DRIVE
                    || menu.kind() == MachineKind.LIFE_SUPPORT_STATION) {
                hint(
                        g,
                        Component.translatable("gui.earths_core." + menu.kind().id() + "_hint"),
                        15,
                        47,
                        285,
                        44,
                        UiTheme.SECONDARY);
            } else if (menu.kind() == MachineKind.GEOTHERMAL_GENERATOR) {
                line(g, "generated", menu.value(17), 15, 44);
                hint(
                        g,
                        Component.translatable("gui.earths_core.geothermal_hint"),
                        15,
                        61,
                        285,
                        30,
                        UiTheme.SECONDARY);
            } else {
                String hint =
                        switch (menu.kind()) {
                            case DRILL_CONTROLLER -> "controller_hint";
                            case STORAGE_TANK -> "tank_hint";
                            case SURVEY_STATION -> "array_hint";
                            case SEISMIC_SOURCE -> "source_hint";
                            case PUMPJACK -> "pumpjack_hint";
                            case GAS_SEPARATOR -> "separator_hint";
                            case STIMULATION_PUMP -> "stimulation_hint";
                            case BATTERY -> "battery_hint";
                            default -> "";
                        };
                if (!hint.isEmpty())
                    hint(
                            g,
                            Component.translatable("gui.earths_core." + hint),
                            15,
                            47,
                            285,
                            44,
                            UiTheme.SECONDARY);
            }
        }
        text(
                g,
                Component.translatable(
                        menu.kind() == MachineKind.CORE_MINER
                                ? "gui.earths_core.miner_supplies"
                                : menu.kind() == MachineKind.COMPLETION_MANIFOLD
                                        ? "gui.earths_core.shale_ports_label"
                                        : "gui.earths_core.supplies"),
                13,
                161,
                57,
                UiTheme.TITLE);
        g.drawString(font, playerInventoryTitle, 79, 161, UiTheme.TITLE, false);
        Component research =
                Component.translatable(
                        menu.value(19) == 1
                                ? "gui.earths_core.research_complete"
                                : "gui.earths_core.research_pending");
        for (Discovery discovery : Discovery.values())
            if ((menu.value(34) & (1 << discovery.ordinal())) != 0) {
                research =
                        Component.translatable(
                                "gui.earths_core.discovery_short."
                                        + discovery.name().toLowerCase(java.util.Locale.ROOT));
                hoverText.add(
                        new HoverText(Component.translatable(discovery.key()), 13, 192, 57, 16));
            }
        if (menu.kind() == MachineKind.CORE_MINER)
            hint(
                    g,
                    Component.translatable("gui.earths_core.miner_source"),
                    13,
                    193,
                    57,
                    50,
                    UiTheme.INK);
        else if (menu.kind() == MachineKind.GEOLOGICAL_TERMINAL
                || menu.kind() == MachineKind.CORE_ANALYZER
                || menu.kind() == MachineKind.HPHT_PRESS) {
            String[] nodes = {
                "seismic_array",
                "well_control",
                "thermal_reservoir",
                "high_temperature",
                "pressure_materials",
                "egs",
                "integrated_geophysics",
                "autonomous_deep_probe",
                "core_mantle_observations",
                "core_telemetry",
                "habitat_maintenance"
            };
            int y = 193, known = Integer.bitCount(menu.value(82)), skip = Math.max(0, known - 5);
            for (int i = 0; i < nodes.length; i++)
                if ((menu.value(82) & (1 << i)) != 0) {
                    if (skip-- > 0) continue;
                    text(
                            g,
                            Component.translatable("gui.earths_core.research_short." + nodes[i]),
                            13,
                            y,
                            57,
                            UiTheme.INK);
                    hoverText.add(
                            new HoverText(
                                    Component.translatable("research.earths_core." + nodes[i]),
                                    13,
                                    y,
                                    57,
                                    10));
                    y += 10;
                }
        } else if (menu.kind() != MachineKind.COMPLETION_MANIFOLD
                && menu.kind() != MachineKind.WELLHEAD
                && menu.kind() != MachineKind.DEEP_CARGO_PORT) {
            hint(
                    g,
                    research,
                    13,
                    192,
                    57,
                    menu.kind().wellhead() ? 16 : menu.kind() == MachineKind.ROVER_DOCK ? 34 : 52,
                    UiTheme.INK);
        }
    }

    private void port(GuiGraphics g, String key, int index, int y) {
        net.minecraft.core.Direction relative =
                switch (menu.kind()) {
                    case HEAT_EXCHANGER ->
                            new net.minecraft.core.Direction[] {
                                        net.minecraft.core.Direction.WEST,
                                        net.minecraft.core.Direction.UP,
                                        net.minecraft.core.Direction.EAST,
                                        net.minecraft.core.Direction.NORTH
                                    }
                                    [index];
                    case GAS_SEPARATOR ->
                            new net.minecraft.core.Direction[] {
                                        net.minecraft.core.Direction.WEST,
                                        net.minecraft.core.Direction.EAST,
                                        net.minecraft.core.Direction.NORTH,
                                        net.minecraft.core.Direction.SOUTH
                                    }
                                    [index];
                    default ->
                            index == 0
                                    ? net.minecraft.core.Direction.WEST
                                    : net.minecraft.core.Direction.EAST;
                };
        if (relative.getAxis().isHorizontal()) {
            int turns =
                    switch (menu.machine
                            .getBlockState()
                            .getValue(com.liulichaoxi.earthscore.machine.MachineBlock.FACING)) {
                        case EAST -> 1;
                        case SOUTH -> 2;
                        case WEST -> 3;
                        default -> 0;
                    };
            for (int i = 0; i < turns; i++) relative = relative.getClockWise();
        }
        Component label =
                Component.translatable("gui.earths_core.port_" + key)
                        .copy()
                        .append(" / ")
                        .append(
                                Component.translatable(
                                        "direction.earths_core." + relative.getName()));
        text(g, label, 15, y, 174, UiTheme.DATA);
        int amount = index == 0 ? menu.value(1) : menu.value(89 + index * 2),
                fluid = index == 0 ? menu.value(2) : menu.value(90 + index * 2);
        int color =
                fluid == FluidKind.STEAM.ordinal() + 1
                                || fluid == FluidKind.NATURAL_GAS.ordinal() + 1
                        ? UiTheme.AMBER
                        : UiTheme.TEAL;
        text(g, Component.literal(amount + " mB"), 192, y, 64, UiTheme.DATA);
        g.fill(259, y + 2, 305, y + 7, 0xff233848);
        g.fill(259, y + 2, 259 + 46 * amount / 16000, y + 7, color);
        if (amount > 0)
            hoverText.add(
                    new HoverText(
                            fluid > 0
                                    ? Component.translatable(
                                            FluidKind.values()[fluid - 1].translationKey())
                                    : Component.translatable("block.minecraft.water"),
                            259,
                            y,
                            46,
                            9));
    }

    public EngineeringArchivePanel archive() {
        return archive;
    }

    public KnownSectionPanel knownSection() {
        return knownSection;
    }

    public ThermalFieldPanel thermal() {
        return thermal;
    }

    private boolean thermalOpen() {
        return thermal != null && thermal.open();
    }

    public void openThermal() {
        if (thermal == null) return;
        if (ports != null) ports.show(false);
        archive.show(false);
        knownSection.show(false);
        thermal.show(true);
        normalWidgets.forEach(w -> w.visible = false);
    }

    private boolean portsOpen() {
        return ports != null && ports.open();
    }

    public void openPorts() {
        if (ports == null) return;
        archive.show(false);
        knownSection.show(false);
        if (thermal != null) thermal.show(false);
        ports.show(true);
        normalWidgets.forEach(w -> w.visible = false);
    }

    public float interfaceScale() {
        return viewport.scale();
    }

    public void openArchive() {
        if (ports != null) ports.show(false);
        if (thermal != null) thermal.show(false);
        archive.show(true);
        normalWidgets.forEach(w -> w.visible = false);
    }

    @Override
    protected void containerTick() {
        archive.tick();
        knownSection.tick();
        if (ports != null) ports.tick();
        normalWidgets.forEach(
                w ->
                        w.visible =
                                !archive.open()
                                        && !knownSection.open()
                                        && !thermalOpen()
                                        && !portsOpen());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        if (batchButton != null) {
            int limit = menu.value(ProductionBatch.LIMIT);
            batchButton.setMessage(
                    Component.translatable(
                            limit == 0
                                    ? "gui.earths_core.batch_continuous"
                                    : "gui.earths_core.batch_target",
                            limit));
            productionSwitch.setMessage(
                    Component.translatable(
                            menu.value(24) == 1
                                    ? "gui.earths_core.batch_pause"
                                    : "gui.earths_core.batch_start"));
        }
        if (residencyButton != null)
            residencyButton.setMessage(
                    Component.translatable(
                            menu.value(153) > 0
                                    ? "gui.earths_core.residency_remaining"
                                    : "gui.earths_core.residency",
                            menu.value(153)));
        mx = viewport.x(mx);
        my = viewport.x(my);
        g.pose().pushPose();
        g.pose().scale(viewport.scale(), viewport.scale(), 1);
        try {
            if (portsOpen()) {
                renderBackground(g, mx, my, partial);
                ports.render(g);
                for (var widget : renderables) widget.render(g, mx, my, partial);
                return;
            }
            if (thermalOpen()) {
                renderBackground(g, mx, my, partial);
                thermal.render(g);
                for (var widget : renderables) widget.render(g, mx, my, partial);
                thermal.renderTooltip(g, mx, my);
                return;
            }
            if (knownSection.open()) {
                renderBackground(g, mx, my, partial);
                knownSection.render(g, mx, my);
                for (var widget : renderables) widget.render(g, mx, my, partial);
                knownSection.renderTooltip(g, mx, my);
                return;
            }
            if (archive.open()) {
                renderBackground(g, mx, my, partial);
                archive.render(g, mx, my);
                for (var widget : renderables) widget.render(g, mx, my, partial);
                archive.renderTooltip(g, mx, my);
                return;
            }
            super.render(g, mx, my, partial);
            renderTooltip(g, mx, my);
            for (var hover : hoverText)
                if (mx >= leftPos + hover.x
                        && mx < leftPos + hover.x + hover.width
                        && my >= topPos + hover.y
                        && my < topPos + hover.y + hover.height)
                    g.renderTooltip(font, UiText.lines(font, hover.text.getString(), 240), mx, my);
        } finally {
            g.pose().popPose();
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        mx = viewport.x(mx);
        my = viewport.x(my);
        if (!archive.open() && !knownSection.open() && !thermalOpen() && !portsOpen())
            return super.mouseClicked(mx, my, button);
        for (var child : children())
            if (child instanceof AbstractWidget w && w.visible && w.mouseClicked(mx, my, button)) {
                setFocused(w);
                setDragging(true);
                return true;
            }
        setFocused(null);
        return portsOpen()
                || thermalOpen()
                || knownSection.open()
                || archive.click(mx, my, button)
                || archive.open();
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        mx = viewport.x(mx);
        my = viewport.x(my);
        if (!archive.open() && !knownSection.open() && !thermalOpen() && !portsOpen())
            return super.mouseReleased(mx, my, button);
        setDragging(false);
        for (var child : children())
            if (child instanceof AbstractWidget w && w.visible) w.mouseReleased(mx, my, button);
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (archive.open() || knownSection.open() || thermalOpen() || portsOpen())
            return getFocused() != null
                    && getFocused()
                            .mouseDragged(
                                    viewport.x(mx),
                                    viewport.x(my),
                                    button,
                                    viewport.x(dx),
                                    viewport.x(dy));
        return super.mouseDragged(
                viewport.x(mx), viewport.x(my), button, viewport.x(dx), viewport.x(dy));
    }

    @Override
    public void mouseMoved(double mx, double my) {
        super.mouseMoved(viewport.x(mx), viewport.x(my));
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (thermalOpen() || portsOpen()) return true;
        if (knownSection.open()) return knownSection.scroll(sy);
        if (archive.open()) return archive.scroll(viewport.x(mx), viewport.x(my), sy);
        return super.mouseScrolled(viewport.x(mx), viewport.x(my), sx, sy);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (portsOpen()) {
            if (key == 256) {
                ports.show(false);
                normalWidgets.forEach(w -> w.visible = true);
                setFocused(null);
            }
            return true;
        }
        if (thermalOpen()) {
            if (key == 256) {
                thermal.show(false);
                normalWidgets.forEach(w -> w.visible = true);
                setFocused(null);
                return true;
            }
            return false;
        }
        if (knownSection.open()) {
            if (key == 256) {
                knownSection.show(false);
                normalWidgets.forEach(w -> w.visible = true);
                setFocused(null);
                return true;
            }
            return getFocused() != null && getFocused().keyPressed(key, scan, mods);
        }
        if (!archive.open()) return super.keyPressed(key, scan, mods);
        if (key == 256) {
            archive.show(false);
            normalWidgets.forEach(w -> w.visible = true);
            setFocused(null);
            return true;
        }
        return getFocused() != null && getFocused().keyPressed(key, scan, mods);
    }
}
