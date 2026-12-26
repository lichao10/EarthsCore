package com.liulichaoxi.earthscore.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/** Illustrated engineering manual. The bookmark belongs to this client session. */
public final class FieldGuideScreen extends FieldGuidePanel {
    public static final int PAGE_COUNT = 78;
    private static final int TEXT_HEIGHT = 160;

    private record Position(int page, int scroll) {}

    private static Position bookmark;
    private final Deque<Position> trail = new ArrayDeque<>();
    private final FieldGuideDiagrams diagrams = new FieldGuideDiagrams();
    private final FieldGuideContentsScreen contents = new FieldGuideContentsScreen(this);
    private List<FormattedCharSequence> lines = List.of();
    private int page, scroll;
    private Button previous, next, scrollUp, scrollDown, pin, back;

    public FieldGuideScreen() {
        super(Component.translatable("item.earths_core.field_guide"), "field_guide", 232);
    }

    public void setPage(int index) {
        page = Math.clamp(index, 0, PAGE_COUNT - 1);
        scroll = 0;
        if (font != null) layoutChapter();
    }

    int chapter() {
        return page + 1;
    }

    int pinnedChapter() {
        return bookmark == null ? 0 : bookmark.page() + 1;
    }

    void openBookmark() {
        if (bookmark != null) jump(bookmark);
    }

    void openChapter(int number) {
        jump(new Position(number - 1, 0));
    }

    private void jump(Position destination) {
        var current = new Position(page, scroll);
        if (destination.equals(current)) return;
        if (trail.size() == 32) trail.removeFirst();
        trail.addLast(current);
        restore(destination);
    }

    private void restore(Position position) {
        setPage(position.page());
        scroll = Math.min(position.scroll(), maxScroll());
    }

    private void togglePin() {
        bookmark = pinnedChapter() == chapter() ? null : new Position(page, scroll);
        updatePinLabel();
    }

    private void updatePinLabel() {
        boolean pinned = pinnedChapter() == chapter();
        pin.setMessage(
                Component.translatable(
                        pinned ? "guide.earths_core.unpin" : "guide.earths_core.pin"));
        pin.setTooltip(
                Tooltip.create(
                        Component.translatable(
                                pinned
                                        ? "guide.earths_core.unpin_hint"
                                        : "guide.earths_core.pin_hint")));
    }

    @Override
    protected void initPanel() {
        pin = button(Component.empty(), 205, 5, 44, this::togglePin);
        button(
                Component.translatable("guide.earths_core.contents"),
                252,
                5,
                59,
                () -> minecraft.setScreen(contents));
        button(
                Component.translatable("gui.earths_core.expedition_route"),
                314,
                5,
                74,
                () -> openChapter(56));
        previous = button(Component.literal("<"), 12, 208, 28, () -> setPage(page - 1));
        next = button(Component.literal(">"), 45, 208, 28, () -> setPage(page + 1));
        scrollUp = button(Component.literal("^"), 153, 208, 20, () -> scrollBy(-5));
        scrollDown = button(Component.literal("v"), 176, 208, 20, () -> scrollBy(5));
        back = button(Component.translatable("gui.back"), 204, 208, 44, this::returnToChapter);
        button(
                Component.translatable("gui.earths_core.recipes"),
                251,
                208,
                89,
                () -> minecraft.setScreen(new ProcessingRecipeScreen(this)));
        button(Component.translatable("gui.done"), 343, 208, 45, this::onClose);
        layoutChapter();
    }

    private void returnToChapter() {
        if (!trail.isEmpty()) restore(trail.removeLast());
    }

    private void layoutChapter() {
        String body = Component.translatable("guide.earths_core.page." + chapter()).getString();
        lines = UiText.lines(font, body, 172);
        scroll = Math.clamp(scroll, 0, maxScroll());
        previous.active = page > 0;
        next.active = page + 1 < PAGE_COUNT;
        updatePinLabel();
    }

    @Override
    protected void drawPanel(GuiGraphics g, int mx, int my) {
        var heading = Component.translatable("guide.earths_core.title." + chapter());
        g.drawString(
                font,
                UiText.ellipsize(font, heading.getString(), 183),
                left + 17,
                top + 9,
                UiTheme.TITLE,
                false);
        if (font.width(heading) > 183
                && mx >= left + 17
                && mx < left + 200
                && my >= top + 5
                && my < top + 22) {
            setTooltipForNextRenderPass(heading);
        }
        back.active = !trail.isEmpty();
        int limit = maxScroll();
        scrollUp.active = scroll > 0;
        scrollDown.active = scroll < limit;
        UiText.draw(g, font, lines, scroll, left + 14, top + 31, TEXT_HEIGHT, UiTheme.INK);
        if (limit > 0) {
            int thumb = Math.max(14, TEXT_HEIGHT * (lines.size() - limit) / lines.size());
            int y = top + 31 + scroll * (TEXT_HEIGHT - thumb) / limit;
            g.fill(left + 190, top + 31, left + 192, top + 191, 0xffb4aa87);
            g.fill(left + 190, y, left + 192, y + thumb, 0xffa8744c);
        }
        diagrams.draw(g, page, left, top, font);
        g.drawString(
                font, chapter() + " / " + PAGE_COUNT, left + 90, top + 212, UiTheme.TITLE, false);
    }

    public int maxScroll() {
        return Math.max(0, lines.size() - TEXT_HEIGHT / (font.lineHeight + 1));
    }

    public int scrollOffset() {
        return scroll;
    }

    private void scrollBy(int delta) {
        scroll = Math.clamp(scroll + delta, 0, maxScroll());
    }

    @Override
    protected boolean scrollPanel(double x, double y, int direction) {
        scrollBy(direction * 3);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        switch (key) {
            case GLFW.GLFW_KEY_PAGE_UP -> setPage(page - 1);
            case GLFW.GLFW_KEY_PAGE_DOWN -> setPage(page + 1);
            case GLFW.GLFW_KEY_HOME -> scroll = 0;
            case GLFW.GLFW_KEY_END -> scroll = maxScroll();
            case GLFW.GLFW_KEY_BACKSPACE -> returnToChapter();
            case GLFW.GLFW_KEY_F -> {
                if (!hasControlDown()) return super.keyPressed(key, scanCode, modifiers);
                minecraft.setScreen(contents);
            }
            default -> {
                return super.keyPressed(key, scanCode, modifiers);
            }
        }
        return true;
    }

    @Override
    protected ItemStack itemAt(double x, double y) {
        return diagrams.itemAt(x, y);
    }

    @Override
    protected boolean clickPanel(double x, double y, int button) {
        if (button != 0 && button != 1) return false;
        var item = itemAt(x, y);
        if (item.isEmpty()) return false;
        minecraft.setScreen(new ProcessingRecipeScreen(this, item.getItem(), button == 1));
        return true;
    }
}
