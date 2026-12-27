package com.ghostitems;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public final class GhostRegistry {
    private static final GhostRegistry INSTANCE = new GhostRegistry();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static final class Data {
        Map<String, GhostItem> ghosts = new LinkedHashMap<>();
        List<String> recent = new ArrayList<>();
        boolean hideRealItem = true;
    }

    private final Path file = FabricLoader.getInstance().getConfigDir().resolve("ghostitems.json");
    private final Map<GhostItem, ItemStack> cache = new HashMap<>();
    private Data data = new Data();

    public static GhostRegistry get() { return INSTANCE; }

    public void load() {
        if (!Files.exists(file)) return;
        try {
            Data loaded = GSON.fromJson(Files.readString(file), Data.class);
            if (loaded != null) {
                if (loaded.ghosts == null) loaded.ghosts = new LinkedHashMap<>();
                if (loaded.recent == null) loaded.recent = new ArrayList<>();
                loaded.ghosts.values().removeIf(g -> g == null || g.itemId() == null);
                data = loaded;
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("[GhostItems] Could not read " + file + ": " + e);
        }
    }

    public void save() {
        try {
            Files.writeString(file, GSON.toJson(data));
        } catch (IOException e) {
            System.err.println("[GhostItems] Could not write " + file + ": " + e);
        }
    }

    public GhostItem ghost(String key) { return data.ghosts.get(key); }
    public Map<String, GhostItem> all() { return Collections.unmodifiableMap(data.ghosts); }
    public List<String> recent() { return Collections.unmodifiableList(data.recent); }
    public boolean hideRealItem() { return data.hideRealItem; }

    public void toggleHideRealItem() {
        data.hideRealItem = !data.hideRealItem;
        save();
    }

    public void put(String key, GhostItem ghost) {
        data.ghosts.put(key, ghost);
        data.recent.remove(ghost.itemId());
        data.recent.add(0, ghost.itemId());
        while (data.recent.size() > 20) data.recent.remove(data.recent.size() - 1);
        save();
    }

    public void remove(Collection<String> keys) {
        if (data.ghosts.keySet().removeAll(keys)) save();
    }

    public void clearCache() { cache.clear(); }

    /** The display stack for a key, or EMPTY. Cached because this runs every frame. */
    public ItemStack stack(String key) {
        GhostItem ghost = data.ghosts.get(key);
        return ghost == null ? ItemStack.EMPTY : cache.computeIfAbsent(ghost, this::build);
    }

    private ItemStack build(GhostItem ghost) {
        Identifier id = Identifier.tryParse(ghost.itemId());
        if (id == null || Registries.ITEM.get(id) == Items.AIR) return ItemStack.EMPTY;

        ItemStack stack = new ItemStack(Registries.ITEM.get(id), ghost.count());
        if (ghost.customName() != null) {
            stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal(ghost.customName()));
        }
        var world = MinecraftClient.getInstance().world;
        if (world != null && !ghost.enchants().isEmpty()) {
            // Enchantments are a dynamic registry, so they come from the current world
            var registry = world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
            var builder = new ItemEnchantmentsComponent.Builder(ItemEnchantmentsComponent.DEFAULT);
            for (GhostItem.Enchant e : ghost.enchants()) {
                Identifier enchantId = Identifier.tryParse(e.id());
                if (enchantId == null) continue;
                registry.getEntry(enchantId).ifPresent(entry -> builder.add(entry, e.level()));
            }
            stack.set(DataComponentTypes.ENCHANTMENTS, builder.build());
        }
        return stack;
    }
}
