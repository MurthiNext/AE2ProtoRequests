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
        return formulaType.clampValue(value, 1.0D);
    }
}
