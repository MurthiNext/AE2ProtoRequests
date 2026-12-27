package com.murthinext.ae2pr.api.machine;

import com.murthinext.ae2pr.api.upgrade.FormulaUpgradeType;

public enum DataStat {
    SPEED("speed", FormulaUpgradeType.SPEED, true),
    ENERGY("energy", FormulaUpgradeType.ENERGY, true),
    PARALLEL("parallel", FormulaUpgradeType.PARALLEL, false);

    private final String key;
    private final FormulaUpgradeType formulaType;
    private final boolean multiplier;

    DataStat(String key, FormulaUpgradeType formulaType, boolean multiplier) {
        this.key = key;
        this.formulaType = formulaType;
        this.multiplier = multiplier;
    }

    public String key() {
        return key;
    }

    public FormulaUpgradeType formulaType() {
        return formulaType;
    }

    public boolean isMultiplier() {
        return multiplier;
    }

    public double clamp(double value) {
        if (!Double.isFinite(value)) {
            return 1.0;
        }
        return switch (this) {
            case SPEED -> Math.min(Integer.MAX_VALUE, Math.max(1.0, value));
            case PARALLEL -> Math.min(Integer.MAX_VALUE, Math.max(1.0, Math.floor(value)));
            case ENERGY -> Math.max(0.0, value);
        };
    }
}
