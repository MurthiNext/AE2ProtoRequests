package com.murthinext.ae2pr.api.multiblock;

import com.murthinext.ae2pr.api.machine.multiblock.port.MachinePart;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * 结构模板的内容挂钩：由模组在初始化时注入具体仓室，
 * 使通用结构模板不依赖具体注册表
 */
public final class StructureHooks {

    // 把单个仓室格同步为成型/未成型外观
    @FunctionalInterface
    public interface PartAppearance {
        void apply(Level level, BlockPos pos, boolean formed, int style, boolean active);
    }

    private record Hooks(
            Supplier<List<Block>> parts,
            @Nullable Supplier<Block> networkAccessHatch,
            @Nullable PartAppearance partAppearance) {}

    // 外部模组仓室挂钩：由可选联动模块注入，不参与预览与自动搭建
    public interface ExternalParts {
        boolean enabled();

        boolean matches(Level level, BlockPos pos, BlockState state);

        @Nullable
        MachinePart adapt(BlockEntity entity);
    }

    private static volatile Hooks hooks;

    @Nullable
    private static volatile ExternalParts externalParts;

    private StructureHooks() {}

    // 只允许安装一次，避免结构谓词读取到被覆盖的仓室表
    public static synchronized void install(
            Supplier<List<Block>> parts,
            @Nullable Supplier<Block> networkAccessHatch,
            @Nullable PartAppearance partAppearance) {
        if (hooks != null) {
            throw new IllegalStateException("StructureHooks already installed");
        }
        hooks = new Hooks(Objects.requireNonNull(parts, "parts"), networkAccessHatch, partAppearance);
    }

    public static synchronized void installExternalParts(ExternalParts parts) {
        if (externalParts != null) {
            throw new IllegalStateException("External parts hook already installed");
        }
        externalParts = Objects.requireNonNull(parts, "parts");
    }

    public static boolean isInstalled() {
        return hooks != null;
    }

    public static boolean externalPartsEnabled() {
        ExternalParts parts = externalParts;
        return parts != null && parts.enabled();
    }

    static boolean matchesExternalPart(Level level, BlockPos pos, BlockState state) {
        ExternalParts parts = externalParts;
        return parts != null && parts.matches(level, pos, state);
    }

    @Nullable
    public static MachinePart adaptExternalPart(@Nullable BlockEntity entity) {
        ExternalParts parts = externalParts;
        return parts == null || entity == null ? null : parts.adapt(entity);
    }

    public static List<Block> parts() {
        return require().parts().get();
    }

    @Nullable
    static Block networkAccessHatch() {
        Supplier<Block> hatch = require().networkAccessHatch();
        return hatch == null ? null : hatch.get();
    }

    static void applyPartAppearance(Level level, BlockPos pos, boolean formed, int style, boolean active) {
        PartAppearance appearance = require().partAppearance();
        if (appearance != null) {
            appearance.apply(level, pos, formed, style, active);
        }
    }

    private static Hooks require() {
        Hooks value = hooks;
        if (value == null) {
            throw new IllegalStateException(
                    "StructureHooks must be installed before any structure pattern is initialized");
        }
        return value;
    }
}
