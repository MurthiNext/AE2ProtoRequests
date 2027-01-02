package com.murthinext.ae2pr.core.mining;

import com.murthinext.ae2pr.api.mining.MiningPoolEntry;
import com.murthinext.ae2pr.api.mining.MiningStratum;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

final class DimensionMiningPool {

    private final ResourceLocation dimension;
    private final List<MiningPoolEntry> defaultEntries;
    private final EnumMap<MiningStratum, List<MiningPoolEntry>> stratumEntries;
    private final Map<ResourceLocation, MiningPoolRule.OverrideSpec> overrides;

    DimensionMiningPool(
            ResourceLocation dimension,
            List<MiningPoolEntry> defaultEntries,
            EnumMap<MiningStratum, List<MiningPoolEntry>> stratumEntries,
            Map<ResourceLocation, MiningPoolRule.OverrideSpec> overrides) {
        this.dimension = dimension;
        this.defaultEntries = List.copyOf(defaultEntries);
        this.stratumEntries = stratumEntries;
        this.overrides = Map.copyOf(overrides);
    }

    ResourceLocation dimension() {
        return dimension;
    }

    List<MiningPoolEntry> entriesFor(@Nullable MiningStratum stratum) {
        if (stratum != null) {
            List<MiningPoolEntry> dedicated = stratumEntries.get(stratum);
            if (dedicated != null) {
                return dedicated;
            }
        }
        return defaultEntries;
    }

    boolean hasDedicatedStratumPool(MiningStratum stratum) {
        return stratumEntries.containsKey(stratum);
    }

    @Nullable
    MiningPoolRule.OverrideSpec overrideFor(ResourceLocation blockId) {
        return overrides.get(blockId);
    }

    @Nullable
    MiningPoolEntry sampleOre(
            RandomSource random,
            @Nullable MiningStratum stratum,
            int y,
            @Nullable ResourceLocation biomeId,
            double localBiomeMultiplier,
            @Nullable Predicate<MiningPoolEntry> filter) {
        List<MiningPoolEntry> pool = entriesFor(stratum);
        if (pool.isEmpty()) {
            return null;
        }
        double totalWeight = 0.0D;
        double[] weights = new double[pool.size()];
        for (int i = 0; i < pool.size(); i++) {
            MiningPoolEntry entry = pool.get(i);
            if (filter != null && !filter.test(entry)) {
                continue;
            }
            double w = entry.weightAt(y, biomeId, localBiomeMultiplier);
            weights[i] = w;
            totalWeight += w;
        }
        if (totalWeight <= 0.0D) {
            return null;
        }
        double roll = random.nextDouble() * totalWeight;
        double cursor = 0.0D;
        for (int i = 0; i < pool.size(); i++) {
            if (weights[i] <= 0.0D) {
                continue;
            }
            cursor += weights[i];
            if (roll <= cursor) {
                return pool.get(i);
            }
        }
        for (int i = pool.size() - 1; i >= 0; i--) {
            if (weights[i] > 0.0D) {
                return pool.get(i);
            }
        }
        return null;
    }

    static DimensionMiningPool build(
            ResourceLocation dimension, List<MiningPoolEntry> scanned, List<MiningPoolRule> rules) {
        Map<ResourceLocation, MiningPoolRule.OverrideSpec> overrides = new HashMap<>();
        Set<ResourceLocation> excludedBlocks = new HashSet<>();
        List<TagKey<Block>> excludedTags = new ArrayList<>();

        boolean replaceDefault = false;
        List<MiningPoolEntry> addedDefault = new ArrayList<>();
        EnumMap<MiningStratum, Boolean> stratumReplaceAuto = new EnumMap<>(MiningStratum.class);
        EnumMap<MiningStratum, List<MiningPoolEntry>> stratumAdded = new EnumMap<>(MiningStratum.class);

        for (MiningPoolRule rule : rules) {
            for (MiningPoolRule.OverrideSpec spec : rule.overrides()) {
                overrides.put(spec.blockId(), spec);
            }
            for (String exclude : rule.excludes()) {
                if (exclude.startsWith("#")) {
                    ResourceLocation tagId = ResourceLocation.tryParse(exclude.substring(1));
                    if (tagId != null) {
                        excludedTags.add(BlockTags.create(tagId));
                    }
                } else {
                    ResourceLocation blockId = ResourceLocation.tryParse(exclude);
                    if (blockId != null) {
                        excludedBlocks.add(blockId);
                    }
                }
            }
            List<MiningPoolEntry> converted = new ArrayList<>(rule.entries().size());
            for (MiningPoolRule.EntrySpec spec : rule.entries()) {
                converted.add(new MiningPoolEntry(
                        spec.blockId(),
                        spec.weight(),
                        spec.minY(),
                        spec.maxY(),
                        spec.peakY(),
                        spec.plateau(),
                        spec.trapezoid(),
                        spec.biomes(),
                        spec.biomes().isEmpty() ? 1.0D : 0.1D,
                        null,
                        0,
                        0));
            }
            if (rule.stratum() == null) {
                if (rule.replaceMode() || rule.replaceAutoScan()) {
                    replaceDefault = true;
                }
                addedDefault.addAll(converted);
            } else {
                MiningStratum s = rule.stratum();
                if (rule.replaceMode() || rule.replaceAutoScan()) {
                    stratumReplaceAuto.put(s, true);
                }
                stratumAdded.computeIfAbsent(s, k -> new ArrayList<>()).addAll(converted);
            }
        }

        List<MiningPoolEntry> baseDefault = new ArrayList<>();
        if (!replaceDefault) {
            baseDefault.addAll(scanned);
        }
        baseDefault.addAll(addedDefault);
        List<MiningPoolEntry> finalDefault = finalizeEntries(baseDefault, overrides, excludedBlocks, excludedTags);

        EnumMap<MiningStratum, List<MiningPoolEntry>> finalStrata = new EnumMap<>(MiningStratum.class);
        for (Map.Entry<MiningStratum, List<MiningPoolEntry>> entry : stratumAdded.entrySet()) {
            MiningStratum s = entry.getKey();
            List<MiningPoolEntry> combined = new ArrayList<>();
            if (!Boolean.TRUE.equals(stratumReplaceAuto.get(s))) {
                combined.addAll(scanned);
            }
            combined.addAll(entry.getValue());
            finalStrata.put(s, finalizeEntries(combined, overrides, excludedBlocks, excludedTags));
        }

        return new DimensionMiningPool(dimension, finalDefault, finalStrata, overrides);
    }

    private static List<MiningPoolEntry> finalizeEntries(
            List<MiningPoolEntry> raw,
            Map<ResourceLocation, MiningPoolRule.OverrideSpec> overrides,
            Set<ResourceLocation> excludedBlocks,
            List<TagKey<Block>> excludedTags) {
        List<MiningPoolEntry> result = new ArrayList<>(raw.size());
        for (MiningPoolEntry entry : raw) {
            if (isExcluded(entry.blockId(), excludedBlocks, excludedTags)) {
                continue;
            }
            Block block = ForgeRegistries.BLOCKS.getValue(entry.blockId());
            if (block == null || block == Blocks.AIR) {
                continue;
            }
            MiningPoolRule.OverrideSpec ov = overrides.get(entry.blockId());
            if (ov != null) {
                double adjustedWeight = entry.baseWeight() * ov.weightMultiplier();
                if (adjustedWeight <= 0.0D) {
                    continue;
                }
                result.add(new MiningPoolEntry(
                        entry.blockId(),
                        adjustedWeight,
                        entry.minY(),
                        entry.maxY(),
                        entry.peakY(),
                        entry.plateau(),
                        entry.trapezoid(),
                        entry.biomes(),
                        entry.biomeCoverage(),
                        ov.overrideLootItem() != null ? ov.overrideLootItem() : entry.overrideLootItem(),
                        ov.enrichmentMin() > 0 ? ov.enrichmentMin() : entry.enrichmentMin(),
                        ov.enrichmentMax() > 0 ? ov.enrichmentMax() : entry.enrichmentMax(),
                        entry.veinId()));
            } else if (entry.baseWeight() > 0.0D) {
                result.add(entry);
            }
        }
        return result;
    }

    private static boolean isExcluded(
            ResourceLocation blockId, Set<ResourceLocation> excludedBlocks, List<TagKey<Block>> excludedTags) {
        if (excludedBlocks.contains(blockId)) {
            return true;
        }
        Block block = ForgeRegistries.BLOCKS.getValue(blockId);
        if (block == null || block == Blocks.AIR) {
            return true;
        }
        if (block.defaultBlockState().is(MiningStratum.POOL_BLACKLIST)) {
            return true;
        }
        for (TagKey<Block> tag : excludedTags) {
            if (block.defaultBlockState().is(tag)) {
                return true;
            }
        }
        return false;
    }
}
