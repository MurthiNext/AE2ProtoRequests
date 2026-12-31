package com.murthinext.ae2pr.api.material;

import com.murthinext.ae2pr.api.util.HookSlot;
import org.jetbrains.annotations.Nullable;

/**
 * 外部模组材料数据注入点：本地未声明化学信息的材料可按 id 从这里补全元素、组成与化学式。
 */
public final class MaterialDataHook {

    public record ExternalData(
            @Nullable Element element,
            @Nullable Composition composition,
            @Nullable String formula) {}

    @FunctionalInterface
    public interface Resolver {
        @Nullable
        ExternalData resolve(String materialId);
    }

    private static final HookSlot<Resolver> HOOK = new HookSlot<>("MaterialDataHook");

    private MaterialDataHook() {}

    public static void install(Resolver resolver) {
        HOOK.install(resolver);
    }

    public static boolean isInstalled() {
        return HOOK.isInstalled();
    }

    @Nullable
    public static ExternalData resolve(String materialId) {
        Resolver resolver = HOOK.getOrNull();
        return resolver == null ? null : resolver.resolve(materialId);
    }
}
