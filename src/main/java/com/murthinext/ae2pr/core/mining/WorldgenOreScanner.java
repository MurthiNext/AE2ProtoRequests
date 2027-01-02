package com.murthinext.ae2pr.core.mining;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import com.murthinext.ae2pr.api.Log;
import com.murthinext.ae2pr.api.mining.MiningPoolEntry;
import com.murthinext.ae2pr.api.mining.MiningStratum;
import com.murthinext.ae2pr.api.util.MathUtils;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.heightproviders.HeightProvider;
import net.minecraft.world.level.levelgen.placement.CountPlacement;
import net.minecraft.world.level.levelgen.placement.HeightRangePlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.placement.RarityFilter;
import net.minecraftforge.common.Tags;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

final class WorldgenOreScanner {

    private static final double MIN_WEIGHT = 0.5D;
    private static final double MAX_WEIGHT = 60.0D;
    private static final int FALLBACK_HEIGHT_SAMPLES = 256;

    private static final GenerationStep.Decoration[] ORE_STEPS = {
        GenerationStep.Decoration.UNDERGROUND_ORES, GenerationStep.Decoration.UNDERGROUND_DECORATION
    };

    private WorldgenOreScanner() {}

    static List<MiningPoolEntry> scanDimension(ServerLevel level) {
        Set<Holder<Biome>> possibleBiomes =
                level.getChunkSource().getGenerator().getBiomeSource().possibleBiomes();
        if (possibleBiomes.isEmpty()) {
            return List.of();
        }
        int totalBiomes = possibleBiomes.size();
        WorldGenerationContext genContext =
                new WorldGenerationContext(level.getChunkSource().getGenerator(), level);

        Map<FeatureKey, FeatureAccumulator> accumulators = new LinkedHashMap<>();
        for (Holder<Biome> biomeHolder : possibleBiomes) {
            ResourceLocation biomeId =
                    biomeHolder.unwrapKey().map(ResourceKey::location).orElse(null);
            BiomeGenerationSettings settings = biomeHolder.value().getGenerationSettings();
            List<HolderSet<PlacedFeature>> steps = settings.features();
            for (GenerationStep.Decoration step : ORE_STEPS) {
                int idx = step.ordinal();
                if (idx >= steps.size()) {
                    continue;
                }
                for (Holder<PlacedFeature> placedHolder : steps.get(idx)) {
                    collectPlacedFeature(placedHolder, biomeId, genContext, level, accumulators);
                }
            }
        }

        List<MiningPoolEntry> results = new ArrayList<>(accumulators.size());
        for (FeatureAccumulator acc : accumulators.values()) {
            double coverage = MathUtils.clamp((double) acc.biomeCount / totalBiomes, 0.0D, 1.0D);
            double weight = MathUtils.clamp(
                    Math.pow(Math.max(0.05D, acc.frequency), 0.65D)
                            * Math.sqrt(Math.max(1.0D, acc.size))
                            * (0.35D + 0.65D * coverage),
                    MIN_WEIGHT,
                    MAX_WEIGHT);
            results.add(new MiningPoolEntry(
                    acc.blockId,
                    weight,
                    acc.height.minY,
                    acc.height.maxY,
                    acc.height.peakY,
                    acc.height.plateau,
                    acc.height.trapezoid,
                    acc.biomes,
                    coverage,
                    null,
                    0,
                    0));
        }
        return results;
    }

    private static void collectPlacedFeature(
            Holder<PlacedFeature> placedHolder,
            @Nullable ResourceLocation biomeId,
            WorldGenerationContext genContext,
            ServerLevel level,
            Map<FeatureKey, FeatureAccumulator> accumulators) {
        PlacedFeature placed = placedHolder.value();
        ConfiguredFeature<?, ?> rootFeature = placed.feature().value();
        List<OreConfiguration> oreConfigs = new ArrayList<>();
        rootFeature.getFeatures().forEach(configured -> {
            if (configured.config() instanceof OreConfiguration oreConfig) {
                oreConfigs.add(oreConfig);
            }
        });
        if (oreConfigs.isEmpty()) {
            return;
        }

        HeightShape height = extractHeight(placed.placement(), genContext, level);
        double frequency = extractFrequency(placed.placement());
        ResourceLocation featureId =
                placedHolder.unwrapKey().map(ResourceKey::location).orElse(null);

        for (OreConfiguration oreConfig : oreConfigs) {
            Set<ResourceLocation> seenBlocksInConfig = new LinkedHashSet<>();
            for (OreConfiguration.TargetBlockState target : oreConfig.targetStates) {
                BlockState state = target.state;
                if (!state.is(Tags.Blocks.ORES) || state.is(MiningStratum.POOL_BLACKLIST)) {
                    continue;
                }
                Block block = state.getBlock();
                ResourceLocation blockId = ForgeRegistries.BLOCKS.getKey(block);
                if (blockId == null || !seenBlocksInConfig.add(blockId)) {
                    continue;
                }
                FeatureKey key = new FeatureKey(featureId, blockId, height.minY, height.maxY);
                FeatureAccumulator acc = accumulators.computeIfAbsent(
                        key, k -> new FeatureAccumulator(blockId, oreConfig.size, frequency, height));
                acc.biomeCount++;
                if (biomeId != null) {
                    acc.biomes.add(biomeId);
                }
            }
        }
    }

    private static double extractFrequency(List<PlacementModifier> modifiers) {
        double frequency = 1.0D;
        for (PlacementModifier modifier : modifiers) {
            if (modifier instanceof CountPlacement countPlacement) {
                Optional<JsonElement> encoded = CountPlacement.CODEC
                        .encodeStart(JsonOps.INSTANCE, countPlacement)
                        .result();
                if (encoded.isPresent() && encoded.get().isJsonObject()) {
                    JsonElement countJson = encoded.get().getAsJsonObject().get("count");
                    if (countJson != null) {
                        Optional<IntProvider> parsed = IntProvider.CODEC
                                .parse(JsonOps.INSTANCE, countJson)
                                .result();
                        if (parsed.isPresent()) {
                            IntProvider provider = parsed.get();
                            frequency *= Math.max(0.1D, (provider.getMinValue() + provider.getMaxValue()) * 0.5D);
                        }
                    }
                }
            } else if (modifier instanceof RarityFilter rarityFilter) {
                Optional<JsonElement> encoded = RarityFilter.CODEC
                        .encodeStart(JsonOps.INSTANCE, rarityFilter)
                        .result();
                if (encoded.isPresent() && encoded.get().isJsonObject()) {
                    JsonElement chance = encoded.get().getAsJsonObject().get("chance");
                    if (chance != null && chance.isJsonPrimitive()) {
                        int divisor = Math.max(1, chance.getAsInt());
                        frequency /= divisor;
                    }
                }
            }
        }
        return frequency;
    }

    private static HeightShape extractHeight(
            List<PlacementModifier> modifiers, WorldGenerationContext genContext, ServerLevel level) {
        for (PlacementModifier modifier : modifiers) {
            if (modifier instanceof HeightRangePlacement heightPlacement) {
                Optional<JsonElement> encoded = HeightRangePlacement.CODEC
                        .encodeStart(JsonOps.INSTANCE, heightPlacement)
                        .result();
                if (encoded.isPresent() && encoded.get().isJsonObject()) {
                    JsonElement heightJson = encoded.get().getAsJsonObject().get("height");
                    if (heightJson != null) {
                        HeightShape parsed = parseHeightJson(heightJson, genContext, level);
                        if (parsed != null) {
                            return parsed;
                        }
                    }
                }
            }
        }
        int minY = level.getMinBuildHeight();
        int maxY = level.getMaxBuildHeight() - 1;
        return new HeightShape(minY, maxY, (minY + maxY) / 2, 0, false);
    }

    @Nullable
    private static HeightShape parseHeightJson(
            JsonElement heightJson, WorldGenerationContext genContext, ServerLevel level) {
        if (heightJson.isJsonObject()) {
            JsonObject obj = heightJson.getAsJsonObject();
            String type = obj.has("type") ? obj.get("type").getAsString() : "";
            if (obj.has("min_inclusive") && obj.has("max_inclusive")) {
                Optional<VerticalAnchor> minAnchor = VerticalAnchor.CODEC
                        .parse(JsonOps.INSTANCE, obj.get("min_inclusive"))
                        .result();
                Optional<VerticalAnchor> maxAnchor = VerticalAnchor.CODEC
                        .parse(JsonOps.INSTANCE, obj.get("max_inclusive"))
                        .result();
                if (minAnchor.isPresent() && maxAnchor.isPresent()) {
                    int minY = minAnchor.get().resolveY(genContext);
                    int maxY = maxAnchor.get().resolveY(genContext);
                    if (maxY < minY) {
                        int tmp = minY;
                        minY = maxY;
                        maxY = tmp;
                    }
                    boolean trapezoid = type.contains("trapezoid");
                    int plateau =
                            obj.has("plateau") ? Math.max(0, obj.get("plateau").getAsInt()) : 0;
                    int peakY = (minY + maxY) / 2;
                    return new HeightShape(minY, maxY, peakY, plateau, trapezoid);
                }
            }
        }
        // 无法直接解析的自定义高度提供器采用确定性采样拟合区间
        Optional<HeightProvider> provider =
                HeightProvider.CODEC.parse(JsonOps.INSTANCE, heightJson).result();
        if (provider.isEmpty()) {
            return null;
        }
        try {
            RandomSource random = RandomSource.create(42L);
            int minY = Integer.MAX_VALUE;
            int maxY = Integer.MIN_VALUE;
            long sum = 0L;
            for (int i = 0; i < FALLBACK_HEIGHT_SAMPLES; i++) {
                int sampled = provider.get().sample(random, genContext);
                minY = Math.min(minY, sampled);
                maxY = Math.max(maxY, sampled);
                sum += sampled;
            }
            int peakY = (int) (sum / FALLBACK_HEIGHT_SAMPLES);
            return new HeightShape(
                    Math.max(minY, level.getMinBuildHeight()),
                    Math.min(maxY, level.getMaxBuildHeight() - 1),
                    peakY,
                    0,
                    false);
        } catch (RuntimeException exception) {
            Log.LOGGER.debug("Failed to sample custom HeightProvider during ore scan", exception);
            return null;
        }
    }

    private record FeatureKey(@Nullable ResourceLocation featureId, ResourceLocation blockId, int minY, int maxY) {}

    private record HeightShape(int minY, int maxY, int peakY, int plateau, boolean trapezoid) {}

    private static final class FeatureAccumulator {
        final ResourceLocation blockId;
        final int size;
        final double frequency;
        final HeightShape height;
        final Set<ResourceLocation> biomes = new LinkedHashSet<>();
        int biomeCount;

        FeatureAccumulator(ResourceLocation blockId, int size, double frequency, HeightShape height) {
            this.blockId = blockId;
            this.size = size;
            this.frequency = frequency;
            this.height = height;
        }
    }
}
