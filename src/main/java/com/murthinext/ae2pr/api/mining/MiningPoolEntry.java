package com.murthinext.ae2pr.api.mining;

import com.murthinext.ae2pr.api.util.MathUtils;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

public record MiningPoolEntry(
        ResourceLocation blockId,
        double baseWeight,
        int minY,
        int maxY,
        int peakY,
        int plateau,
        boolean trapezoid,
        Set<ResourceLocation> biomes,
        double biomeCoverage,
        @Nullable ResourceLocation overrideLootItem,
        int enrichmentMin,
        int enrichmentMax,
        @Nullable ResourceLocation veinId) {

    public MiningPoolEntry(
            ResourceLocation blockId,
            double baseWeight,
            int minY,
            int maxY,
            int peakY,
            int plateau,
            boolean trapezoid,
            Set<ResourceLocation> biomes,
            double biomeCoverage,
            @Nullable ResourceLocation overrideLootItem,
            int enrichmentMin,
            int enrichmentMax) {
        this(
                blockId,
                baseWeight,
                minY,
                maxY,
                peakY,
                plateau,
                trapezoid,
                biomes,
                biomeCoverage,
                overrideLootItem,
                enrichmentMin,
                enrichmentMax,
                null);
    }

    private static final double EDGE_MIN_FACTOR = 0.15D;
    private static final double LOCAL_BIOME_COVERAGE_THRESHOLD = 0.5D;

    public MiningPoolEntry {
        baseWeight = Math.max(0.0D, baseWeight);
        if (maxY < minY) {
            int tmp = minY;
            minY = maxY;
            maxY = tmp;
        }
        peakY = MathUtils.clamp(peakY, minY, maxY);
        plateau = Math.max(0, plateau);
        biomes = Set.copyOf(biomes);
        biomeCoverage = MathUtils.clamp(biomeCoverage, 0.0D, 1.0D);
    }

    public boolean supportsBiomeBoost() {
        return !biomes.isEmpty() && biomeCoverage < LOCAL_BIOME_COVERAGE_THRESHOLD;
    }

    public double heightFactor(int y) {
        if (y < minY || y > maxY) {
            return 0.0D;
        }
        if (!trapezoid || minY == maxY) {
            return 1.0D;
        }
        double halfPlateau = plateau * 0.5D;
        double lowEdge = peakY - halfPlateau;
        double highEdge = peakY + halfPlateau;
        if (y >= lowEdge && y <= highEdge) {
            return 1.0D;
        }
        double ratio;
        if (y < lowEdge) {
            double span = Math.max(1.0D, lowEdge - minY);
            ratio = (y - minY) / span;
        } else {
            double span = Math.max(1.0D, maxY - highEdge);
            ratio = (maxY - y) / span;
        }
        return EDGE_MIN_FACTOR + (1.0D - EDGE_MIN_FACTOR) * MathUtils.clamp(ratio, 0.0D, 1.0D);
    }

    public double weightAt(int y, @Nullable ResourceLocation biomeId, double localBiomeMultiplier) {
        if (baseWeight <= 0.0D) {
            return 0.0D;
        }
        double h = heightFactor(y);
        if (h <= 0.0D) {
            return 0.0D;
        }
        double weight = baseWeight * h;
        if (localBiomeMultiplier > 1.0D && biomeId != null && supportsBiomeBoost() && biomes.contains(biomeId)) {
            weight *= localBiomeMultiplier;
        }
        return weight;
    }

    public boolean hasEnrichmentOverride() {
        return enrichmentMin > 0 && enrichmentMax >= enrichmentMin;
    }
}
