package com.murthinext.ae2pr.api.machine;

import java.util.Objects;
import java.util.function.DoubleSupplier;

// 机器模板的数值调节入口，由模组配置注入，避免 api 直接读取 Config
public final class MachineTuningHook {

    private record Tuning(DoubleSupplier speedPerCard, DoubleSupplier energyMultiplierPerCard) {}

    private static volatile Tuning tuning;

    private MachineTuningHook() {}

    public static synchronized void install(DoubleSupplier speedPerCard, DoubleSupplier energyMultiplierPerCard) {
        if (tuning != null) {
            throw new IllegalStateException("MachineTuningHook already installed");
        }
        tuning = new Tuning(
                Objects.requireNonNull(speedPerCard, "speedPerCard"),
                Objects.requireNonNull(energyMultiplierPerCard, "energyMultiplierPerCard"));
    }

    public static boolean isInstalled() {
        return tuning != null;
    }

    public static double speedPerCard() {
        return require().speedPerCard().getAsDouble();
    }

    public static double energyMultiplierPerCard() {
        return require().energyMultiplierPerCard().getAsDouble();
    }

    private static Tuning require() {
        Tuning installed = tuning;
        if (installed == null) {
            throw new IllegalStateException("MachineTuningHook not installed");
        }
        return installed;
    }
}
