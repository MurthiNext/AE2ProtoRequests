package com.murthinext.ae2pr.api.machine;

import com.murthinext.ae2pr.api.util.HookSlot;
import java.util.Objects;
import java.util.function.DoubleSupplier;

// 机器模板的数值调节入口，由模组配置注入，避免 api 直接读取 Config
public final class MachineTuningHook {

    private record Tuning(DoubleSupplier speedPerCard, DoubleSupplier energyMultiplierPerCard) {}

    private static final HookSlot<Tuning> HOOK = new HookSlot<>("MachineTuningHook");

    private MachineTuningHook() {}

    public static void install(DoubleSupplier speedPerCard, DoubleSupplier energyMultiplierPerCard) {
        HOOK.install(new Tuning(
                Objects.requireNonNull(speedPerCard, "speedPerCard"),
                Objects.requireNonNull(energyMultiplierPerCard, "energyMultiplierPerCard")));
    }

    public static boolean isInstalled() {
        return HOOK.isInstalled();
    }

    public static double speedPerCard() {
        return HOOK.require().speedPerCard().getAsDouble();
    }

    public static double energyMultiplierPerCard() {
        return HOOK.require().energyMultiplierPerCard().getAsDouble();
    }
}
