package com.ghostitems.mixin;

import com.ghostitems.*;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/* All injections are local: rendering and input only. No ClickSlotC2SPacket is constructed. */
@Mixin(HandledScreen.class)
public abstract class HandledScreenMixin {
    @Shadow @Final protected ScreenHandler handler;
    @Shadow @Nullable protected Slot focusedSlot;

    /** The creative screen re-wraps its slots, so it is left alone. */
    @Unique
    private boolean ghostitems$skip() {
        return (Object) this instanceof CreativeInventoryScreen;
    }

    @Unique
    private ItemStack ghostitems$stack(Slot slot) {
        return GhostRegistry.get().stack(SlotKeys.of(handler, slot));
    }

    // 1.21.11 signature: drawSlot also receives the mouse position
    @Inject(method = "drawSlot", at = @At("HEAD"), cancellable = true)
    private void ghostitems$replace(DrawContext context, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
        if (ghostitems$skip() || !GhostRegistry.get().hideRealItem()) return;
        ItemStack ghost = ghostitems$stack(slot);
        if (ghost.isEmpty()) return;
        GhostRenderer.draw(context, ghost, slot.x, slot.y, slot.x + slot.y * 176);
        ci.cancel(); // the real item is simply not drawn this frame
    }

    @Inject(method = "drawSlot", at = @At("TAIL"))
    private void ghostitems$overlay(DrawContext context, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
        if (ghostitems$skip() || GhostRegistry.get().hideRealItem()) return;
        ItemStack ghost = ghostitems$stack(slot);
        if (!ghost.isEmpty()) GhostRenderer.draw(context, ghost, slot.x, slot.y, slot.x + slot.y * 176);
    }

    @Inject(method = "drawMouseoverTooltip", at = @At("HEAD"), cancellable = true)
    private void ghostitems$tooltip(DrawContext context, int x, int y, CallbackInfo ci) {
        if (ghostitems$skip() || focusedSlot == null || !handler.getCursorStack().isEmpty()) return;
        ItemStack ghost = ghostitems$stack(focusedSlot);
        if (ghost.isEmpty()) return;
        context.drawItemTooltip(MinecraftClient.getInstance().textRenderer, ghost, x, y);
        ci.cancel();
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void ghostitems$key(KeyInput input, CallbackInfoReturnable<Boolean> cir) {
        if (ghostitems$skip()) return;
        // Don't steal letters while a text box (anvil, etc.) has focus
        var focused = ((HandledScreen<?>) (Object) this).getFocused();
        if (focused instanceof net.minecraft.client.gui.widget.TextFieldWidget field && field.isFocused()) return;
        if (GhostItemsClient.pickerKey.matchesKey(input)) {
            ghostitems$openPicker();
            cir.setReturnValue(true);
        } else if (GhostItemsClient.clearKey.matchesKey(input)) {
            ghostitems$clear();
            cir.setReturnValue(true);
        }
    }

    // Lets the hotkeys be bound to mouse buttons
    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void ghostitems$mouse(Click click, boolean doubled, CallbackInfoReturnable<Boolean> cir) {
        if (ghostitems$skip()) return;
        if (GhostItemsClient.pickerKey.matchesMouse(click)) {
            ghostitems$openPicker();
            cir.setReturnValue(true);
        } else if (GhostItemsClient.clearKey.matchesMouse(click)) {
            ghostitems$clear();
            cir.setReturnValue(true);
        }
    }

    /* Vanilla removed() calls handler.onClosed, which wipes the local crafting result.
       Skip that while we only step aside to show the picker. */
    @Inject(method = "removed", at = @At("HEAD"), cancellable = true)
    private void ghostitems$keepHandler(CallbackInfo ci) {
        if (GhostPickerScreen.switching) ci.cancel();
    }

    @Unique
    private void ghostitems$openPicker() {
        HandledScreen<?> self = (HandledScreen<?>) (Object) this;
        String target = focusedSlot == null ? null : SlotKeys.of(handler, focusedSlot);
        MinecraftClient client = MinecraftClient.getInstance();
        // Deferred so the 'g' character event doesn't end up in the search box
        client.send(() -> {
            if (client.currentScreen == self) GhostPickerScreen.open(self, target);
        });
    }

    @Unique
    private void ghostitems$clear() {
        List<String> keys = new ArrayList<>();
        for (Slot slot : handler.slots) keys.add(SlotKeys.of(handler, slot));
        GhostRegistry.get().remove(keys);
    }
}
