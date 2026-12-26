package com.liulichaoxi.earthscore.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import org.lwjgl.glfw.GLFW;

/** Shared layout and input transform for the guide, contents and manufacturing ledger. */
abstract class FieldGuidePanel extends Screen {
    private static final int WIDTH = 400;
    private final int panelHeight;
    private final String texture;
    protected int left, top;
    protected float scale;
    protected EditBox search;

    FieldGuidePanel(Component title, String texture, int panelHeight) {
        super(title);
        this.texture = texture;
        this.panelHeight = panelHeight;
    }

    @Override
    protected final void init() {
        scale = Math.min(1f, Math.min(width / (float) WIDTH, height / (float) panelHeight));
        left = ((int) (width / scale) - WIDTH) / 2;
        top = ((int) (height / scale) - panelHeight) / 2;
        initPanel();
    }

    protected abstract void initPanel();

    protected abstract void drawPanel(GuiGraphics graphics, int mouseX, int mouseY);

    protected Button button(Component label, int x, int y, int width, Runnable action) {
        return addRenderableWidget(
                UiTheme.button(label, left + x, top + y, width, 18, b -> action.run()));
    }

    protected EditBox searchBox(String hint, String query, int color) {
        var label = Component.translatable(hint);
        search = new EditBox(font, left + 18, top + 33, 340, 16, label);
        search.setMaxLength(80);
        search.setBordered(false);
        search.setTextColor(color);
        search.setTextShadow(false);
        search.setHint(label);
        search.setValue(query);
        return addRenderableWidget(search);
    }

    @Override
    protected void setInitialFocus() {
        if (search != null) setInitialFocus(search);
        else super.setInitialFocus();
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (search != null && hasControlDown() && key == GLFW.GLFW_KEY_F) {
            setFocused(search);
            search.moveCursorToEnd(false);
            search.setHighlightPos(0);
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public final boolean isPauseScreen() {
        return false;
    }

    @Override
    public final void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g, mouseX, mouseY, partialTick);
        int x = (int) (mouseX / scale), y = (int) (mouseY / scale);
        g.pose().pushPose();
        g.pose().scale(scale, scale, 1);
        try {
            UiTheme.panel(g, texture, left, top, WIDTH, panelHeight);
            drawPanel(g, x, y);
            for (var widget : renderables) widget.render(g, x, y, partialTick);
        } finally {
            g.pose().popPose();
        }
        // Minecraft positions tooltips against the real GUI bounds.
        var stack = itemAt(x, y);
        if (!stack.isEmpty()) g.renderTooltip(font, stack, mouseX, mouseY);
    }

    protected ItemStack itemAt(double x, double y) {
        return ItemStack.EMPTY;
    }

    protected boolean clickPanel(double x, double y, int button) {
        return false;
    }

    protected abstract boolean scrollPanel(double x, double y, int direction);

    @Override
    public final boolean mouseClicked(double mx, double my, int button) {
        double x = mx / scale, y = my / scale;
        return super.mouseClicked(x, y, button) || clickPanel(x, y, button);
    }

    @Override
    public final boolean mouseScrolled(double mx, double my, double dx, double dy) {
        double x = mx / scale, y = my / scale;
        if (dy != 0 && x >= left && x < left + WIDTH && y >= top && y < top + panelHeight) {
            if (scrollPanel(x, y, -(int) Math.signum(dy))) return true;
        }
        return super.mouseScrolled(x, y, dx, dy);
    }

    @Override
    public final boolean mouseReleased(double mx, double my, int button) {
        return super.mouseReleased(mx / scale, my / scale, button);
    }

    @Override
    public final boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        return super.mouseDragged(x / scale, y / scale, button, dx / scale, dy / scale);
    }

    @Override
    public final void mouseMoved(double mx, double my) {
        super.mouseMoved(mx / scale, my / scale);
    }
}
