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
        double value = speedBase.getAsDouble();
        return Double.isFinite(value) ? Math.min(Integer.MAX_VALUE, Math.max(1.0, value)) : 1.0;
    }

    public double energyBase() {
        double value = energyBase.getAsDouble();
        return Double.isFinite(value) ? Math.max(0.0, value) : 1.0;
    }
}
