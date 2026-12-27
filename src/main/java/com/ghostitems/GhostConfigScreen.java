package com.ghostitems;

import java.util.*;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;

public class GhostConfigScreen extends Screen {
    private final Screen parent;
    private KeyBinding capturing;
    private int page;

    public GhostConfigScreen(Screen parent) {
        super(Text.literal("GhostItems settings"));
        this.parent = parent;
    }

    private void button(String label, int y, Runnable action) {
        addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> action.run())
                .dimensions(width / 2 - 130, y, 260, 18).build());
    }

    private String keyLabel(String name, KeyBinding key) {
        return name + ": " + (capturing == key ? "press a key (Esc = unbind)"
                : key.getBoundKeyLocalizedText().getString());
    }

    @Override
    protected void init() {
        GhostRegistry registry = GhostRegistry.get();
        button(keyLabel("Picker", GhostItemsClient.pickerKey), 24,
                () -> { capturing = GhostItemsClient.pickerKey; clearAndInit(); });
        button(keyLabel("Clear", GhostItemsClient.clearKey), 44,
                () -> { capturing = GhostItemsClient.clearKey; clearAndInit(); });
        button("Hide real item under ghost: " + (registry.hideRealItem() ? "ON" : "OFF"), 64,
                () -> { registry.toggleHideRealItem(); clearAndInit(); });

        List<Map.Entry<String, GhostItem>> entries = new ArrayList<>(registry.all().entrySet());
        int perPage = Math.max(1, (height - 140) / 20);
        int pages = Math.max(1, (entries.size() + perPage - 1) / perPage);
        page = Math.min(page, pages - 1);
        for (int i = 0; i < perPage && page * perPage + i < entries.size(); i++) {
            var e = entries.get(page * perPage + i);
            button("Remove " + SlotKeys.label(e.getKey()) + " - "
                            + e.getValue().itemId().replace("minecraft:", ""), 90 + i * 20,
                    () -> { registry.remove(List.of(e.getKey())); clearAndInit(); });
        }
        if (pages > 1) {
            button("Page " + (page + 1) + "/" + pages, height - 46,
                    () -> { page = (page + 1) % pages; clearAndInit(); });
        }
        button("Done", height - 24, this::close);
    }

    private void bind(InputUtil.Key key) {
        capturing.setBoundKey(key);
        capturing = null;
        KeyBinding.updateKeysByCode();
        client.options.write();
        clearAndInit();
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (capturing == null) return super.keyPressed(input);
        bind(input.isEscape() ? InputUtil.UNKNOWN_KEY : InputUtil.fromKeyCode(input));
        return true;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (capturing == null) return super.mouseClicked(click, doubled);
        bind(InputUtil.Type.MOUSE.createFromCode(click.button()));
        return true;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 8, 0xFFFFFFFF);
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}
