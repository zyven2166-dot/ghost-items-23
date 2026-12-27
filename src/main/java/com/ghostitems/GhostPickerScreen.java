package com.ghostitems;

import java.util.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;

public class GhostPickerScreen extends Screen {
    /** True only while the inventory screen is being swapped out for the picker. */
    public static boolean switching;

    private record Tab(Text name, ItemStack icon, List<ItemStack> items) {}

    private static final int CELL = 18, COLS = 12, PANEL = COLS * CELL + 24;

    private final Screen parent;
    private final List<String> targets = new ArrayList<>();
    private final List<Tab> tabs = new ArrayList<>();
    private List<ItemStack> shown = List.of();
    private int target, tab, scroll, rows, left, gridX, gridY, tabsPerRow;
    private boolean dragging;
    private TextFieldWidget search, nameField, enchantField;
    private String query = "", nameText = "", enchantText = "";

    private GhostPickerScreen(Screen parent, String initial) {
        super(Text.literal("GhostItems"));
        this.parent = parent;
        var player = MinecraftClient.getInstance().player;
        if (parent instanceof HandledScreen<?> hs) {
            var handler = hs.getScreenHandler();
            for (Slot slot : handler.slots) targets.add(SlotKeys.of(handler, slot));
        } else {
            for (int i = 0; i <= 40; i++) targets.add("inv:" + i);
        }
        String wanted = initial != null ? initial : "inv:" + player.getInventory().getSelectedSlot();
        target = Math.max(0, targets.indexOf(wanted));
    }

    public static void open(Screen parent, String targetKey) {
        MinecraftClient client = MinecraftClient.getInstance();
        switching = parent != null;
        try {
            client.setScreen(new GhostPickerScreen(parent, targetKey));
        } finally {
            switching = false;
        }
    }

    @Override
    protected void init() {
        if (tabs.isEmpty()) buildTabs();
        left = (width - PANEL) / 2;
        tabsPerRow = PANEL / 20;
        int top = 6 + ((tabs.size() + tabsPerRow - 1) / tabsPerRow) * 20;

        search = field(left, top, PANEL - 22, "Search name or id", query);
        search.setChangedListener(s -> { query = s; scroll = 0; filter(); });
        addDrawableChild(ButtonWidget.builder(Text.literal("\u2699"),
                        b -> client.setScreen(new GhostConfigScreen(this)))
                .dimensions(left + PANEL - 20, top, 20, 16).build());

        gridX = left + 8;
        gridY = top + 20;
        rows = Math.max(2, (height - gridY - 62) / CELL);
        int below = gridY + rows * CELL + 4;

        nameField = field(left, below, PANEL / 2 - 2, "Custom name (optional)", nameText);
        nameField.setChangedListener(s -> nameText = s);
        enchantField = field(left + PANEL / 2 + 2, below, PANEL / 2 - 2, "sharpness:5, mending", enchantText);
        enchantField.setChangedListener(s -> enchantText = s);

        addDrawableChild(ButtonWidget.builder(Text.literal("<"), b -> step(-1))
                .dimensions(left, below + 20, 20, 18).build());
        addDrawableChild(ButtonWidget.builder(Text.literal(">"), b -> step(1))
                .dimensions(left + PANEL - 20, below + 20, 20, 18).build());
        filter();
    }

    @Override
    protected void setInitialFocus() {
        setInitialFocus(search);
    }

    private TextFieldWidget field(int x, int y, int w, String hint, String value) {
        TextFieldWidget f = new TextFieldWidget(textRenderer, x, y, w, 16, Text.literal(hint));
        f.setMaxLength(128);
        f.setPlaceholder(Text.literal(hint));
        f.setText(value);
        return addDrawableChild(f);
    }

    private void buildTabs() {
        List<ItemStack> all = Registries.ITEM.stream()
                .filter(i -> i != Items.AIR).map(Item::getDefaultStack).toList();
        tabs.add(new Tab(Text.literal("All items"), new ItemStack(Items.COMPASS), all));

        List<ItemStack> recent = GhostRegistry.get().recent().stream()
                .flatMap(id -> all.stream().filter(s -> id(s).equals(id)).limit(1)).toList();
        tabs.add(new Tab(Text.literal("Recent"), new ItemStack(Items.CLOCK), recent));

        /* Creative groups are empty until populated. Passing 'true' for operator items usually
           differs from vanilla's value, so the creative screen still rebuilds its own search. */
        ItemGroups.updateDisplayContext(client.world.getEnabledFeatures(), true,
                client.world.getRegistryManager());
        for (ItemGroup group : ItemGroups.getGroupsToDisplay()) {
            if (group.getType() != ItemGroup.Type.CATEGORY) continue;
            tabs.add(new Tab(group.getDisplayName(), group.getIcon(),
                    List.copyOf(group.getDisplayStacks())));
        }
    }

    private static String id(ItemStack stack) {
        return Registries.ITEM.getId(stack.getItem()).toString();
    }

    private void filter() {
        String q = query.trim().toLowerCase(Locale.ROOT);
        shown = tabs.get(tab).items().stream()
                .filter(s -> q.isEmpty() || id(s).contains(q)
                        || s.getName().getString().toLowerCase(Locale.ROOT).contains(q))
                .toList();
        scroll = Math.min(scroll, maxScroll());
    }

    private int maxScroll() {
        return Math.max(0, (shown.size() + COLS - 1) / COLS - rows);
    }

    private void step(int by) {
        target = Math.floorMod(target + by, targets.size());
    }

    private int tabAt(double mx, double my) {
        for (int i = 0; i < tabs.size(); i++) {
            int x = left + (i % tabsPerRow) * 20, y = 4 + (i / tabsPerRow) * 20;
            if (mx >= x && mx < x + 20 && my >= y && my < y + 20) return i;
        }
        return -1;
    }

    private int itemAt(double mx, double my) {
        if (mx < gridX || my < gridY || mx >= gridX + COLS * CELL || my >= gridY + rows * CELL) return -1;
        int i = (scroll + (int) (my - gridY) / CELL) * COLS + (int) (mx - gridX) / CELL;
        return i < shown.size() ? i : -1;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        // The screen background is already drawn for us; calling renderBackground again would crash
        context.fill(gridX - 2, gridY - 1, gridX + COLS * CELL + 12, gridY + rows * CELL + 1, 0xC0101010);
        super.render(context, mouseX, mouseY, delta);

        for (int i = 0; i < tabs.size(); i++) {
            int x = left + (i % tabsPerRow) * 20, y = 4 + (i / tabsPerRow) * 20;
            context.fill(x, y, x + 19, y + 19, i == tab ? 0xFF808080 : 0xC0303030);
            context.drawItem(tabs.get(i).icon(), x + 1, y + 1);
        }

        int hovered = itemAt(mouseX, mouseY);
        for (int i = scroll * COLS; i < Math.min(shown.size(), (scroll + rows) * COLS); i++) {
            int x = gridX + (i % COLS) * CELL, y = gridY + (i / COLS - scroll) * CELL;
            if (i == hovered) context.fill(x, y, x + CELL, y + CELL, 0x80FFFFFF);
            context.drawItem(shown.get(i), x + 1, y + 1);
        }

        int barX = gridX + COLS * CELL + 4, track = rows * CELL;
        int thumb = maxScroll() == 0 ? track : Math.max(10, track * rows / (rows + maxScroll()));
        int thumbY = gridY + (maxScroll() == 0 ? 0 : (track - thumb) * scroll / maxScroll());
        context.fill(barX, gridY, barX + 6, gridY + track, 0xFF202020);
        context.fill(barX, thumbY, barX + 6, thumbY + thumb, 0xFFA0A0A0);

        String key = targets.get(target);
        GhostItem ghost = GhostRegistry.get().ghost(key);
        String label = "Target: " + SlotKeys.label(key) + (ghost == null ? "" : " (x" + ghost.count() + ")");
        context.drawCenteredTextWithShadow(textRenderer, label, width / 2, gridY + rows * CELL + 29, 0xFFFFFFFF);

        int hoveredTab = tabAt(mouseX, mouseY);
        if (hoveredTab >= 0) context.drawTooltip(textRenderer, tabs.get(hoveredTab).name(), mouseX, mouseY);
        else if (hovered >= 0) context.drawItemTooltip(textRenderer, shown.get(hovered), mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (super.mouseClicked(click, doubled)) return true;
        int t = tabAt(click.x(), click.y());
        if (t >= 0) {
            tab = t;
            scroll = 0;
            filter();
            return true;
        }
        int barX = gridX + COLS * CELL + 4;
        if (click.x() >= barX && click.x() < barX + 6 && click.y() >= gridY && click.y() < gridY + rows * CELL) {
            dragging = true;
            dragTo(click.y());
            return true;
        }
        int i = itemAt(click.x(), click.y());
        if (i < 0 || click.button() > 1) return false;
        pick(shown.get(i), click);
        return true;
    }

    private void pick(ItemStack picked, Click click) {
        String key = targets.get(target);
        GhostItem old = GhostRegistry.get().ghost(key);
        String itemId = id(picked);
        boolean cycle = click.hasShift() && old != null && old.itemId().equals(itemId);
        GhostItem next = cycle ? old.withCount(old.nextCount())
                : new GhostItem(itemId, 1, nameText, parseEnchants(enchantText));
        GhostRegistry.get().put(key, next);
        // Shift-click and right-click keep the picker open
        if (click.button() == 0 && !click.hasShift()) close();
    }

    private static List<GhostItem.Enchant> parseEnchants(String text) {
        List<GhostItem.Enchant> result = new ArrayList<>();
        for (String part : text.toLowerCase(Locale.ROOT).split(",")) {
            String[] bits = part.trim().split(":");
            if (bits[0].isEmpty()) continue;
            boolean namespaced = bits.length == 3 || (bits.length == 2 && !bits[1].matches("\\d+"));
            String id = namespaced ? bits[0] + ":" + bits[1] : "minecraft:" + bits[0];
            String last = bits[bits.length - 1];
            int level = last.matches("\\d{1,3}") ? Math.max(1, Math.min(255, Integer.parseInt(last))) : 1;
            result.add(new GhostItem.Enchant(id, level));
        }
        return result;
    }

    private void dragTo(double y) {
        double f = Math.max(0, Math.min(1, (y - gridY) / (rows * CELL)));
        scroll = (int) Math.round(f * maxScroll());
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        if (!dragging) return super.mouseDragged(click, dx, dy);
        dragTo(click.y());
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        dragging = false;
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) Math.signum(vertical)));
        return true;
    }

    @Override
    public void close() {
        Screen back = parent;
        // If the server closed the container meanwhile, don't reopen a dead screen
        if (back instanceof HandledScreen<?> hs && client.player.currentScreenHandler != hs.getScreenHandler()) {
            back = null;
        }
        client.setScreen(back);
    }

    @Override
    public boolean shouldPause() { return false; }
}
