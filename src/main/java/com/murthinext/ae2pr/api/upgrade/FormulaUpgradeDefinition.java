package com.murthinext.ae2pr.api.upgrade;

import com.murthinext.ae2pr.api.Log;
import com.murthinext.ae2pr.api.math.LatexFormula;
import java.util.function.Supplier;

public final class FormulaUpgradeDefinition {
    private final String id;
    private final FormulaUpgradeType type;
    private final String fallback;
    private final Supplier<String> configuredFormula;
    private LatexFormula formula;
    private boolean warned;

    public FormulaUpgradeDefinition(
            String id, FormulaUpgradeType type, String fallback, Supplier<String> configuredFormula) {
        this.id = id;
        this.type = type;
        this.fallback = fallback;
        this.configuredFormula = configuredFormula;
    }

    public String id() {
        return id;
    }

    public FormulaUpgradeType type() {
        return type;
    }

    // 配置校验已保证公式合法；这里再兜底一次，避免同步后的坏值抛异常
    public synchronized LatexFormula formula() {
        String source = configuredFormula.get();
        if (formula == null || !formula.source().equals(source)) {
            try {
                formula = LatexFormula.parse(source);
                warned = false;
            } catch (IllegalArgumentException exception) {
                if (!warned) {
                    Log.LOGGER.warn("Invalid formula {} for upgrade {}; using default", source, id);
                    warned = true;
                }
                if (formula == null || !formula.source().equals(fallback)) {
                    formula = LatexFormula.parse(fallback);
                }
            }
        }
        return formula;
    }

    public synchronized double evaluateDelta(double base) {
        double result = formula().evaluate(base);
        if (!Double.isFinite(result)) {
            if (!warned) {
                Log.LOGGER.warn(
                        "Upgrade {} produced a non-finite result for x_base={}; ignoring this application", id, base);
                warned = true;
            }
            return 0.0;
        }
        return type.delta(result);
    }
}
