package com.liulichaoxi.earthscore.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Pixel steel, brass and field-paper surfaces shared by the mod's instruments. */
public final class UiTheme {
    public static final int TITLE = 0xfff1f6f5,
            DATA = 0xffd7e7ed,
            SECONDARY = 0xffaec6cf,
            INK = 0xff203440,
            AMBER = 0xffffbc60,
            TEAL = 0xff71ded0,
            PAPER = 0xffece2c4;

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(
                "earths_core", "textures/gui/" + name + ".png");
    }

    public static void panel(GuiGraphics g, String name, int x, int y, int w, int h) {
        g.blit(texture(name), x, y, 0, 0, w, h, w, h);
    }

    public static Button button(Component text, int x, int y, int w, int h, Button.OnPress press) {
        var b = new MetalButton(x, y, w, h, text, press);
        b.setTooltip(Tooltip.create(text));
        return b;
    }

    private static final class MetalButton extends Button {
        private MetalButton(int x, int y, int w, int h, Component text, OnPress press) {
            super(x, y, w, h, text, press, DEFAULT_NARRATION);
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float partial) {
            int row = !active ? 36 : isHoveredOrFocused() ? 18 : 0;
            int cap = Math.min(4, getWidth() / 2);
            var strip = texture("widgets");
            g.blit(strip, getX(), getY(), cap, getHeight(), 0, row, cap, 18, 120, 54);
            g.blit(
                    strip,
                    getX() + cap,
                    getY(),
                    getWidth() - cap * 2,
                    getHeight(),
                    cap,
                    row,
                    120 - cap * 2,
                    18,
                    120,
                    54);
            g.blit(
                    strip,
                    getRight() - cap,
                    getY(),
                    cap,
                    getHeight(),
                    120 - cap,
                    row,
                    cap,
                    18,
                    120,
                    54);
            var font = Minecraft.getInstance().font;
            String label = UiText.ellipsize(font, getMessage().getString(), getWidth() - 8);
            g.drawString(
                    font,
                    label,
                    getX() + (getWidth() - font.width(label)) / 2,
                    getY() + (getHeight() - font.lineHeight) / 2,
                    !active ? 0xff8da3b2 : TITLE,
                    false);
        }
    }

    private UiTheme() {}
}
