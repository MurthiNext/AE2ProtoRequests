package com.murthinext.ae2pr.core.config;

import java.util.function.Supplier;

public final class ConfigEntry<T> {
    private final Supplier<T> getter;

    ConfigEntry(Supplier<T> getter) {
        this.getter = getter;
    }

    public T get() {
        return getter.get();
    }
}
