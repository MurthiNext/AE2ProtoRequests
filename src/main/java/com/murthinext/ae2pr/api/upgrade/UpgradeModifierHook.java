package com.murthinext.ae2pr.api.upgrade;

import appeng.api.upgrades.IUpgradeInventory;
import com.murthinext.ae2pr.api.util.HookSlot;
import java.util.Set;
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
                Set<UpgradeKind> disabledUpgrades,
                @Nullable StatRecorder recorder);
    }

    private static final HookSlot<Sink> HOOK = new HookSlot<>("UpgradeModifierHook");

    private UpgradeModifierHook() {}

    public static void install(Sink value) {
        HOOK.install(value);
    }

    public static boolean isInstalled() {
        return HOOK.isInstalled();
    }

    public static double apply(
            IUpgradeInventory inventory, FormulaUpgradeType type, double value, Set<UpgradeKind> disabledUpgrades) {
        return HOOK.require().apply(inventory, type, value, 0.0D, disabledUpgrades, null);
    }

    public static double apply(
            IUpgradeInventory inventory,
            FormulaUpgradeType type,
            double value,
            double speedPerCard,
            Set<UpgradeKind> disabledUpgrades,
            @Nullable StatRecorder recorder) {
        return HOOK.require().apply(inventory, type, value, speedPerCard, disabledUpgrades, recorder);
    }
}
