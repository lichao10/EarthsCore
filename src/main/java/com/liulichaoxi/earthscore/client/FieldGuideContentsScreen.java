package com.liulichaoxi.earthscore.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Search a localized chapter index, retaining the query when the reader returns. */
public final class FieldGuideContentsScreen extends FieldGuidePanel {
    private static final int ROWS = 8, PER_PAGE = ROWS * 2;

    private record Chapter(int number, String title, String body) {}

    private final FieldGuideScreen book;
    private final List<Chapter> chapters = new ArrayList<>();
    private final List<Chapter> matches = new ArrayList<>();
    private final List<Button> entries = new ArrayList<>();
    private String query = "";
    private int page;
    private Button previous, next, clear;

    public FieldGuideContentsScreen(FieldGuideScreen book) {
        super(Component.translatable("guide.earths_core.contents"), "field_guide", 232);
        this.book = book;
    }

    @Override
    protected void initPanel() {
        chapters.clear();
        entries.clear();
        for (int number = 1; number <= FieldGuideScreen.PAGE_COUNT; number++) {
            String title = Component.translatable("guide.earths_core.title." + number).getString();
            String body = Component.translatable("guide.earths_core.page." + number).getString();
            chapters.add(new Chapter(number, title, body.toLowerCase(Locale.ROOT)));
        }
        searchBox("guide.earths_core.find", query, UiTheme.INK)
                .setResponder(
                        value -> {
                            query = value;
                            page = 0;
                            filter();
                        });
        clear = button(Component.literal("×"), 366, 30, 20, () -> search.setValue(""));
        clear.setTooltip(Tooltip.create(Component.translatable("guide.earths_core.clear")));
        if (book.pinnedChapter() > 0) {
            var pinned = chapters.get(book.pinnedChapter() - 1);
            var jump =
                    button(
                            Component.translatable(
                                    "guide.earths_core.pinned", pinned.number, pinned.title),
                            162,
                            5,
                            224,
                            () -> {
                                book.openBookmark();
                                onClose();
                            });
            jump.setTooltip(Tooltip.create(jump.getMessage()));
        }
        for (int i = 0; i < PER_PAGE; i++) {
            final int slot = i;
            int x = left + 13 + (i / ROWS) * 192;
            int y = top + 54 + (i % ROWS) * 18;
            entries.add(
                    addRenderableWidget(
                            UiTheme.button(Component.empty(), x, y, 181, 17, b -> open(slot))));
        }
        previous = button(Component.literal("<"), 14, 208, 28, () -> turn(-1));
        next = button(Component.literal(">"), 46, 208, 28, () -> turn(1));
        button(Component.translatable("gui.back"), 310, 208, 76, this::onClose);
        if (query.isBlank()) page = (book.chapter() - 1) / PER_PAGE;
        filter();
    }

    private void open(int slot) {
        int index = page * PER_PAGE + slot;
        if (index >= matches.size()) return;
        book.openChapter(matches.get(index).number);
        onClose();
    }

    private void filter() {
        matches.clear();
        String term = query.strip().toLowerCase(Locale.ROOT);
        if (term.matches("#?[0-9]{1,3}")) {
            int number = Integer.parseInt(term.replace("#", ""));
            if (number > 0 && number <= chapters.size()) {
                matches.add(chapters.get(number - 1));
                refresh();
                return;
            }
        }
        String[] words = term.split("\\s+");
        List<Chapter> bodyMatches = new ArrayList<>();
        for (var chapter : chapters) {
            String title = chapter.title.toLowerCase(Locale.ROOT);
            if (Arrays.stream(words).allMatch(title::contains)) matches.add(chapter);
            else if (Arrays.stream(words)
                    .allMatch(word -> title.contains(word) || chapter.body.contains(word))) {
                bodyMatches.add(chapter);
            }
        }
        matches.addAll(bodyMatches);
        refresh();
    }

    private void turn(int delta) {
        page += delta;
        refresh();
    }

    private int lastPage() {
        return Math.max(0, (matches.size() - 1) / PER_PAGE);
    }

    private void refresh() {
        page = Math.clamp(page, 0, lastPage());
        for (int i = 0; i < PER_PAGE; i++) {
            var button = entries.get(i);
            int index = page * PER_PAGE + i;
            button.visible = index < matches.size();
            button.active = button.visible;
            if (button.visible) {
                var chapter = matches.get(index);
                button.setMessage(Component.literal(chapter.number + ". " + chapter.title));
                button.setTooltip(Tooltip.create(button.getMessage()));
            }
        }
        previous.active = page > 0;
        next.active = page < lastPage();
        clear.visible = !query.isEmpty();
    }

    @Override
    public void onClose() {
        minecraft.setScreen(book);
    }

    @Override
    protected void drawPanel(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, left + 18, top + 9, UiTheme.TITLE, false);
        g.fill(left + 13, top + 29, left + 387, top + 49, UiTheme.PAPER);
        g.fill(
                left + 13,
                top + 49,
                left + 387,
                top + 50,
                search.isFocused() ? UiTheme.AMBER : UiTheme.INK);
        if (matches.isEmpty()) {
            g.drawString(
                    font,
                    Component.translatable("guide.earths_core.no_results"),
                    left + 20,
                    top + 71,
                    UiTheme.INK,
                    false);
        }
        for (int i = 0; i < PER_PAGE && page * PER_PAGE + i < matches.size(); i++) {
            var button = entries.get(i);
            int chapter = matches.get(page * PER_PAGE + i).number;
            if (chapter == book.chapter() || chapter == book.pinnedChapter()) {
                g.fill(
                        button.getX() - 3,
                        button.getY(),
                        button.getX(),
                        button.getY() + 17,
                        chapter == book.chapter() ? UiTheme.AMBER : UiTheme.TEAL);
            }
        }
        var count =
                Component.translatable(
                        "guide.earths_core.chapter_count",
                        matches.size(),
                        page + 1,
                        lastPage() + 1);
        g.drawString(font, count, left + 86, top + 212, UiTheme.TITLE, false);
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (search.isFocused() && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER)) {
            open(0);
            return true;
        }
        if (key == GLFW.GLFW_KEY_PAGE_DOWN || key == GLFW.GLFW_KEY_PAGE_UP) {
            turn(key == GLFW.GLFW_KEY_PAGE_DOWN ? 1 : -1);
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    protected boolean scrollPanel(double x, double y, int direction) {
        turn(direction);
        return true;
    }
}
