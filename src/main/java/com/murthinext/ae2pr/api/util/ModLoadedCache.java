package com.murthinext.ae2pr.api.util;

import net.minecraftforge.fml.ModList;
import org.jetbrains.annotations.Nullable;

// 软依赖模组加载状态缓存
public final class ModLoadedCache {

    private final String modId;

    @Nullable
    private volatile Boolean loaded;

    public ModLoadedCache(String modId) {
        this.modId = modId;
    }

    public boolean isLoaded() {
        Boolean cached = loaded;
        if (cached != null) {
            return cached;
        }
        ModList modList = ModList.get();
        if (modList == null) {
            return false;
        }
        boolean present = modList.isLoaded(modId);
        loaded = present;
        return present;
    }
}
