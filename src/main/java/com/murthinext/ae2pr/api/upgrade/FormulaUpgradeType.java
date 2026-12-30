package com.murthinext.ae2pr.api.upgrade;

import com.murthinext.ae2pr.api.util.MathUtils;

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

    public double clampValue(double value, double fallback) {
        if (!Double.isFinite(value)) {
            return fallback;
        }
        return clampFinite(value);
    }

    public double clampFinite(double value) {
        return switch (this) {
            case SPEED -> MathUtils.clamp(value, 1.0D, Integer.MAX_VALUE);
            case PARALLEL -> MathUtils.clamp(Math.floor(value), 1.0D, Integer.MAX_VALUE);
            case ENERGY -> Math.max(0.0D, value);
        };
    }

    public double combine(double base, double totalDelta) {
        return clampFinite(base + totalDelta);
    }
}
