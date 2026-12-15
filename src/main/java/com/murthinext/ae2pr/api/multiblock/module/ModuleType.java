package com.murthinext.ae2pr.api.multiblock.module;

import com.murthinext.ae2pr.api.Ids;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

public record ModuleType(ResourceLocation id, int maxCount, boolean uniform) {

    private static final Map<ResourceLocation, ModuleType> BY_ID = new ConcurrentHashMap<>();

    public ModuleType {
        if (maxCount < -1) {
            throw new IllegalArgumentException("Invalid module install limit: " + maxCount);
        }
    }

    public static ModuleType of(String path, int maxCount) {
        return register(new ModuleType(Ids.of(path), maxCount, false));
    }

    // 同结构内全部该类型模块须为同一种方块，禁止混装
    public static ModuleType uniform(String path) {
        return register(new ModuleType(Ids.of(path), -1, true));
    }

    private static ModuleType register(ModuleType type) {
        BY_ID.put(type.id(), type);
        return type;
    }

    @Nullable
    public static ModuleType byId(@Nullable ResourceLocation id) {
        return id == null ? null : BY_ID.get(id);
    }

    public String translationKey() {
        return "module." + id.getNamespace() + "." + id.getPath();
    }
}
