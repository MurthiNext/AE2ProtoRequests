package com.murthinext.ae2pr.item.proto_terminal.story;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.ForgeRegistries;

public record UnlockCondition(ResourceLocation id, boolean tag, int count) {

    private static final int MAX_COUNT = 9999;
    public static final int MAX_KEY_LENGTH = 160;

    static String key(ResourceLocation id, boolean tag, int count) {
        return (tag ? "tag|" : "item|") + id + "|" + count;
    }

    public static UnlockCondition parse(String key) {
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
        return count < 1 || count > MAX_COUNT ? null : new UnlockCondition(id, tag, count);
    }

    public Item resolveItem() {
        return tag ? null : ForgeRegistries.ITEMS.getValue(id);
    }

    public TagKey<Item> resolveTag() {
        return tag ? TagKey.create(Registries.ITEM, id) : null;
    }
}
