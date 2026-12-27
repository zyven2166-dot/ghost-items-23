package com.ghostitems;

import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.registry.Registries;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;

/*
 * A raw handler slot index means different things in different screens, so:
 *   player inventory slots -> "inv:<inventory index>" (same ghost in every screen)
 *   other slots            -> "<screen type>:<slot id>"
 */
public final class SlotKeys {
    public static String of(ScreenHandler handler, Slot slot) {
        if (slot.inventory instanceof PlayerInventory) return "inv:" + slot.getIndex();
        return type(handler) + ":" + slot.id;
    }

    private static String type(ScreenHandler handler) {
        if (handler instanceof PlayerScreenHandler) return "player_screen";
        try {
            return String.valueOf(Registries.SCREEN_HANDLER.getId(handler.getType()));
        } catch (UnsupportedOperationException e) { // horse and other mount screens have no type
            return handler.getClass().getSimpleName();
        }
    }

    public static String label(String key) {
        if (!key.startsWith("inv:")) return key;
        int i = Integer.parseInt(key.substring(4));
        if (i < 9) return "Hotbar " + (i + 1);
        if (i < 36) return "Inventory " + (i - 8);
        return switch (i) {
            case 36 -> "Boots";
            case 37 -> "Leggings";
            case 38 -> "Chestplate";
            case 39 -> "Helmet";
            case 40 -> "Offhand";
            default -> key;
        };
    }
}
