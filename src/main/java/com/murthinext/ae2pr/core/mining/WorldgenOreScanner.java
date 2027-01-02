package com.murthinext.ae2pr.core.mining;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import com.murthinext.ae2pr.api.Log;
import com.murthinext.ae2pr.api.mining.MiningHeightRange;
import com.murthinext.ae2pr.api.mining.MiningPoolEntry;
import com.murthinext.ae2pr.api.mining.MiningStratum;
import com.murthinext.ae2pr.api.util.MathUtils;
import com.murthinext.ae2pr.api.util.ReflectionUtils;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntSupplier;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.GeodeConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.ReplaceBlockConfiguration;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.placement.CountPlacement;
import net.minecraft.world.level.levelgen.placement.HeightRangePlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementFilter;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.placement.RarityFilter;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

final class WorldgenOreScanner {

    private static final double MIN_WEIGHT = 0.5D;
    private static final double MAX_WEIGHT = 60.0D;
    private static final int DEFAULT_CUSTOM_SIZE = 8;

    private static final String MEKANISM_DISABLEABLE_FILTER = "mekanism.common.world.DisableableFeaturePlacement";
    private static final String THERMAL_CONFIG_FILTER = "cofh.thermal.core.common.world.ConfigPlacementFilter";

    private static final GenerationStep.Decoration[] ORE_STEPS = {
        GenerationStep.Decoration.RAW_GENERATION,
        GenerationStep.Decoration.LOCAL_MODIFICATIONS,
        GenerationStep.Decoration.UNDERGROUND_ORES,
        GenerationStep.Decoration.UNDERGROUND_DECORATION
    };

    private static final Map<Class<?>, List<Field>> CONFIG_FIELDS_CACHE = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Optional<Method>> SHOULD_PLACE_CACHE = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Optional<Field>> RETRO_GEN_CACHE = new ConcurrentHashMap<>();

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
        RandomSource probeRandom = RandomSource.create(42L);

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
                    collectPlacedFeature(placedHolder, biomeId, genContext, level, probeRandom, accumulators);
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
                    acc.height.minY(),
                    acc.height.maxY(),
                    acc.height.peakY(),
                    acc.height.plateau(),
                    acc.height.trapezoid(),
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
            RandomSource probeRandom,
            Map<FeatureKey, FeatureAccumulator> accumulators) {
        PlacedFeature placed = placedHolder.value();
        List<PlacementModifier> modifiers = placed.placement();
        if (isDisabledByPlacementFilter(modifiers, probeRandom)) {
            return;
        }
        double frequency = extractFrequency(modifiers);
        if (frequency <= 0.0D) {
            return;
        }

        ConfiguredFeature<?, ?> rootFeature = placed.feature().value();
        List<ExtractedOreGroup> oreGroups = new ArrayList<>();
        rootFeature.getFeatures().forEach(configured -> {
            ExtractedOreGroup group = extractOreGroup(configured.config(), probeRandom);
            if (group != null && !group.states.isEmpty() && group.size > 0) {
                oreGroups.add(group);
            }
        });
        if (oreGroups.isEmpty()) {
            return;
        }

        MiningHeightRange height = extractHeight(modifiers, genContext, level);
        if (height == null) {
            return;
        }
        ResourceLocation featureId =
                placedHolder.unwrapKey().map(ResourceKey::location).orElse(null);

        for (ExtractedOreGroup group : oreGroups) {
            Set<ResourceLocation> seenBlocksInGroup = new LinkedHashSet<>();
            for (BlockState state : group.states) {
                if (!MiningStratum.isOreBlock(state) || state.is(MiningStratum.POOL_BLACKLIST)) {
                    continue;
                }
                Block block = state.getBlock();
                ResourceLocation blockId = ForgeRegistries.BLOCKS.getKey(block);
                if (blockId == null || !seenBlocksInGroup.add(blockId)) {
                    continue;
                }
                FeatureKey key = new FeatureKey(featureId, blockId, height.minY(), height.maxY());
                FeatureAccumulator acc = accumulators.computeIfAbsent(
                        key, k -> new FeatureAccumulator(blockId, group.size, frequency, height));
                acc.biomeCount++;
                if (biomeId != null) {
                    acc.biomes.add(biomeId);
                }
            }
        }
    }

    @Nullable
    private static ExtractedOreGroup extractOreGroup(FeatureConfiguration config, RandomSource probeRandom) {
        if (config instanceof OreConfiguration oreConfig) {
            if (oreConfig.size <= 0 || oreConfig.targetStates.isEmpty()) {
                return null;
            }
            List<BlockState> states = new ArrayList<>(oreConfig.targetStates.size());
            for (OreConfiguration.TargetBlockState target : oreConfig.targetStates) {
                if (target != null && target.state != null) {
                    states.add(target.state);
                }
            }
            return new ExtractedOreGroup(states, oreConfig.size);
        }
        if (config instanceof ReplaceBlockConfiguration replaceConfig) {
            List<BlockState> states = new ArrayList<>(replaceConfig.targetStates.size());
            for (OreConfiguration.TargetBlockState target : replaceConfig.targetStates) {
                if (target != null && target.state != null) {
                    states.add(target.state);
                }
            }
            return new ExtractedOreGroup(states, 1);
        }
        if (config instanceof GeodeConfiguration geodeConfig) {
            List<BlockState> states = new ArrayList<>(4);
            sampleStateProvider(geodeConfig.geodeBlockSettings.innerLayerProvider, probeRandom, states);
            sampleStateProvider(geodeConfig.geodeBlockSettings.alternateInnerLayerProvider, probeRandom, states);
            sampleStateProvider(geodeConfig.geodeBlockSettings.middleLayerProvider, probeRandom, states);
            sampleStateProvider(geodeConfig.geodeBlockSettings.outerLayerProvider, probeRandom, states);
            return states.isEmpty() ? null : new ExtractedOreGroup(states, DEFAULT_CUSTOM_SIZE);
        }
        return extractReflectiveOreGroup(config, probeRandom);
    }

    // 兼容 Mekanism ResizableOreFeatureConfig 等直接实现 FeatureConfiguration 的自定义矿石配置
    @Nullable
    private static ExtractedOreGroup extractReflectiveOreGroup(FeatureConfiguration config, RandomSource probeRandom) {
        List<Field> fields =
                CONFIG_FIELDS_CACHE.computeIfAbsent(config.getClass(), WorldgenOreScanner::collectInstanceFields);
        if (fields.isEmpty()) {
            return null;
        }
        List<BlockState> states = new ArrayList<>();
        Integer detectedSize = null;
        for (Field field : fields) {
            Object value;
            try {
                value = field.get(config);
            } catch (IllegalAccessException exception) {
                continue;
            }
            if (value == null) {
                continue;
            }
            collectBlockStates(value, probeRandom, states);
            if (detectedSize == null && field.getName().toLowerCase(Locale.ROOT).contains("size")) {
                detectedSize = readSizeValue(value);
            }
        }
        if (states.isEmpty()) {
            return null;
        }
        int size = detectedSize != null ? detectedSize : DEFAULT_CUSTOM_SIZE;
        return size > 0 ? new ExtractedOreGroup(states, size) : null;
    }

    private static List<Field> collectInstanceFields(Class<?> type) {
        List<Field> result = new ArrayList<>();
        Class<?> current = type;
        while (current != null && current != Object.class) {
            for (Field field : current.getDeclaredFields()) {
                int mods = field.getModifiers();
                if (Modifier.isStatic(mods) || field.isSynthetic()) {
                    continue;
                }
                try {
                    field.setAccessible(true);
                    result.add(field);
                } catch (RuntimeException ignored) {
                    // 跳过不可访问字段
                }
            }
            current = current.getSuperclass();
        }
        return List.copyOf(result);
    }

    private static void collectBlockStates(Object value, RandomSource probeRandom, List<BlockState> out) {
        if (value instanceof OreConfiguration.TargetBlockState target) {
            if (target.state != null) {
                out.add(target.state);
            }
            return;
        }
        if (value instanceof BlockState state) {
            out.add(state);
            return;
        }
        if (value instanceof Block block) {
            out.add(block.defaultBlockState());
            return;
        }
        if (value instanceof BlockStateProvider provider) {
            sampleStateProvider(provider, probeRandom, out);
            return;
        }
        if (value instanceof Iterable<?> iterable) {
            for (Object item : iterable) {
                if (item instanceof OreConfiguration.TargetBlockState target && target.state != null) {
                    out.add(target.state);
                } else if (item instanceof BlockState state) {
                    out.add(state);
                } else if (item instanceof Block block) {
                    out.add(block.defaultBlockState());
                }
            }
            return;
        }
        if (value.getClass().isArray()) {
            int length = Array.getLength(value);
            for (int i = 0; i < length; i++) {
                Object item = Array.get(value, i);
                if (item instanceof OreConfiguration.TargetBlockState target && target.state != null) {
                    out.add(target.state);
                } else if (item instanceof BlockState state) {
                    out.add(state);
                } else if (item instanceof Block block) {
                    out.add(block.defaultBlockState());
                }
            }
        }
    }

    private static void sampleStateProvider(
            @Nullable BlockStateProvider provider, RandomSource random, List<BlockState> out) {
        if (provider == null) {
            return;
        }
        try {
            BlockState state = provider.getState(random, BlockPos.ZERO);
            if (state != null) {
                out.add(state);
            }
        } catch (RuntimeException ignored) {
            // 依赖真实坐标的自定义 provider 安全跳过
        }
    }

    @Nullable
    private static Integer readSizeValue(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof IntSupplier supplier) {
            try {
                return supplier.getAsInt();
            } catch (RuntimeException ignored) {
                return null;
            }
        }
        if (value instanceof IntProvider provider) {
            return (provider.getMinValue() + provider.getMaxValue()) / 2;
        }
        return null;
    }

    private static boolean isDisabledByPlacementFilter(List<PlacementModifier> modifiers, RandomSource random) {
        for (PlacementModifier modifier : modifiers) {
            if (!(modifier instanceof PlacementFilter)) {
                continue;
            }
            String className = modifier.getClass().getName();
            if (MEKANISM_DISABLEABLE_FILTER.equals(className)) {
                if (isRetroGenFilter(modifier) || !invokeShouldPlace(modifier, random)) {
                    return true;
                }
            } else if (THERMAL_CONFIG_FILTER.equals(className)) {
                if (!invokeShouldPlace(modifier, random)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isRetroGenFilter(PlacementModifier modifier) {
        Optional<Field> field = RETRO_GEN_CACHE.computeIfAbsent(
                modifier.getClass(), type -> Optional.ofNullable(ReflectionUtils.findField(type, "retroGen")));
        if (field.isEmpty()) {
            return false;
        }
        try {
            return field.get().getBoolean(modifier);
        } catch (IllegalAccessException exception) {
            return false;
        }
    }

    private static boolean invokeShouldPlace(PlacementModifier modifier, RandomSource random) {
        Optional<Method> method = SHOULD_PLACE_CACHE.computeIfAbsent(
                modifier.getClass(),
                type -> Optional.ofNullable(ReflectionUtils.findMethod(
                        type, "shouldPlace", PlacementContext.class, RandomSource.class, BlockPos.class)));
        if (method.isEmpty()) {
            return true;
        }
        try {
            Object result = method.get().invoke(modifier, null, random, BlockPos.ZERO);
            return !(result instanceof Boolean allowed) || allowed;
        } catch (Throwable throwable) {
            Log.LOGGER.debug(
                    "Failed to evaluate config placement filter {}",
                    modifier.getClass().getName(),
                    throwable);
            return true;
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
                            double avg = (provider.getMinValue() + provider.getMaxValue()) * 0.5D;
                            if (avg <= 0.0D) {
                                return 0.0D;
                            }
                            frequency *= avg;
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

    @Nullable
    private static MiningHeightRange extractHeight(
            List<PlacementModifier> modifiers, WorldGenerationContext genContext, ServerLevel level) {
        boolean sawHeightModifier = false;
        for (PlacementModifier modifier : modifiers) {
            if (modifier instanceof HeightRangePlacement heightPlacement) {
                sawHeightModifier = true;
                MiningHeightRange parsed = MiningHeightRange.parse(heightPlacement, genContext, level);
                if (parsed != null) {
                    return parsed;
                }
            }
        }
        return sawHeightModifier ? null : MiningHeightRange.fullWorld(level);
    }

    private record ExtractedOreGroup(List<BlockState> states, int size) {}

    private record FeatureKey(@Nullable ResourceLocation featureId, ResourceLocation blockId, int minY, int maxY) {}

    private static final class FeatureAccumulator {
        final ResourceLocation blockId;
        final int size;
        final double frequency;
        final MiningHeightRange height;
        final Set<ResourceLocation> biomes = new LinkedHashSet<>();
        int biomeCount;

        FeatureAccumulator(ResourceLocation blockId, int size, double frequency, MiningHeightRange height) {
            this.blockId = blockId;
            this.size = size;
            this.frequency = frequency;
            this.height = height;
        }
    }
}
