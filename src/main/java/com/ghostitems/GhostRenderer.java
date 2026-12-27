package com.ghostitems;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;

public final class GhostRenderer {
    public static void draw(DrawContext context, ItemStack stack, int x, int y, int seed) {
        var text = MinecraftClient.getInstance().textRenderer;
        // Same calls vanilla uses for real slots, so lighting and scale match
        context.drawItem(stack, x, y, seed);
        context.drawStackOverlay(text, stack, x, y);
        // Vanilla hides the bar on undamaged items; the spec wants it on damageable ghosts
        if (stack.isDamageable() && !stack.isDamaged()) {
            context.fill(x + 2, y + 13, x + 15, y + 15, 0xFF000000);
            context.fill(x + 2, y + 13, x + 15, y + 14, 0xFF00FF00);
        }
    }
}
