package com.murthinext.ae2pr.api.util;

import org.jetbrains.annotations.Nullable;

public final class EnumUtils {

    private EnumUtils() {}

    public static <E extends Enum<E>> E byName(Class<E> enumClass, @Nullable String name, E fallback) {
        E resolved = byNameOrNull(enumClass, name);
        return resolved != null ? resolved : fallback;
    }

    @Nullable
    public static <E extends Enum<E>> E byNameOrNull(Class<E> enumClass, @Nullable String name) {
        if (name == null || name.isEmpty()) {
            return null;
        }
        for (E candidate : enumClass.getEnumConstants()) {
            if (candidate.name().equals(name)) {
                return candidate;
            }
        }
        return null;
    }
}
