package com.liulichaoxi.earthscore.client;

import com.liulichaoxi.earthscore.menu.EngineeringMenu;
import com.liulichaoxi.earthscore.mining.CoreMinerRuntime.Field;
import com.liulichaoxi.earthscore.mining.CoreMinerRuntime.Profile;
import com.liulichaoxi.earthscore.mining.CoreMinerRuntime.Status;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;

import java.util.Locale;

final class CoreMinerPanel {
    private CoreMinerPanel() {}

    static void draw(GuiGraphics graphics, EngineeringMenu menu, ProductionPanel.Text text) {
        Status[] states = Status.values();
        Status status = states[Math.clamp(menu.value(Field.STATUS.index()), 0, states.length - 1)];
        Profile profile = Profile.fromId(menu.value(Field.PROFILE.index()));
        Profile next = Profile.fromId(menu.value(Field.NEXT_PROFILE.index()));
        int progress = menu.value(Field.PROGRESS.index());
        int product = menu.value(Field.PRODUCT.index()) & 65535;
        int color = status == Status.MINING ? UiTheme.TEAL : UiTheme.AMBER;
        text.draw(
                graphics,
                label("miner_" + status.name().toLowerCase(Locale.ROOT)),
                15,
                29,
                285,
                color);
        if (product > 0) {
            text.draw(
                    graphics,
                    label("miner_product", BuiltInRegistries.ITEM.byId(product).getDescription()),
                    15,
                    43,
                    145,
                    UiTheme.DATA);
            text.draw(
                    graphics,
                    label(
                            "miner_remaining",
                            menu.value(Field.REMAINING.index())
                                    + " / "
                                    + menu.value(Field.CAPACITY.index())),
                    165,
                    43,
                    140,
                    UiTheme.DATA);
        }
        Component profileLabel =
                label(profile == Profile.STANDARD ? "miner_standard" : "miner_economy");
        if (next != profile)
            profileLabel =
                    label(
                            "miner_queued",
                            profileLabel,
                            label(next == Profile.STANDARD ? "miner_standard" : "miner_economy"));
        text.draw(graphics, profileLabel, 15, 57, 146, UiTheme.SECONDARY);
        text.draw(
                graphics,
                label("miner_progress", progress + " / " + profile.seconds + " s"),
                165,
                57,
                140,
                UiTheme.DATA);
        graphics.fill(15, 69, 304, 72, UiTheme.INK);
        graphics.fill(15, 69, 15 + 289 * progress / profile.seconds, 72, UiTheme.TEAL);
        text.draw(
                graphics,
                label("miner_rates", menu.value(Field.STEP_FE.index()) & 65535, profile.water),
                15,
                77,
                285,
                UiTheme.DATA);
    }

    private static Component label(String key, Object... args) {
        return Component.translatable("gui.earths_core." + key, args);
    }
}
