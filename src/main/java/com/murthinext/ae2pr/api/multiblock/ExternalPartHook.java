package com.murthinext.ae2pr.api.multiblock;

import com.murthinext.ae2pr.api.machine.multiblock.port.MachinePart;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

// 外部模组仓室挂钩：由可选联动模块注入，不参与预览与自动搭建
public final class ExternalPartHook {

    public interface ExternalParts {
        boolean enabled();

        boolean matches(Level level, BlockPos pos, BlockState state);

        @Nullable
        MachinePart adapt(BlockEntity entity);
    }

    @Nullable
    private static volatile ExternalParts externalParts;

    private ExternalPartHook() {}

    public static synchronized void install(ExternalParts parts) {
        if (externalParts != null) {
            throw new IllegalStateException("ExternalPartHook already installed");
        }
        externalParts = Objects.requireNonNull(parts, "parts");
    }

    public static boolean isInstalled() {
        return externalParts != null;
    }

    public static boolean isEnabled() {
        ExternalParts parts = externalParts;
        return parts != null && parts.enabled();
    }

    static boolean matches(Level level, BlockPos pos, BlockState state) {
        ExternalParts parts = externalParts;
        return parts != null && parts.matches(level, pos, state);
    }

    @Nullable
    public static MachinePart adapt(@Nullable BlockEntity entity) {
        ExternalParts parts = externalParts;
        return parts == null || entity == null ? null : parts.adapt(entity);
    }
}
