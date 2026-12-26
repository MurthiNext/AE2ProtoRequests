package com.murthinext.ae2pr.api.machine.multiblock;

import appeng.api.stacks.AEKey;
import com.murthinext.ae2pr.api.util.HookSlot;
import java.math.BigInteger;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

// 缓冲内容掉落的注入点，由塌缩实现安装
public final class CollapseHook {

    @FunctionalInterface
    public interface Sink {
        void dropBufferedContents(Level level, BlockPos pos, ResourceLocation id, Map<AEKey, BigInteger> keys);
    }

    private static final HookSlot<Sink> HOOK = new HookSlot<>("CollapseHook");

    private CollapseHook() {}

    public static void install(Sink value) {
        HOOK.install(value);
    }

    public static boolean isInstalled() {
        return HOOK.isInstalled();
    }

    public static void dropBufferedContents(
            Level level, BlockPos pos, ResourceLocation id, Map<AEKey, BigInteger> keys) {
        HOOK.require().dropBufferedContents(level, pos, id, keys);
    }
}
