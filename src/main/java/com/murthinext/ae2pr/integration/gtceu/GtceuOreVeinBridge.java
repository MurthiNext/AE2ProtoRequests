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
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.placement.HeightRangePlacement;
import net.minecraft.world.level.levelgen.structure.templatesystem.RuleTest;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

/**
 * 通过反射扫描 GregTech Modern（GTCEu）的 GTRegistries.ORE_VEINS 矿脉定义与全部 TagPrefix.ORES 石种变种，
 * 并在开启 needVeinForSemiVoidMining 时按 ServerCache 校验采集点是否落在未枯竭 GT 矿脉的 XZ 范围内。
 */
final class GtceuOreVeinBridge {

    private static final double MIN_WEIGHT = 0.5D;
    private static final double MAX_WEIGHT = 60.0D;
    private static final int DEFAULT_LARGEST_VEIN_SIZE = 80;
    private static final int MIN_SEARCH_RADIUS = 64;
    private static final double MIN_VEIN_RADIUS = 8.0D;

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

    static Predicate<MiningPoolEntry> filterAt(ServerLevel level, BlockPos pos) {
        if (!GtceuCompat.needVeinForSemiVoidMining()) {
            return entry -> true;
        }
        Handles handles = BRIDGE.get();
        if (handles == null || !handles.supportsVeinPresence()) {
            return entry -> true;
        }
        try {
            Set<ResourceLocation> activeVeins = findActiveVeinsAt(handles, level, pos);
            if (activeVeins.isEmpty()) {
                return entry -> entry.veinId() == null;
            }
            return entry -> entry.veinId() == null || activeVeins.contains(entry.veinId());
        } catch (Throwable throwable) {
            BRIDGE.failOnce("Failed to query GTCEu ServerCache veins at " + pos, throwable);
            return entry -> true;
        }
    }

    private static Set<ResourceLocation> findActiveVeinsAt(Handles handles, ServerLevel level, BlockPos pos)
            throws Exception {
        if (handles.serverCacheMaybeInit != null) {
            handles.serverCacheMaybeInit.invoke(handles.serverCacheInstance, level);
        }
        int largestVeinSize = DEFAULT_LARGEST_VEIN_SIZE;
        if (handles.gtOresLargestVeinSize != null) {
            Object rawLargest = handles.gtOresLargestVeinSize.invoke(null);
            if (rawLargest instanceof Number number && number.intValue() > 0) {
                largestVeinSize = number.intValue();
            }
        }
        int searchRadius = Math.max(MIN_SEARCH_RADIUS, largestVeinSize + 32);
        Object rawNearby = handles.serverCacheGetNearbyVeins.invoke(
                handles.serverCacheInstance, level.dimension(), pos, searchRadius);
        if (!(rawNearby instanceof Collection<?> nearby) || nearby.isEmpty()) {
            return Set.of();
        }

        Set<ResourceLocation> active = new HashSet<>();
        for (Object meta : nearby) {
            if (meta == null) {
                continue;
            }
            if (handles.metaDepleted != null && Boolean.TRUE.equals(handles.metaDepleted.invoke(meta))) {
                continue;
            }
            Object rawCenter = handles.metaCenter.invoke(meta);
            Object rawDef = handles.metaDefinition.invoke(meta);
            Object rawId = handles.metaId.invoke(meta);
            if (!(rawCenter instanceof BlockPos center)
                    || rawDef == null
                    || !(rawId instanceof ResourceLocation veinId)) {
                continue;
            }
            double radius = resolveVeinHorizontalRadius(handles, rawDef);
            long dx = (long) pos.getX() - center.getX();
            long dz = (long) pos.getZ() - center.getZ();
            if (dx * dx + dz * dz <= radius * radius) {
                active.add(veinId);
            }
        }
        return active;
    }

    private static double resolveVeinHorizontalRadius(Handles handles, Object definition) throws Exception {
        Object rawCluster = handles.veinClusterSize.invoke(definition);
        if (rawCluster instanceof IntProvider intProvider) {
            return Math.max(MIN_VEIN_RADIUS, Math.ceil(intProvider.getMaxValue() * 0.5D));
        }
        return 16.0D;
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
        RandomSource probeRandom = RandomSource.create(42L);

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
            ResourceLocation veinId = veinPair.getKey();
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

            Object layer = handles.veinLayer.invoke(definition);
            List<Object> layerPrefixes = resolveLayerPrefixes(handles, layer, dimensionId, probeRandom);
            Object rawAllEntries = handles.generatorGetAllEntries.invoke(generator);
            if (!(rawAllEntries instanceof List<?> veinEntries) || veinEntries.isEmpty()) {
                continue;
            }

            List<ResolvedVeinGroup> resolvedGroups = new ArrayList<>();
            long totalChance = 0L;
            for (Object rawEntry : veinEntries) {
                ResolvedVeinGroup resolved = resolveVeinGroup(handles, rawEntry, layerPrefixes);
                if (resolved == null || resolved.chance <= 0 || resolved.blockIds.isEmpty()) {
                    continue;
                }
                resolvedGroups.add(resolved);
                totalChance += resolved.chance;
            }
            if (resolvedGroups.isEmpty() || totalChance <= 0L) {
                continue;
            }

            double veinScore =
                    Math.pow(avgVeinWeight, 0.72D) * Math.pow(effectiveSize, 0.25D) * (0.35D + 0.65D * coverage);

            // 同一矿脉内先合并相同方块集合的权重，再将每个矿物条目总权重均摊至全部匹配石种变种，避免变种数放大总概率
            Map<ResourceLocation, Double> blockWeights = new LinkedHashMap<>();
            for (ResolvedVeinGroup group : resolvedGroups) {
                double share = (double) group.chance / totalChance;
                double groupWeight = MathUtils.clamp(veinScore * share, MIN_WEIGHT, MAX_WEIGHT);
                double perVariant = groupWeight / group.blockIds.size();
                for (ResourceLocation blockId : group.blockIds) {
                    blockWeights.merge(blockId, perVariant, Double::sum);
                }
            }

            for (Map.Entry<ResourceLocation, Double> oreEntry : blockWeights.entrySet()) {
                results.add(new MiningPoolEntry(
                        oreEntry.getKey(),
                        oreEntry.getValue(),
                        height.minY(),
                        height.maxY(),
                        height.peakY(),
                        height.plateau(),
                        height.trapezoid(),
                        matchedBiomes,
                        coverage,
                        null,
                        0,
                        0,
                        veinId));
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

    private static List<Object> resolveLayerPrefixes(
            Handles handles, @Nullable Object layer, ResourceLocation dimensionId, RandomSource probeRandom)
            throws Exception {
        Object primary = resolvePrimaryPrefix(handles, layer);
        RuleTest layerTarget = null;
        if (layer != null && handles.layerGetTarget != null) {
            Object rawTarget = handles.layerGetTarget.invoke(layer);
            if (rawTarget instanceof RuleTest rule) {
                layerTarget = rule;
            }
        }
        boolean netherLayer = isNetherLayer(handles, layer, dimensionId);

        List<Object> matched = new ArrayList<>();
        if (handles.tagPrefixOres != null && handles.oreTypeStoneType != null && layerTarget != null) {
            for (Map.Entry<?, ?> oreEntry : handles.tagPrefixOres.entrySet()) {
                Object prefix = oreEntry.getKey();
                Object oreType = oreEntry.getValue();
                if (prefix == null || oreType == null || matched.contains(prefix)) {
                    continue;
                }
                Object rawSupplier = handles.oreTypeStoneType.invoke(oreType);
                if (!(rawSupplier instanceof Supplier<?> supplier)) {
                    continue;
                }
                Object rawStone = supplier.get();
                if (!(rawStone instanceof BlockState stoneState) || stoneState.isAir()) {
                    continue;
                }
                // 原版 nether_carver_replaceables 包含 base_stone_overworld，下界层需排除主世界石种避免污染与稀释双倍掉落
                if (netherLayer
                        && stoneState.is(BlockTags.BASE_STONE_OVERWORLD)
                        && !stoneState.is(BlockTags.BASE_STONE_NETHER)) {
                    continue;
                }
                if (layerTarget.test(stoneState, probeRandom)) {
                    matched.add(prefix);
                }
            }
        }

        if (matched.isEmpty() && primary != null) {
            matched.add(primary);
        } else if (primary != null) {
            int primaryIndex = matched.indexOf(primary);
            if (primaryIndex > 0) {
                matched.remove(primaryIndex);
                matched.add(0, primary);
            }
        }
        return matched;
    }

    private static boolean isNetherLayer(Handles handles, @Nullable Object layer, ResourceLocation dimensionId)
            throws Exception {
        if (Level.NETHER.location().equals(dimensionId)) {
            return true;
        }
        if (layer == null || handles.layerSerializedName == null) {
            return false;
        }
        Object rawName = handles.layerSerializedName.invoke(layer);
        return rawName instanceof String name && name.toLowerCase(Locale.ROOT).contains("nether");
    }

    @Nullable
    private static Object resolvePrimaryPrefix(Handles handles, @Nullable Object layer) throws Exception {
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
    private static ResolvedVeinGroup resolveVeinGroup(
            Handles handles, @Nullable Object rawEntry, List<Object> layerPrefixes) throws Exception {
        if (rawEntry == null) {
            return null;
        }
        int chance;
        Object rawVein;
        if (rawEntry instanceof Map.Entry<?, ?> legacyEntry) {
            chance = legacyEntry.getKey() instanceof Number num ? num.intValue() : 1;
            rawVein = legacyEntry.getValue();
        } else if (handles.veinEntryChance != null && handles.veinEntryVein != null) {
            chance = ((Number) handles.veinEntryChance.invoke(rawEntry)).intValue();
            rawVein = handles.veinEntryVein.invoke(rawEntry);
        } else {
            return null;
        }
        if (chance <= 0) {
            return null;
        }

        List<BlockState> states = resolveEitherStates(handles, rawVein, layerPrefixes);
        if (states.isEmpty() && !(rawEntry instanceof Map.Entry<?, ?>) && handles.veinEntryMapToBlockState != null) {
            Object mapped = handles.veinEntryMapToBlockState.invoke(rawEntry);
            if (mapped instanceof BlockState mappedState) {
                states = List.of(mappedState);
            }
        }

        Set<ResourceLocation> blockIds = new LinkedHashSet<>();
        for (BlockState state : states) {
            if (!MiningStratum.isOreBlock(state) || state.is(MiningStratum.POOL_BLACKLIST)) {
                continue;
            }
            ResourceLocation blockId = ForgeRegistries.BLOCKS.getKey(state.getBlock());
            if (blockId != null) {
                blockIds.add(blockId);
            }
        }
        return blockIds.isEmpty() ? null : new ResolvedVeinGroup(new ArrayList<>(blockIds), chance);
    }

    private static List<BlockState> resolveEitherStates(
            Handles handles, @Nullable Object rawVein, List<Object> layerPrefixes) throws Exception {
        if (!(rawVein instanceof Either<?, ?> either)) {
            return rawVein instanceof BlockState state ? List.of(state) : List.of();
        }
        Optional<?> left = either.left();
        if (left.isPresent() && left.get() instanceof BlockState state) {
            return List.of(state);
        }
        Optional<?> right = either.right();
        if (right.isEmpty()) {
            return List.of();
        }
        Object material = right.get();
        List<BlockState> resolved = new ArrayList<>();
        Set<Block> seen = new LinkedHashSet<>();
        for (Object prefix : layerPrefixes) {
            Block block = invokeGetBlock(handles, prefix, material);
            if (block != null && block != Blocks.AIR && seen.add(block)) {
                resolved.add(block.defaultBlockState());
            }
        }
        if (resolved.isEmpty() && handles.prefixOre != null) {
            Block fallback = invokeGetBlock(handles, handles.prefixOre, material);
            if (fallback != null && fallback != Blocks.AIR) {
                resolved.add(fallback.defaultBlockState());
            }
        }
        return resolved;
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
            Class<?> oreTypeClass = ReflectionUtils.findClass("com.gregtechceu.gtceu.api.data.tag.TagPrefix$OreType");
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
            Method layerGetTarget = ReflectionUtils.findMethod(layerClass, "getTarget");
            Method generatorGetAllEntries = ReflectionUtils.findMethod(veinGenClass, "getAllEntries");
            Method chemicalGetBlock =
                    ReflectionUtils.findMethod(chemicalHelperClass, "getBlock", tagPrefixClass, materialClass);

            Method veinEntryVein = veinEntryClass != null ? ReflectionUtils.findMethod(veinEntryClass, "vein") : null;
            Method veinEntryChance =
                    veinEntryClass != null ? ReflectionUtils.findMethod(veinEntryClass, "chance") : null;
            Method veinEntryMapToBlockState =
                    veinEntryClass != null ? ReflectionUtils.findMethod(veinEntryClass, "mapToBlockState") : null;

            Object rawTagPrefixOres = readStaticField(tagPrefixClass, "ORES");
            Map<?, ?> tagPrefixOres = rawTagPrefixOres instanceof Map<?, ?> map ? map : null;
            Method oreTypeStoneType =
                    oreTypeClass != null ? ReflectionUtils.findMethod(oreTypeClass, "stoneType") : null;

            Object prefixOre = readStaticField(tagPrefixClass, "ore");
            Object prefixOreDeepslate = readStaticField(tagPrefixClass, "oreDeepslate");
            Object prefixOreNetherrack = readStaticField(tagPrefixClass, "oreNetherrack");
            Object prefixOreEndstone = readStaticField(tagPrefixClass, "oreEndstone");

            // 可选：ServerCache 实时矿脉存在查询（用于 integration.gtceu.needVeinForSemiVoidMining）
            Object serverCacheInstance = null;
            Method serverCacheMaybeInit = null;
            Method serverCacheGetNearbyVeins = null;
            Method metaId = null;
            Method metaCenter = null;
            Method metaDefinition = null;
            Method metaDepleted = null;
            Method gtOresLargestVeinSize = null;

            Class<?> serverCacheClass =
                    ReflectionUtils.findClass("com.gregtechceu.gtceu.integration.map.cache.server.ServerCache");
            Class<?> metaClass =
                    ReflectionUtils.findClass("com.gregtechceu.gtceu.api.data.worldgen.ores.GeneratedVeinMetadata");
            Class<?> gtOresClass = ReflectionUtils.findClass("com.gregtechceu.gtceu.common.data.GTOres");
            if (serverCacheClass != null && metaClass != null) {
                serverCacheInstance = readStaticField(serverCacheClass, "instance");
                serverCacheMaybeInit =
                        ReflectionUtils.findMethod(serverCacheClass, "maybeInitWorld", ServerLevel.class);
                serverCacheGetNearbyVeins = ReflectionUtils.findMethod(
                        serverCacheClass, "getNearbyVeins", ResourceKey.class, BlockPos.class, int.class);
                metaId = ReflectionUtils.findMethod(metaClass, "id");
                metaCenter = ReflectionUtils.findMethod(metaClass, "center");
                metaDefinition = ReflectionUtils.findMethod(metaClass, "definition");
                metaDepleted = ReflectionUtils.findMethod(metaClass, "depleted");
            }
            if (gtOresClass != null) {
                gtOresLargestVeinSize = ReflectionUtils.findMethod(gtOresClass, "getLargestVeinSize");
            }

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
                    layerGetTarget,
                    generatorGetAllEntries,
                    veinEntryVein,
                    veinEntryChance,
                    veinEntryMapToBlockState,
                    chemicalGetBlock,
                    tagPrefixOres,
                    oreTypeStoneType,
                    prefixOre,
                    prefixOreDeepslate,
                    prefixOreNetherrack,
                    prefixOreEndstone,
                    serverCacheInstance,
                    serverCacheMaybeInit,
                    serverCacheGetNearbyVeins,
                    metaId,
                    metaCenter,
                    metaDefinition,
                    metaDepleted,
                    gtOresLargestVeinSize);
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

    private record ResolvedVeinGroup(List<ResourceLocation> blockIds, int chance) {}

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
            @Nullable Method layerGetTarget,
            Method generatorGetAllEntries,
            @Nullable Method veinEntryVein,
            @Nullable Method veinEntryChance,
            @Nullable Method veinEntryMapToBlockState,
            Method chemicalGetBlock,
            @Nullable Map<?, ?> tagPrefixOres,
            @Nullable Method oreTypeStoneType,
            @Nullable Object prefixOre,
            @Nullable Object prefixOreDeepslate,
            @Nullable Object prefixOreNetherrack,
            @Nullable Object prefixOreEndstone,
            @Nullable Object serverCacheInstance,
            @Nullable Method serverCacheMaybeInit,
            @Nullable Method serverCacheGetNearbyVeins,
            @Nullable Method metaId,
            @Nullable Method metaCenter,
            @Nullable Method metaDefinition,
            @Nullable Method metaDepleted,
            @Nullable Method gtOresLargestVeinSize) {

        boolean supportsVeinPresence() {
            return serverCacheInstance != null
                    && serverCacheGetNearbyVeins != null
                    && metaId != null
                    && metaCenter != null
                    && metaDefinition != null;
        }
    }
}
