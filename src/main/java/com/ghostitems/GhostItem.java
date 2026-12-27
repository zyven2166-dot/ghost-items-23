package com.ghostitems;

import java.util.List;

/** Immutable description of a ghost. customName may be null; enchants may be empty. */
public record GhostItem(String itemId, int count, String customName, List<Enchant> enchants) {
    public record Enchant(String id, int level) {}

    public GhostItem {
        count = Math.max(1, Math.min(64, count));
        enchants = enchants == null ? List.of() : List.copyOf(enchants);
        if (customName != null && customName.isBlank()) customName = null;
    }

    public GhostItem withCount(int newCount) {
        return new GhostItem(itemId, newCount, customName, enchants);
    }

    public int nextCount() {
        return count < 16 ? 16 : count < 32 ? 32 : count < 64 ? 64 : 1;
    }
}
