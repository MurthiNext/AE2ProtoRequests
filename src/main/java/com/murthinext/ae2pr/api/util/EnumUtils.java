package com.murthinext.ae2pr.api.util;

import java.lang.reflect.Array;
import java.util.function.ToIntFunction;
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

    // 按枚举自带的离散 id 建立稠密索引表
    public static final class IdTable<E extends Enum<E>> {

        private final E[] byId;
        private final E fallback;

        private IdTable(E[] byId, E fallback) {
            this.byId = byId;
            this.fallback = fallback;
        }

        public static <E extends Enum<E>> IdTable<E> of(E[] values, ToIntFunction<E> idExtractor, E fallback) {
            int max = 0;
            for (E value : values) {
                max = Math.max(max, idExtractor.applyAsInt(value));
            }
            @SuppressWarnings("unchecked")
            E[] byId = (E[]) Array.newInstance(values.getClass().getComponentType(), max + 1);
            for (E value : values) {
                byId[idExtractor.applyAsInt(value)] = value;
            }
            return new IdTable<>(byId, fallback);
        }

        public E byId(int id) {
            return id >= 0 && id < byId.length && byId[id] != null ? byId[id] : fallback;
        }

        public int size() {
            return byId.length;
        }
    }
}
