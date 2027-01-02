package com.murthinext.ae2pr.integration.gtceu;

import com.mojang.datafixers.util.Either;
import com.murthinext.ae2pr.api.mining.MiningHeightRange;
import com.murthinext.ae2pr.api.mining.MiningPoolEntry;
import com.murthinext.ae2pr.api.mining.MiningStratum;
import com.murthinext.ae2pr.api.util.MathUtils;
import com.murthinext.ae2pr.api.util.ReflectionUtils;
import com.murthinext.ae2pr.api.util.ReflectiveBridge;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.placement.HeightRangePlacement;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

/**
 * 通过反射扫描 GregTech Modern（GTCEu）的 GTRegistries.ORE_VEINS 矿脉定义，
 * 覆盖其绕过原版 PlacedFeature 的自定义矿脉体系及数据包/KubeJS 矿脉修改。
 */
final class GtceuOreVeinBridge {

    private static final double MIN_WEIGHT = 0.5D;
    private static final double MAX_WEIGHT = 60.0D;

    private static final ReflectiveBridge<Handles> BRIDGE = new ReflectiveBridge<>(GtceuOreVeinBridge::createHandles);

    private GtceuOreVeinBridge() {}

    static List<MiningPoolEntry> scanDimension(ServerLevel level) {
        if (!GtceuCompat.isLoaded()) {
            return List.of();
        }
        Handles handles = BRIDGE.get();
        if (handles == null) {
            return List.of();
        }
        try {
            return scanWithHandles(handles, level);
        } catch (Throwable throwable) {
            BRIDGE.failOnce(
                    "Failed to scan GTCEu ore veins for dimension "
                            + level.dimension().location(),
                    throwable);
            return List.of();
        }
    }

    @SuppressWarnings("unchecked")
    private static List<MiningPoolEntry> scanWithHandles(Handles handles, ServerLevel level) throws Exception {
        Set<Holder<Biome>> possibleBiomes =
                level.getChunkSource().getGenerator().getBiomeSource().possibleBiomes();
        if (possibleBiomes.isEmpty()) {
            return List.of();
        }
        int totalBiomes = possibleBiomes.size();
        ResourceKey<Level> dimensionKey = level.dimension();
        ResourceLocation dimensionId = dimensionKey.location();
        WorldGenerationContext genContext =
                new WorldGenerationContext(level.getChunkSource().getGenerator(), level);

        Object rawEntries = handles.registryEntries.invoke(handles.oreVeinsRegistry);
        if (!(rawEntries instanceof Collection<?> entryCollection) || entryCollection.isEmpty()) {
            return List.of();
        }

        List<Map.Entry<ResourceLocation, Object>> sortedVeins = new ArrayList<>(entryCollection.size());
        for (Object item : entryCollection) {
            if (item instanceof Map.Entry<?, ?> mapEntry
                    && mapEntry.getKey() instanceof ResourceLocation id
                    && mapEntry.getValue() != null) {
                sortedVeins.add((Map.Entry<ResourceLocation, Object>) mapEntry);
            }
        }
        sortedVeins.sort(Comparator.comparing(Map.Entry::getKey));

        List<MiningPoolEntry> results = new ArrayList<>();
        for (Map.Entry<ResourceLocation, Object> veinPair : sortedVeins) {
            Object definition = veinPair.getValue();
            if (!matchesDimension(handles, definition, dimensionKey, dimensionId)) {
                continue;
            }
            float density = ((Number) handles.veinDensity.invoke(definition)).floatValue();
            if (density <= 0.0F) {
                continue;
            }
            Object generator = handles.veinGenerator.invoke(definition);
            if (generator == null) {
                continue;
            }

            Set<ResourceLocation> matchedBiomes = new LinkedHashSet<>();
            long totalBiomeWeight = 0L;
            int matchedBiomeCount = 0;
            for (Holder<Biome> biomeHolder : possibleBiomes) {
                if (!Boolean.TRUE.equals(handles.veinIsForBiome.invoke(definition, biomeHolder))) {
                    continue;
                }
                int biomeWeight = ((Number) handles.veinWeightForBiome.invoke(definition, biomeHolder)).intValue();
                if (biomeWeight <= 0) {
                    continue;
                }
                matchedBiomeCount++;
                totalBiomeWeight += biomeWeight;
                biomeHolder.unwrapKey().map(ResourceKey::location).ifPresent(matchedBiomes::add);
            }
            if (matchedBiomeCount == 0 || totalBiomeWeight <= 0L) {
                continue;
            }

            double avgVeinWeight = (double) totalBiomeWeight / matchedBiomeCount;
            double coverage = MathUtils.clamp((double) matchedBiomeCount / totalBiomes, 0.0D, 1.0D);

            Object rawRange = handles.veinRange.invoke(definition);
            MiningHeightRange height = rawRange instanceof HeightRangePlacement placement
                    ? MiningHeightRange.parse(placement, genContext, level)
                    : MiningHeightRange.fullWorld(level);
            if (height == null) {
                continue;
            }

            double clusterAvg = 32.0D;
            Object rawCluster = handles.veinClusterSize.invoke(definition);
            if (rawCluster instanceof IntProvider intProvider) {
                clusterAvg = Math.max(1.0D, (intProvider.getMinValue() + intProvider.getMaxValue()) * 0.5D);
            }
            double effectiveSize = Math.max(1.0D, clusterAvg * density);

            Object preferredPrefix = resolvePreferredPrefix(handles, handles.veinLayer.invoke(definition));
            Object rawAllEntries = handles.generatorGetAllEntries.invoke(generator);
            if (!(rawAllEntries instanceof List<?> veinEntries) || veinEntries.isEmpty()) {
                continue;
            }

            Map<ResourceLocation, Integer> blockChances = new LinkedHashMap<>();
            long totalChance = 0L;
            for (Object rawEntry : veinEntries) {
                ResolvedVeinItem resolved = resolveVeinItem(handles, rawEntry, preferredPrefix);
                if (resolved == null || resolved.chance <= 0) {
                    continue;
                }
                BlockState state = resolved.state;
                if (!MiningStratum.isOreBlock(state) || state.is(MiningStratum.POOL_BLACKLIST)) {
                    continue;
                }
                ResourceLocation blockId = ForgeRegistries.BLOCKS.getKey(state.getBlock());
                if (blockId == null) {
                    continue;
                }
                blockChances.merge(blockId, resolved.chance, Integer::sum);
                totalChance += resolved.chance;
            }
            if (blockChances.isEmpty() || totalChance <= 0L) {
                continue;
            }

            double veinScore =
                    Math.pow(avgVeinWeight, 0.72D) * Math.pow(effectiveSize, 0.25D) * (0.35D + 0.65D * coverage);
            for (Map.Entry<ResourceLocation, Integer> oreEntry : blockChances.entrySet()) {
                double share = (double) oreEntry.getValue() / totalChance;
                double weight = MathUtils.clamp(veinScore * share, MIN_WEIGHT, MAX_WEIGHT);
                results.add(new MiningPoolEntry(
                        oreEntry.getKey(),
                        weight,
                        height.minY(),
                        height.maxY(),
                        height.peakY(),
                        height.plateau(),
                        height.trapezoid(),
                        matchedBiomes,
                        coverage,
                        null,
                        0,
                        0));
            }
        }
        return results;
    }

    private static boolean matchesDimension(
            Handles handles, Object definition, ResourceKey<Level> dimensionKey, ResourceLocation dimensionId)
            throws Exception {
        Object rawFilter = handles.veinDimensionFilter.invoke(definition);
        if (rawFilter instanceof Set<?> filter && !filter.isEmpty()) {
            for (Object entry : filter) {
                if (dimensionKey.equals(entry)) {
                    return true;
                }
                if (entry instanceof ResourceKey<?> key && dimensionId.equals(key.location())) {
                    return true;
                }
            }
            return false;
        }
        Object layer = handles.veinLayer.invoke(definition);
        if (layer != null && handles.layerIsApplicable != null) {
            return Boolean.TRUE.equals(handles.layerIsApplicable.invoke(layer, dimensionId));
        }
        return false;
    }

    @Nullable
    private static Object resolvePreferredPrefix(Handles handles, @Nullable Object layer) throws Exception {
        if (layer == null || handles.layerSerializedName == null) {
            return handles.prefixOre;
        }
        Object rawName = handles.layerSerializedName.invoke(layer);
        if (!(rawName instanceof String name)) {
            return handles.prefixOre;
        }
        String lower = name.toLowerCase(Locale.ROOT);
        if (lower.contains("nether") && handles.prefixOreNetherrack != null) {
            return handles.prefixOreNetherrack;
        }
        if (lower.contains("end") && handles.prefixOreEndstone != null) {
            return handles.prefixOreEndstone;
        }
        if (lower.contains("deepslate") && handles.prefixOreDeepslate != null) {
            return handles.prefixOreDeepslate;
        }
        return handles.prefixOre;
    }

    @Nullable
    private static ResolvedVeinItem resolveVeinItem(
            Handles handles, @Nullable Object rawEntry, @Nullable Object preferredPrefix) throws Exception {
        if (rawEntry == null) {
            return null;
        }
        if (rawEntry instanceof Map.Entry<?, ?> legacyEntry) {
            int chance = legacyEntry.getKey() instanceof Number num ? num.intValue() : 1;
            BlockState state = resolveEitherState(handles, legacyEntry.getValue(), preferredPrefix);
            return state != null ? new ResolvedVeinItem(state, chance) : null;
        }
        if (handles.veinEntryChance != null && handles.veinEntryVein != null) {
            int chance = ((Number) handles.veinEntryChance.invoke(rawEntry)).intValue();
            BlockState state = resolveEitherState(handles, handles.veinEntryVein.invoke(rawEntry), preferredPrefix);
            if (state == null && handles.veinEntryMapToBlockState != null) {
                Object mapped = handles.veinEntryMapToBlockState.invoke(rawEntry);
                if (mapped instanceof BlockState mappedState) {
                    state = mappedState;
                }
            }
            return state != null ? new ResolvedVeinItem(state, chance) : null;
        }
        return null;
    }

    @Nullable
    private static BlockState resolveEitherState(
            Handles handles, @Nullable Object rawVein, @Nullable Object preferredPrefix) throws Exception {
        if (!(rawVein instanceof Either<?, ?> either)) {
            return rawVein instanceof BlockState state ? state : null;
        }
        Optional<?> left = either.left();
        if (left.isPresent() && left.get() instanceof BlockState state) {
            return state;
        }
        Optional<?> right = either.right();
        if (right.isEmpty()) {
            return null;
        }
        Object material = right.get();
        if (preferredPrefix != null) {
            Block preferred = invokeGetBlock(handles, preferredPrefix, material);
            if (preferred != null && preferred != Blocks.AIR) {
                return preferred.defaultBlockState();
            }
        }
        if (handles.prefixOre != null && handles.prefixOre != preferredPrefix) {
            Block fallback = invokeGetBlock(handles, handles.prefixOre, material);
            if (fallback != null && fallback != Blocks.AIR) {
                return fallback.defaultBlockState();
            }
        }
        return null;
    }

    @Nullable
    private static Block invokeGetBlock(Handles handles, Object prefix, Object material) throws Exception {
        Object result = handles.chemicalGetBlock.invoke(null, prefix, material);
        return result instanceof Block block ? block : null;
    }

    @Nullable
    private static Handles createHandles() {
        try {
            Class<?> registriesClass = ReflectionUtils.findClass("com.gregtechceu.gtceu.api.registry.GTRegistries");
            Class<?> registryClass = ReflectionUtils.findClass("com.gregtechceu.gtceu.api.registry.GTRegistry");
            Class<?> oreDefClass = ReflectionUtils.findClass("com.gregtechceu.gtceu.api.data.worldgen.GTOreDefinition");
            Class<?> layerClass = ReflectionUtils.findClass("com.gregtechceu.gtceu.api.data.worldgen.IWorldGenLayer");
            Class<?> veinGenClass =
                    ReflectionUtils.findClass("com.gregtechceu.gtceu.api.data.worldgen.generator.VeinGenerator");
            Class<?> veinEntryClass = ReflectionUtils.findClass(
                    "com.gregtechceu.gtceu.api.data.worldgen.generator.VeinGenerator$VeinEntry");
            Class<?> tagPrefixClass = ReflectionUtils.findClass("com.gregtechceu.gtceu.api.data.tag.TagPrefix");
            Class<?> materialClass =
                    ReflectionUtils.findClass("com.gregtechceu.gtceu.api.data.chemical.material.Material");
            Class<?> chemicalHelperClass =
                    ReflectionUtils.findClass("com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper");
            if (registriesClass == null
                    || registryClass == null
                    || oreDefClass == null
                    || layerClass == null
                    || veinGenClass == null
                    || tagPrefixClass == null
                    || materialClass == null
                    || chemicalHelperClass == null) {
                BRIDGE.failOnce("GTCEu worldgen classes were not found; ore vein integration disabled", null);
                return null;
            }

            Field oreVeinsField = ReflectionUtils.findField(registriesClass, "ORE_VEINS");
            Method registryEntries = ReflectionUtils.findMethod(registryClass, "entries");
            Method veinDimensionFilter = ReflectionUtils.findMethod(oreDefClass, "dimensionFilter");
            Method veinLayer = ReflectionUtils.findMethod(oreDefClass, "layer");
            Method veinDensity = ReflectionUtils.findMethod(oreDefClass, "density");
            Method veinClusterSize = ReflectionUtils.findMethod(oreDefClass, "clusterSize");
            Method veinRange = ReflectionUtils.findMethod(oreDefClass, "range");
            Method veinIsForBiome = ReflectionUtils.findMethod(oreDefClass, "isForBiome", Holder.class);
            Method veinWeightForBiome = ReflectionUtils.findMethod(oreDefClass, "weightForBiome", Holder.class);
            Method veinGenerator = ReflectionUtils.findMethod(oreDefClass, "veinGenerator");
            Method layerIsApplicable =
                    ReflectionUtils.findMethod(layerClass, "isApplicableForLevel", ResourceLocation.class);
            Method layerSerializedName = ReflectionUtils.findMethod(layerClass, "getSerializedName");
            Method generatorGetAllEntries = ReflectionUtils.findMethod(veinGenClass, "getAllEntries");
            Method chemicalGetBlock =
                    ReflectionUtils.findMethod(chemicalHelperClass, "getBlock", tagPrefixClass, materialClass);

            Method veinEntryVein = veinEntryClass != null ? ReflectionUtils.findMethod(veinEntryClass, "vein") : null;
            Method veinEntryChance =
                    veinEntryClass != null ? ReflectionUtils.findMethod(veinEntryClass, "chance") : null;
            Method veinEntryMapToBlockState =
                    veinEntryClass != null ? ReflectionUtils.findMethod(veinEntryClass, "mapToBlockState") : null;

            Object prefixOre = readStaticField(tagPrefixClass, "ore");
            Object prefixOreDeepslate = readStaticField(tagPrefixClass, "oreDeepslate");
            Object prefixOreNetherrack = readStaticField(tagPrefixClass, "oreNetherrack");
            Object prefixOreEndstone = readStaticField(tagPrefixClass, "oreEndstone");

            if (oreVeinsField == null
                    || registryEntries == null
                    || veinDimensionFilter == null
                    || veinLayer == null
                    || veinDensity == null
                    || veinClusterSize == null
                    || veinRange == null
                    || veinIsForBiome == null
                    || veinWeightForBiome == null
                    || veinGenerator == null
                    || generatorGetAllEntries == null
                    || chemicalGetBlock == null) {
                BRIDGE.failOnce("GTCEu worldgen members were not found; ore vein integration disabled", null);
                return null;
            }

            Object oreVeinsRegistry = oreVeinsField.get(null);
            if (oreVeinsRegistry == null) {
                BRIDGE.failOnce("GTCEu ORE_VEINS registry was null; ore vein integration disabled", null);
                return null;
            }

            return new Handles(
                    oreVeinsRegistry,
                    registryEntries,
                    veinDimensionFilter,
                    veinLayer,
                    veinDensity,
                    veinClusterSize,
                    veinRange,
                    veinIsForBiome,
                    veinWeightForBiome,
                    veinGenerator,
                    layerIsApplicable,
                    layerSerializedName,
                    generatorGetAllEntries,
                    veinEntryVein,
                    veinEntryChance,
                    veinEntryMapToBlockState,
                    chemicalGetBlock,
                    prefixOre,
                    prefixOreDeepslate,
                    prefixOreNetherrack,
                    prefixOreEndstone);
        } catch (Throwable throwable) {
            BRIDGE.failOnce("Failed to initialize GTCEu ore vein integration", throwable);
            return null;
        }
    }

    @Nullable
    private static Object readStaticField(Class<?> type, String name) throws IllegalAccessException {
        Field field = ReflectionUtils.findField(type, name);
        return field != null ? field.get(null) : null;
    }

    private record ResolvedVeinItem(BlockState state, int chance) {}

    private record Handles(
            Object oreVeinsRegistry,
            Method registryEntries,
            Method veinDimensionFilter,
            Method veinLayer,
            Method veinDensity,
            Method veinClusterSize,
            Method veinRange,
            Method veinIsForBiome,
            Method veinWeightForBiome,
            Method veinGenerator,
            @Nullable Method layerIsApplicable,
            @Nullable Method layerSerializedName,
            Method generatorGetAllEntries,
            @Nullable Method veinEntryVein,
            @Nullable Method veinEntryChance,
            @Nullable Method veinEntryMapToBlockState,
            Method chemicalGetBlock,
            @Nullable Object prefixOre,
            @Nullable Object prefixOreDeepslate,
            @Nullable Object prefixOreNetherrack,
            @Nullable Object prefixOreEndstone) {}
}
