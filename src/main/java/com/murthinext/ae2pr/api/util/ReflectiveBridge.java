package com.murthinext.ae2pr.api.util;

import com.murthinext.ae2pr.api.Log;
import org.jetbrains.annotations.Nullable;

/**
 * 软依赖反射入口：双重检查懒加载 + 失败只警告一次。
 */
public final class ReflectiveBridge<T> {

    @FunctionalInterface
    public interface Loader<T> {
        @Nullable
        T load();
    }

    private final Loader<T> loader;

    @Nullable
    private volatile T value;

    private volatile boolean initialized;
    private volatile boolean reported;

    public ReflectiveBridge(Loader<T> loader) {
        this.loader = loader;
    }

    @Nullable
    public T get() {
        if (initialized) {
            return value;
        }
        synchronized (this) {
            if (initialized) {
                return value;
            }
            value = loader.load();
            initialized = true;
            return value;
        }
    }

    public void failOnce(String message, @Nullable Throwable throwable) {
        if (reported) {
            return;
        }
        reported = true;
        if (throwable != null) {
            Log.LOGGER.warn(message, throwable);
        } else {
            Log.LOGGER.warn(message);
        }
    }
}
