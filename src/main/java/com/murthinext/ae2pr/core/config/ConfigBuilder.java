package com.murthinext.ae2pr.core.config;

import com.murthinext.ae2pr.ae2pr;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraftforge.common.ForgeConfigSpec;
import org.jetbrains.annotations.Nullable;

final class ConfigBuilder {
    private final ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();

    @Nullable
    private final String fallbackWarning;

    private final AtomicBoolean fallbackWarned = new AtomicBoolean();

    @Nullable
    private ForgeConfigSpec spec;

    ConfigBuilder(@Nullable String fallbackWarning) {
        this.fallbackWarning = fallbackWarning;
    }

    <T> T section(String path, Supplier<T> factory) {
        builder.push(path);
        try {
            return factory.get();
        } finally {
            builder.pop();
        }
    }

    ConfigEntry<Boolean> bool(String path, boolean defaultValue, String... comment) {
        return wrap(comment(comment).define(path, defaultValue));
    }

    ConfigEntry<Integer> intRange(String path, int defaultValue, int min, int max, String... comment) {
        return wrap(comment(comment).defineInRange(path, defaultValue, min, max));
    }

    ConfigEntry<Long> longRange(String path, long defaultValue, long min, long max, String... comment) {
        return wrap(comment(comment).defineInRange(path, defaultValue, min, max));
    }

    ConfigEntry<Double> doubleRange(String path, double defaultValue, double min, double max, String... comment) {
        return wrap(comment(comment).defineInRange(path, defaultValue, min, max));
    }

    ConfigEntry<List<String>> stringList(
            String path, List<String> defaultValue, Predicate<Object> validator, String... comment) {
        ForgeConfigSpec.ConfigValue<List<? extends String>> value =
                comment(comment).defineListAllowEmpty(path, defaultValue, validator);
        return new ConfigEntry<>(() -> read(value).stream()
                .filter(Objects::nonNull)
                .map(String.class::cast)
                .toList());
    }

    ForgeConfigSpec build() {
        ForgeConfigSpec built = builder.build();
        spec = built;
        return built;
    }

    private ForgeConfigSpec.Builder comment(String... comment) {
        return comment.length == 0 ? builder : builder.comment(comment);
    }

    private <T> ConfigEntry<T> wrap(ForgeConfigSpec.ConfigValue<T> value) {
        return new ConfigEntry<>(() -> read(value));
    }

    // 配置未加载时回退到默认值（如客户端进服同步前）
    private <T> T read(ForgeConfigSpec.ConfigValue<T> value) {
        if (spec != null && spec.isLoaded()) {
            return value.get();
        }
        if (fallbackWarning != null && fallbackWarned.compareAndSet(false, true)) {
            ae2pr.LOGGER.warn(fallbackWarning);
        }
        return value.getDefault();
    }
}
