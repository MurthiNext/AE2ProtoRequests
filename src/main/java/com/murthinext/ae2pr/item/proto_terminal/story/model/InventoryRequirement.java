package com.murthinext.ae2pr.item.proto_terminal.story.model;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.ForgeRegistries;

// 背包物品或标签数量条件（由 "item|id|count" / "tag|id|count" 键解析）
public record InventoryRequirement(ResourceLocation id, boolean tag, int count) {

    private static final int MAX_COUNT = 9999;
    public static final int MAX_KEY_LENGTH = 160;

    public static InventoryRequirement parse(String key) {
        if (key == null || key.length() > MAX_KEY_LENGTH) {
            return null;
        }
        String[] parts = key.split("\\|", -1);
        if (parts.length != 3) {
            return null;
        }
        boolean tag;
        if (parts[0].equals("item")) {
            tag = false;
        } else if (parts[0].equals("tag")) {
            tag = true;
        } else {
            return null;
        }
        ResourceLocation id;
        try {
            id = ResourceLocation.parse(parts[1]);
        } catch (RuntimeException exception) {
            return null;
        }
        int count;
        try {
            count = Integer.parseInt(parts[2]);
        } catch (NumberFormatException exception) {
            return null;
        }
        return count < 1 || count > MAX_COUNT ? null : new InventoryRequirement(id, tag, count);
    }

    public Item resolveItem() {
        return tag ? null : ForgeRegistries.ITEMS.getValue(id);
    }

    public TagKey<Item> resolveTag() {
        return tag ? TagKey.create(Registries.ITEM, id) : null;
    }
}
