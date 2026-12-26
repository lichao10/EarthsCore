package com.liulichaoxi.earthscore.client;

import com.liulichaoxi.earthscore.materials.ManufacturingCatalogue;
import com.liulichaoxi.earthscore.materials.ManufacturingCatalogue.Entry;
import com.liulichaoxi.earthscore.materials.ManufacturingCatalogue.Kind;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Synchronized recipes, acquisition notes and ingredient navigation for the current world. */
public final class ProcessingRecipeScreen extends FieldGuidePanel {
    private static final int ROWS = 6;
    private static final int DETAIL_X = 209;
    private static final String[] FILTERS = {
        "ledger_all", "ledger_crafting", "ledger_cooking", "ledger_processing"
    };

    private record State(
            String query,
            int filter,
            ResourceLocation selected,
            int page,
            Item target,
            boolean uses,
            int noteOffset) {}

    private record Hit(ItemStack stack, int x, int y) {}

    private final Screen parent;
    private final Deque<State> history = new ArrayDeque<>();
    private final List<Hit> hits = new ArrayList<>();
    private final Map<ResourceLocation, String> searchIndex = new HashMap<>();
    private List<Entry> all = List.of(), visible = List.of();
    private List<FormattedCharSequence> notes = List.of();
    private int page, filter, noteOffset;
    private String query = "";
    private Item target;
    private boolean uses;
    private Entry selected;
    private Button previous, next, makeButton, useButton, clear;

    public ProcessingRecipeScreen(Screen parent) {
        super(Component.translatable("gui.earths_core.manufacturing"), "manufacturing_ledger", 266);
        this.parent = parent;
    }

    public ProcessingRecipeScreen(Screen parent, Item item) {
        this(parent, item, false);
    }

    ProcessingRecipeScreen(Screen parent, Item item, boolean uses) {
        this(parent);
        target = item;
        this.uses = uses;
    }

    @Override
    protected void initPanel() {
        all = minecraft.level == null ? List.of() : ManufacturingCatalogue.entries(minecraft.level);
        searchIndex.clear();
        searchBox("gui.earths_core.ledger_search", query, UiTheme.DATA)
                .setResponder(this::searchFor);
        clear = button(Component.literal("×"), 366, 31, 20, this::clearSearch);
        clear.setTooltip(Tooltip.create(Component.translatable("guide.earths_core.clear")));
        for (int i = 0; i < FILTERS.length; i++) {
            int category = i;
            button(label(FILTERS[i]), 13 + i * 95, 56, 91, () -> filterBy(category));
        }
        previous = button(Component.literal("<"), 13, 240, 28, () -> turn(-1));
        next = button(Component.literal(">"), 45, 240, 28, () -> turn(1));
        button(Component.translatable("gui.back"), 205, 240, 40, this::goBack);
        makeButton = button(label("ledger_make"), 249, 240, 40, () -> inspectSelected(false));
        useButton = button(label("ledger_uses"), 293, 240, 40, () -> inspectSelected(true));
        button(Component.translatable("gui.done"), 338, 240, 50, this::onClose);
        refresh(selectedRecipe(), noteOffset);
    }

    private static Component label(String key, Object... args) {
        return Component.translatable("gui.earths_core." + key, args);
    }

    private void remember() {
        if (history.size() == 32) history.removeFirst();
        history.addLast(new State(query, filter, selectedRecipe(), page, target, uses, noteOffset));
    }

    private void goBack() {
        if (history.isEmpty()) {
            onClose();
            return;
        }
        var state = history.removeLast();
        query = state.query;
        filter = state.filter;
        target = state.target;
        uses = state.uses;
        page = state.page;
        search.setValue(query);
        refresh(state.selected, state.noteOffset);
    }

    private void searchFor(String value) {
        // EditBox also fires the responder on a programmatic history restore.
        if (query.equals(value)) return;
        if (target != null) remember();
        query = value;
        target = null;
        uses = false;
        page = 0;
        refresh(null, 0);
    }

    private void filterBy(int category) {
        if (category == filter) return;
        remember();
        filter = category;
        page = 0;
        refresh(null, 0);
    }

    private void clearSearch() {
        follow(null, false);
    }

    private void inspectSelected(boolean reverse) {
        follow(selected == null ? target : selected.result().getItem(), reverse);
    }

    private void follow(Item item, boolean reverse) {
        if (query.isEmpty() && filter == 0 && target == item && uses == reverse) return;
        remember();
        target = item;
        uses = reverse;
        query = "";
        search.setValue(query);
        filter = 0;
        page = 0;
        refresh(null, 0);
    }

    private void refresh(ResourceLocation restoreId, int offset) {
        String[] words = query.strip().toLowerCase(Locale.ROOT).split("\\s+");
        visible =
                all.stream()
                        .filter(e -> target != null || !query.isBlank() || e.modRecipe())
                        .filter(e -> filter == 0 || e.kind().ordinal() == filter - 1)
                        .filter(e -> target == null || (uses ? e.uses(target) : e.makes(target)))
                        .filter(
                                e -> {
                                    if (query.isBlank()) return true;
                                    String text =
                                            searchIndex.computeIfAbsent(
                                                    e.id(), id -> e.searchText());
                                    return Arrays.stream(words).allMatch(text::contains);
                                })
                        .toList();
        page = Math.clamp(page, 0, lastPage());
        if (restoreId != null) {
            for (int i = 0; i < visible.size(); i++) {
                if (restoreId.equals(visible.get(i).id())) {
                    page = i / ROWS;
                    select(visible.get(i));
                    noteOffset = Math.clamp(offset, 0, noteLimit());
                    return;
                }
            }
        }
        select(visible.isEmpty() ? null : visible.get(page * ROWS));
    }

    private int lastPage() {
        return Math.max(0, (visible.size() - 1) / ROWS);
    }

    private void turn(int delta) {
        int destination = Math.clamp(page + delta, 0, lastPage());
        if (page == destination) return;
        page = destination;
        select(visible.get(page * ROWS));
    }

    private void select(Entry entry) {
        selected = entry;
        noteOffset = 0;
        hits.clear();
        notes = UiText.lines(font, details(entry), 169);
        previous.active = page > 0;
        next.active = page < lastPage();
        makeButton.active = useButton.active = entry != null || target != null;
        clear.visible = target != null || !query.isEmpty() || filter != 0;
    }

    private String details(Entry entry) {
        if (entry == null) {
            if (target == null || filter != 0) return "";
            return uses
                    ? label("ledger_no_uses").getString()
                    : ManufacturingCatalogue.acquisition(target).getString();
        }
        var lines = new ArrayList<String>();
        switch (entry.kind()) {
            case PROCESSING -> {
                lines.add(
                        label(
                                        "ledger_batch_cost",
                                        (long) entry.energy() * entry.time(),
                                        entry.time())
                                .getString());
                lines.add(label("ledger_fe_multiplier").getString());
            }
            case COOKING ->
                    lines.add(
                            label(
                                            "ledger_cook_time",
                                            String.format(Locale.ROOT, "%.1f", entry.time() / 20.0))
                                    .getString());
            case CRAFTING ->
                    lines.add(
                            label(entry.shapeless() ? "ledger_shapeless" : "ledger_shaped")
                                    .getString());
        }
        if (entry.temperature() > 0) {
            lines.add(
                    entry.temperature()
                            + " °C / "
                            + String.format(Locale.ROOT, "%.1f GPa", entry.pressure() / 1000.0));
        }
        if (entry.fieldAnalysis()) lines.add(label("recipe_field_analysis").getString());
        return String.join("\n", lines);
    }

    private int noteLimit() {
        int height = selected == null ? 80 : 50;
        return Math.max(0, notes.size() - height / (font.lineHeight + 1));
    }

    public int recipeCount() {
        return (int) all.stream().filter(e -> e.kind() == Kind.PROCESSING).count();
    }

    public int totalRecipeCount() {
        return all.size();
    }

    public int modRecipeCount() {
        return (int) all.stream().filter(Entry::modRecipe).count();
    }

    public int matchingRecipeCount() {
        return visible.size();
    }

    public float interfaceScale() {
        return scale;
    }

    public int getGuiLeft() {
        return left;
    }

    public int getGuiTop() {
        return top;
    }

    public ResourceLocation selectedRecipe() {
        return selected == null ? null : selected.id();
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    private void text(GuiGraphics g, Component content, int x, int y, int width, int color) {
        g.drawString(
                font,
                UiText.ellipsize(font, content.getString(), width),
                left + x,
                top + y,
                color,
                false);
    }

    private void item(GuiGraphics g, ItemStack stack, int x, int y) {
        g.renderItem(stack, left + x, top + y);
        g.renderItemDecorations(font, stack, left + x, top + y);
        hits.add(new Hit(stack, left + x, top + y));
    }

    @Override
    protected void drawPanel(GuiGraphics g, int mx, int my) {
        hits.clear();
        var heading =
                target == null
                        ? title
                        : label(
                                uses ? "ledger_target_uses" : "ledger_target_make",
                                target.getDescription());
        text(g, heading, 18, 9, 360, UiTheme.TITLE);
        g.fill(
                left + 13 + filter * 95,
                top + 74,
                left + 104 + filter * 95,
                top + 76,
                UiTheme.AMBER);
        for (int i = 0; i < ROWS && page * ROWS + i < visible.size(); i++) {
            var entry = visible.get(page * ROWS + i);
            int y = 83 + i * 24;
            if (entry == selected) {
                g.fill(left + 13, top + y - 1, left + 192, top + y + 21, 0xffd0c399);
                g.fill(left + 13, top + y - 1, left + 15, top + y + 21, 0xff94662f);
            } else if (mx >= left + 13
                    && mx < left + 193
                    && my >= top + y - 1
                    && my < top + y + 21) {
                g.fill(left + 13, top + y - 1, left + 192, top + y + 21, 0xffd8ccaa);
            }
            item(g, entry.result(), 18, y + 2);
            text(g, entry.result().getHoverName(), 39, y + 1, 148, UiTheme.INK);
            text(g, entry.stationName(), 39, y + 12, 148, 0xff565a46);
        }
        if (selected == null) drawAcquisition(g);
        else drawRecipe(g, selected);
        drawNotes(g);
        text(
                g,
                label("ledger_count", visible.size(), page + 1, lastPage() + 1),
                80,
                245,
                118,
                UiTheme.TITLE);
    }

    private void drawAcquisition(GuiGraphics g) {
        UiText.bounded(
                g, font, label("ledger_empty"), left + DETAIL_X, top + 88, 173, 25, UiTheme.INK);
        if (target != null) {
            item(g, new ItemStack(target), 214, 117);
            text(g, target.getDescription(), 239, 120, 142, UiTheme.INK);
        }
    }

    private void drawRecipe(GuiGraphics g, Entry entry) {
        text(g, entry.result().getHoverName(), DETAIL_X, 85, 173, UiTheme.INK);
        text(g, entry.stationName(), DETAIL_X, 99, 173, 0xff565a46);
        for (int i = 0; i < entry.inputs().size(); i++) {
            var choices = entry.inputs().get(i).getItems();
            int x = 214 + i % entry.width() * 19;
            int y = 120 + i / entry.width() * 19;
            g.fill(left + x - 1, top + y - 1, left + x + 17, top + y + 17, 0xffb4b292);
            if (choices.length > 0) {
                int alternative = (int) (System.currentTimeMillis() / 1500 % choices.length);
                item(g, choices[alternative], x, y);
            }
        }
        text(g, Component.literal("→"), 303, 139, 24, 0xff7b6741);
        item(g, entry.result(), 343, 136);
    }

    private void drawNotes(GuiGraphics g) {
        int y = selected == null ? 143 : 182;
        int height = selected == null ? 80 : 50;
        UiText.draw(g, font, notes, noteOffset, left + DETAIL_X, top + y, height, UiTheme.INK);
        int limit = noteLimit();
        if (limit > 0) {
            g.fill(left + 383, top + y, left + 385, top + y + height, 0xffb4aa87);
            int thumb = top + y + (height - 12) * noteOffset / limit;
            g.fill(left + 383, thumb, left + 385, thumb + 12, 0xff94662f);
        }
    }

    @Override
    protected ItemStack itemAt(double x, double y) {
        for (var hit : hits) {
            if (x >= hit.x && x < hit.x + 16 && y >= hit.y && y < hit.y + 16) return hit.stack;
        }
        return ItemStack.EMPTY;
    }

    @Override
    protected boolean clickPanel(double x, double y, int button) {
        if (button != 0 && button != 1) return false;
        if (x >= left + 13 && x < left + 193 && y >= top + 82 && y < top + 82 + ROWS * 24) {
            int index = page * ROWS + (int) (y - top - 82) / 24;
            if (index >= visible.size()) return false;
            var entry = visible.get(index);
            if (button == 1) follow(entry.result().getItem(), true);
            else select(entry);
            return true;
        }
        var stack = itemAt(x, y);
        if (stack.isEmpty()) return false;
        follow(stack.getItem(), button == 1);
        return true;
    }

    @Override
    protected boolean scrollPanel(double x, double y, int direction) {
        if (x >= left + DETAIL_X && y >= top + 80 && y < top + 232 && noteLimit() > 0) {
            noteOffset = Math.clamp(noteOffset + direction, 0, noteLimit());
        } else {
            turn(direction);
        }
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key == GLFW.GLFW_KEY_PAGE_UP || key == GLFW.GLFW_KEY_PAGE_DOWN) {
            turn(key == GLFW.GLFW_KEY_PAGE_DOWN ? 1 : -1);
            return true;
        }
        if (key == GLFW.GLFW_KEY_BACKSPACE && !search.isFocused()) {
            goBack();
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }
}
