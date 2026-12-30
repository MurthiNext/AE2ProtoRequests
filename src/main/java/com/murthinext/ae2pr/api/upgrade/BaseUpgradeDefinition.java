package com.murthinext.ae2pr.api.upgrade;

import java.util.function.DoubleSupplier;
import java.util.function.IntSupplier;

public final class BaseUpgradeDefinition {

    public static final BaseUpgradeDefinition DEFAULT =
            new BaseUpgradeDefinition("default", () -> 1, () -> 1.0, () -> 1.0);

    private final String id;
    private final IntSupplier parallelBase;
    private final DoubleSupplier speedBase;
    private final DoubleSupplier energyBase;

    public BaseUpgradeDefinition(
            String id, IntSupplier parallelBase, DoubleSupplier speedBase, DoubleSupplier energyBase) {
        this.id = id;
        this.parallelBase = parallelBase;
        this.speedBase = speedBase;
        this.energyBase = energyBase;
    }

    public String id() {
        return id;
    }

    public int parallelBase() {
        return Math.max(1, parallelBase.getAsInt());
    }

    public double speedBase() {
        return FormulaUpgradeType.SPEED.clampValue(speedBase.getAsDouble(), 1.0D);
    }

    public double energyBase() {
        return FormulaUpgradeType.ENERGY.clampValue(energyBase.getAsDouble(), 1.0D);
    }
}
