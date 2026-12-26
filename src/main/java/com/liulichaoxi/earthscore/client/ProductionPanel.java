package com.liulichaoxi.earthscore.client;

import com.liulichaoxi.earthscore.machine.MachineKind;
import com.liulichaoxi.earthscore.machine.ProductionBatch;
import com.liulichaoxi.earthscore.menu.EngineeringMenu;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;

final class ProductionPanel {
    private ProductionPanel() {}

    interface Text {
        void draw(GuiGraphics graphics, Component message, int x, int y, int width, int color);
    }

    private static final String[] STATES = {
        "process_idle",
        "process_power",
        "process_output",
        "process_running",
        "process_conditions",
        "process_analysis"
    };

    static void draw(GuiGraphics g, EngineeringMenu menu, Text text) {
        int elapsed = menu.value(40), total = menu.value(41);
        int state = Math.clamp(menu.value(42), 0, STATES.length - 1);
        int result = menu.value(ProductionBatch.RESULT) & 65535;
        var status = menu.value(24) == 0 ? label("disabled") : label(STATES[state]);
        text.draw(
                g,
                label("processing", status),
                15,
                29,
                285,
                state == 3 ? UiTheme.TEAL : UiTheme.DATA);
        if (result != 0) {
            text.draw(
                    g,
                    label(
                            "production_result",
                            BuiltInRegistries.ITEM.byId(result).getDescription()),
                    15,
                    43,
                    180,
                    UiTheme.DATA);
            text.draw(
                    g,
                    label("production_power", menu.value(ProductionBatch.STEP_POWER) & 65535),
                    204,
                    43,
                    100,
                    UiTheme.SECONDARY);
        } else {
            text.draw(
                    g,
                    label(
                            menu.kind() == MachineKind.CORE_ANALYZER
                                    ? "analyzer_hint"
                                    : "recipe_help_short"),
                    15,
                    43,
                    286,
                    UiTheme.SECONDARY);
        }
        if (menu.kind() == MachineKind.HPHT_PRESS) {
            var pressure = EngineeringMenu.joinWords(menu.value(44), menu.value(45));
            text.draw(
                    g,
                    label(
                            "experiment",
                            menu.value(43)
                                    + " °C / "
                                    + String.format(
                                            java.util.Locale.ROOT, "%.1f GPa", pressure / 1000.0)),
                    15,
                    57,
                    285,
                    UiTheme.AMBER);
        }
        text.draw(g, label("progress", elapsed + " / " + total + " s"), 15, 74, 180, UiTheme.DATA);
        if (total > 0) {
            g.fill(15, 87, 304, 90, UiTheme.INK);
            g.fill(15, 87, 15 + 289 * Math.clamp(elapsed, 0, total) / total, 90, UiTheme.TEAL);
        }
        drawBatch(g, menu, text);
    }

    static void drawBatch(GuiGraphics g, EngineeringMenu menu, Text text) {
        int limit = menu.value(ProductionBatch.LIMIT);
        if (limit == 0) return;
        int completed = menu.value(ProductionBatch.COMPLETED);
        boolean done = completed >= limit;
        boolean press = menu.kind() == MachineKind.HPHT_PRESS;
        text.draw(
                g,
                label(done ? "batch_complete" : "batch_count", completed, limit),
                press ? 180 : 15,
                press ? 74 : 105,
                press ? 123 : 183,
                done ? UiTheme.AMBER : UiTheme.TEAL);
    }

    private static Component label(String key, Object... args) {
        return Component.translatable("gui.earths_core." + key, args);
    }
}
