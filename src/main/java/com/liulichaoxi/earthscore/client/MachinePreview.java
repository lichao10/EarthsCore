package com.liulichaoxi.earthscore.client;

import com.liulichaoxi.earthscore.machine.MachineKind;
import com.liulichaoxi.earthscore.machine.ProductionBatch;
import com.liulichaoxi.earthscore.menu.EngineeringMenu;
import com.liulichaoxi.earthscore.mining.CoreMinerRuntime.Field;
import com.liulichaoxi.earthscore.mining.CoreMinerRuntime.Profile;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Right-hand instrument. Only the current cycle is predictable when input recipes or speed can
 * change.
 */
final class MachinePreview {
    private MachinePreview() {}

    static int openSlots(EngineeringMenu menu) {
        int free = 0;
        for (int slot = 2; slot < 6; slot++) {
            if (!menu.getSlot(slot).hasItem()) free++;
        }
        return free;
    }

    static void draw(GuiGraphics g, EngineeringMenu menu, ProductionPanel.Text text) {
        boolean mining = menu.kind() == MachineKind.CORE_MINER;
        int item = menu.value(mining ? Field.PRODUCT.index() : ProductionBatch.RESULT) & 65535;
        int limit = menu.value(ProductionBatch.LIMIT);
        boolean done = limit > 0 && menu.value(ProductionBatch.COMPLETED) >= limit;
        boolean preview = item > 0 && menu.kind().batchMachine();
        String title = preview ? (done ? "quota_met" : "cycle_left") : "device_site";
        text.draw(
                g, Component.translatable("gui.earths_core." + title), 248, 161, 61, UiTheme.TITLE);

        ItemStack icon =
                preview
                        ? new ItemStack(BuiltInRegistries.ITEM.byId(item))
                        : new ItemStack(menu.machine.getBlockState().getBlock());
        g.pose().pushPose();
        g.pose().translate(257, 175, 0);
        g.pose().scale(2.5f, 2.5f, 1);
        g.renderItem(icon, 0, 0);
        g.pose().popPose();

        if (!preview) {
            var pos = menu.machine.getBlockPos();
            text.draw(g, Component.literal("X " + pos.getX()), 248, 222, 61, UiTheme.SECONDARY);
            text.draw(g, Component.literal("Z " + pos.getZ()), 248, 236, 61, UiTheme.SECONDARY);
            return;
        }
        var profile = Profile.fromId(menu.value(Field.PROFILE.index()));
        int time =
                mining
                        ? profile.seconds - menu.value(Field.PROGRESS.index())
                        : menu.value(41) - menu.value(40);
        int seconds = done ? 0 : Math.max(time, 0);
        int power = menu.value(mining ? Field.STEP_FE.index() : ProductionBatch.STEP_POWER) & 65535;
        long needed = (long) seconds * power;
        int color = needed > menu.value(0) * 10L ? UiTheme.AMBER : UiTheme.TEAL;
        text.draw(g, Component.literal(needed + " FE"), 248, 222, 61, color);
        if (mining) {
            int water = profile.water * seconds;
            text.draw(
                    g,
                    Component.literal(water + " mB"),
                    248,
                    236,
                    61,
                    water > menu.value(1) ? UiTheme.AMBER : UiTheme.TEAL);
        } else {
            text.draw(g, Component.literal(seconds + " s"), 248, 236, 61, UiTheme.DATA);
        }
    }
}
