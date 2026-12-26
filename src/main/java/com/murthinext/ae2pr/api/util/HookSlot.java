package com.murthinext.ae2pr.api.util;

import java.util.Objects;
import org.jetbrains.annotations.Nullable;

// 一次性注入槽：封装 volatile + synchronized 安装语义
public final class HookSlot<T> {

    private final String name;
    private final String missingMessage;

    @Nullable
    private volatile T value;

    public HookSlot(String name) {
        this(name, name + " not installed");
    }

    public HookSlot(String name, String missingMessage) {
        this.name = Objects.requireNonNull(name, "name");
        this.missingMessage = Objects.requireNonNull(missingMessage, "missingMessage");
    }

    public synchronized void install(T implementation) {
        if (value != null) {
            throw new IllegalStateException(name + " already installed");
        }
        value = Objects.requireNonNull(implementation, "implementation");
    }

    public boolean isInstalled() {
        return value != null;
    }

    @Nullable
    public T getOrNull() {
        return value;
    }

    public T require() {
        T installed = value;
        if (installed == null) {
            throw new IllegalStateException(missingMessage);
        }
        return installed;
    }
}
