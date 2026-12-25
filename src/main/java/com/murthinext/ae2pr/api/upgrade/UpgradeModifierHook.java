package com.murthinext.ae2pr.api.upgrade;

import appeng.api.upgrades.IUpgradeInventory;
import java.util.Objects;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

// 升级卡数值修正的注入点，由升级卡实现安装
public final class UpgradeModifierHook {

    @FunctionalInterface
    public interface StatRecorder {
        void record(Component source, double before, double after);
    }

    @FunctionalInterface
    public interface Sink {
        double apply(
                IUpgradeInventory inventory,
                FormulaUpgradeType type,
                double value,
                double speedPerCard,
                @Nullable StatRecorder recorder);
    }

    private static volatile Sink sink;

    private UpgradeModifierHook() {}

    public static synchronized void install(Sink value) {
        if (sink != null) {
            throw new IllegalStateException("UpgradeModifierHook already installed");
        }
        sink = Objects.requireNonNull(value, "value");
    }

    public static boolean isInstalled() {
        return sink != null;
    }

    public static double apply(IUpgradeInventory inventory, FormulaUpgradeType type, double value) {
        return requireSink().apply(inventory, type, value, 0.0D, null);
    }

    public static double apply(
            IUpgradeInventory inventory,
            FormulaUpgradeType type,
            double value,
            double speedPerCard,
            @Nullable StatRecorder recorder) {
        return requireSink().apply(inventory, type, value, speedPerCard, recorder);
    }

    private static Sink requireSink() {
        Sink installed = sink;
        if (installed == null) {
            throw new IllegalStateException("UpgradeModifierHook not installed");
        }
        return installed;
    }
}
