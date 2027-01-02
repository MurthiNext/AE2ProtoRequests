package com.murthinext.ae2pr.api.mining;

import com.murthinext.ae2pr.api.util.MathUtils;

public record MiningProfile(
        double enrichmentGamma,
        int enrichmentMin,
        int enrichmentMax,
        double oreBreakChance,
        double breakChanceMultiplier) {

    public MiningProfile {
        enrichmentGamma = Math.max(0.05D, enrichmentGamma);
        enrichmentMin = Math.max(1, enrichmentMin);
        enrichmentMax = Math.max(enrichmentMin, enrichmentMax);
        oreBreakChance = MathUtils.clamp(oreBreakChance, 0.0D, 1.0D);
        breakChanceMultiplier = Math.max(0.0D, breakChanceMultiplier);
    }

    public int sampleEnrichment(double unitRandom, int minOverride, int maxOverride) {
        int min = minOverride > 0 ? minOverride : enrichmentMin;
        int max = maxOverride >= min ? maxOverride : Math.max(min, enrichmentMax);
        if (min >= max) {
            return min;
        }
        double u = MathUtils.clamp(unitRandom, 0.0D, 0.9999999D);
        int span = max - min + 1;
        int offset = (int) Math.floor(span * Math.pow(u, enrichmentGamma));
        return MathUtils.clamp(min + offset, min, max);
    }
}
