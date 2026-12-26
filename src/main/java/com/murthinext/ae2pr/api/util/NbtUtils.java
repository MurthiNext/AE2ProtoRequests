package com.murthinext.ae2pr.api.util;

import appeng.api.config.FuzzyMode;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public final class NbtUtils {

    private NbtUtils() {}

    public static FuzzyMode getFuzzyMode(ItemStack stack, String key) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(key)) {
            return FuzzyMode.IGNORE_ALL;
        }
        return EnumUtils.byName(FuzzyMode.class, tag.getString(key), FuzzyMode.IGNORE_ALL);
    }

    public static void setFuzzyMode(ItemStack stack, String key, FuzzyMode mode) {
        stack.getOrCreateTag().putString(key, mode.name());
    }

    public static String getString(ItemStack stack, String key) {
        CompoundTag tag = stack.getTag();
        return tag != null ? tag.getString(key) : "";
    }

    public static void setStringOrRemove(ItemStack stack, String key, @Nullable String value) {
        if (value == null || value.isBlank()) {
            CompoundTag tag = stack.getTag();
            if (tag != null) {
                tag.remove(key);
            }
        } else {
            stack.getOrCreateTag().putString(key, value);
        }
    }

    public static boolean getBoolean(ItemStack stack, String key, boolean defaultValue) {
        CompoundTag tag = stack.getTag();
        return tag == null || !tag.contains(key) ? defaultValue : tag.getBoolean(key);
    }

    public static void setBooleanOrRemoveDefault(ItemStack stack, String key, boolean value, boolean defaultValue) {
        if (value == defaultValue) {
            CompoundTag tag = stack.getTag();
            if (tag != null) {
                tag.remove(key);
            }
        } else {
            stack.getOrCreateTag().putBoolean(key, value);
        }
    }

    public static void putBlockPosList(CompoundTag tag, String key, List<BlockPos> positions) {
        long[] packed = new long[positions.size()];
        for (int i = 0; i < positions.size(); i++) {
            packed[i] = positions.get(i).asLong();
        }
        tag.putLongArray(key, packed);
    }

    public static List<BlockPos> getBlockPosList(CompoundTag tag, String key) {
        long[] packed = tag.getLongArray(key);
        List<BlockPos> positions = new ArrayList<>(packed.length);
        for (long value : packed) {
            positions.add(BlockPos.of(value));
        }
        return positions;
    }
}
