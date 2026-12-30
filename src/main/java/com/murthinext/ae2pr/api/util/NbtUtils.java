package com.murthinext.ae2pr.api.util;

import appeng.api.config.FuzzyMode;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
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

    public static int getInt(CompoundTag tag, String key, int defaultValue) {
        return tag.contains(key, Tag.TAG_ANY_NUMERIC) ? tag.getInt(key) : defaultValue;
    }

    public static long getLong(CompoundTag tag, String key, long defaultValue) {
        return tag.contains(key, Tag.TAG_ANY_NUMERIC) ? tag.getLong(key) : defaultValue;
    }

    public static double getDouble(CompoundTag tag, String key, double defaultValue) {
        return tag.contains(key, Tag.TAG_ANY_NUMERIC) ? tag.getDouble(key) : defaultValue;
    }

    public static float getFloat(CompoundTag tag, String key, float defaultValue) {
        return tag.contains(key, Tag.TAG_ANY_NUMERIC) ? tag.getFloat(key) : defaultValue;
    }

    public static String getString(CompoundTag tag, String key, String defaultValue) {
        return tag.contains(key, Tag.TAG_STRING) ? tag.getString(key) : defaultValue;
    }

    public static boolean getBoolean(CompoundTag tag, String key, boolean defaultValue) {
        return tag.contains(key, Tag.TAG_BYTE) ? tag.getBoolean(key) : defaultValue;
    }

    @Nullable
    public static Integer getIntOrNull(CompoundTag tag, String key) {
        return tag.contains(key, Tag.TAG_ANY_NUMERIC) ? tag.getInt(key) : null;
    }

    public static <E extends Enum<E>> E getEnum(CompoundTag tag, String key, Class<E> enumClass, E defaultValue) {
        return tag.contains(key, Tag.TAG_STRING)
                ? EnumUtils.byName(enumClass, tag.getString(key), defaultValue)
                : defaultValue;
    }
}
