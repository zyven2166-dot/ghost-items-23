package com.ghostitems;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

/*
 * PACKET SAFETY: nothing in this mod constructs a ClickSlotC2SPacket or any other packet,
 * calls clickSlot, or writes to a Slot, Inventory or real ItemStack. Ghosts are separate
 * ItemStack objects that only ever get drawn. ClientPlayConnectionEvents below is used
 * purely to drop a local cache; it registers no networking channel.
 */
public class GhostItemsClient implements ClientModInitializer {
    public static KeyBinding pickerKey;
    public static KeyBinding clearKey;

    @Override
    public void onInitializeClient() {
        // 1.21.9+: categories are objects, not translation-key strings
        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("ghostitems", "main"));
        pickerKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.ghostitems.picker", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_G, category));
        clearKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.ghostitems.clear", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_H, category));

        GhostRegistry.get().load();

        // Only fires with no screen open; in-screen presses are handled by the mixin
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (pickerKey.wasPressed()) {
                if (client.currentScreen == null && client.player != null) {
                    GhostPickerScreen.open(null, null);
                }
            }
            while (clearKey.wasPressed()) { /* no inventory open: nothing to clear */ }
        });

        ClientPlayConnectionEvents.JOIN.register((h, s, c) -> GhostRegistry.get().clearCache());
        ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> GhostRegistry.get().clearCache());
    }
}
