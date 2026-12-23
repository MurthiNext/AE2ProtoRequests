package com.murthinext.ae2pr.api.machine.multiblock;

import appeng.api.stacks.AEKey;
import java.math.BigInteger;
import java.util.Map;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

// 缓冲内容掉落的注入点，由塌缩实现安装
public final class CollapseSink {

    @FunctionalInterface
    public interface Sink {
        void dropBufferedContents(Level level, BlockPos pos, ResourceLocation id, Map<AEKey, BigInteger> keys);
    }

    private static volatile Sink sink;

    private CollapseSink() {}

    public static synchronized void install(Sink value) {
        if (sink != null) {
            throw new IllegalStateException("Collapse sink already installed");
        }
        sink = Objects.requireNonNull(value, "value");
    }

    public static boolean isInstalled() {
        return sink != null;
    }

    public static void dropBufferedContents(
            Level level, BlockPos pos, ResourceLocation id, Map<AEKey, BigInteger> keys) {
        Sink installed = sink;
        if (installed == null) {
            throw new IllegalStateException("Collapse sink not installed");
        }
        installed.dropBufferedContents(level, pos, id, keys);
    }
}
