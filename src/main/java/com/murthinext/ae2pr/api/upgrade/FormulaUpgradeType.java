package com.murthinext.ae2pr.api.upgrade;

public enum FormulaUpgradeType implements UpgradeKind {
    SPEED,
    PARALLEL,
    ENERGY;

    public double delta(double rawResult) {
        if (!Double.isFinite(rawResult)) {
            return 0.0;
        }
        return switch (this) {
            case SPEED -> Math.max(0.0, rawResult);
            case PARALLEL -> Math.max(0.0, Math.floor(rawResult));
            case ENERGY -> Math.min(0.0, rawResult);
        };
    }

    public double combine(double base, double totalDelta) {
        return switch (this) {
            case SPEED -> Math.min(Integer.MAX_VALUE, Math.max(1.0, base + totalDelta));
            case PARALLEL -> Math.min(Integer.MAX_VALUE, Math.max(1.0, Math.floor(base + totalDelta)));
            case ENERGY -> Math.max(0.0, base + totalDelta);
        };
    }
}
