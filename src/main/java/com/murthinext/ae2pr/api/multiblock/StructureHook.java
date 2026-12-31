package com.murthinext.ae2pr.api.multiblock;

import com.murthinext.ae2pr.api.util.HookSlot;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

/**
 * 结构模板的内容挂钩：由模组在初始化时注入具体仓室，
 * 使通用结构模板不依赖具体注册表。
 */
public final class StructureHook {

    @FunctionalInterface
    public interface PartAppearance {
        void apply(Level level, BlockPos pos, boolean formed, int style, boolean active);
    }

    private record Hooks(
            Supplier<List<Block>> parts,
            Supplier<List<Block>> patternBuffers,
            @Nullable Supplier<Block> networkAccessHatch,
            @Nullable Supplier<Block> dataLinkHatch,
            @Nullable PartAppearance partAppearance) {}

    private static final HookSlot<Hooks> HOOK = new HookSlot<>(
            "StructureHook", "StructureHook must be installed before any structure pattern is initialized");

    private StructureHook() {}

    // 只允许安装一次，避免结构谓词读取到被覆盖的仓室表
    public static void install(
            Supplier<List<Block>> parts,
            Supplier<List<Block>> patternBuffers,
            @Nullable Supplier<Block> networkAccessHatch,
            @Nullable Supplier<Block> dataLinkHatch,
            @Nullable PartAppearance partAppearance) {
        HOOK.install(new Hooks(
                Objects.requireNonNull(parts, "parts"),
                Objects.requireNonNull(patternBuffers, "patternBuffers"),
                networkAccessHatch,
                dataLinkHatch,
                partAppearance));
    }

    public static boolean isInstalled() {
        return HOOK.isInstalled();
    }

    public static List<Block> parts() {
        return HOOK.require().parts().get();
    }

    public static List<Block> patternBuffers() {
        return HOOK.require().patternBuffers().get();
    }

    @Nullable
    static Block networkAccessHatch() {
        Supplier<Block> hatch = HOOK.require().networkAccessHatch();
        return hatch == null ? null : hatch.get();
    }

    @Nullable
    static Block dataLinkHatch() {
        Supplier<Block> hatch = HOOK.require().dataLinkHatch();
        return hatch == null ? null : hatch.get();
    }

    static void applyPartAppearance(Level level, BlockPos pos, boolean formed, int style, boolean active) {
        PartAppearance appearance = HOOK.require().partAppearance();
        if (appearance != null) {
            appearance.apply(level, pos, formed, style, active);
        }
    }
}
