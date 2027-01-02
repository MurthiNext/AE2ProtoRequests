package com.murthinext.ae2pr.core.mining;

import com.murthinext.ae2pr.api.mining.MiningEngineHook;
import com.murthinext.ae2pr.api.mining.MiningOutcome;
import com.murthinext.ae2pr.api.mining.MiningPoolEntry;
import com.murthinext.ae2pr.api.mining.MiningPoolSnapshot;
import com.murthinext.ae2pr.api.mining.MiningProfile;
import com.murthinext.ae2pr.api.mining.MiningStratum;
import com.murthinext.ae2pr.api.util.MathUtils;
import com.murthinext.ae2pr.core.config.ServerConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

final class SemiVoidMiningEngine implements MiningEngineHook.Engine {

    private static final int MAX_ENRICHMENT_ROLL_SAMPLES = 8;

    private final MiningPoolManager manager;
    private final Map<ResourceLocation, Boolean> selfDropCache = new ConcurrentHashMap<>();
    private final Map<ResourceLocation, ResourceLocation> previewDropCache = new ConcurrentHashMap<>();

    SemiVoidMiningEngine(MiningPoolManager manager) {
        this.manager = manager;
    }

    void clearCaches() {
        selfDropCache.clear();
        previewDropCache.clear();
    }

    @Override
    public MiningOutcome mine(ServerLevel level, BlockPos pos, MiningProfile profile) {
        BlockState state = level.getBlockState(pos);
        if (isPassThrough(level, pos, state)) {
            return MiningOutcome.passThrough();
        }
        if (isUnbreakable(level, pos, state)) {
            return MiningOutcome.stopUnbreakable();
        }

        DimensionMiningPool pool = manager.poolFor(level);
        ResourceLocation blockId = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        MiningPoolRule.OverrideSpec override = blockId != null ? pool.overrideFor(blockId) : null;

        if (isOre(state, override)) {
            return mineOreBlock(level, pos, state, blockId, override, profile);
        }

        MiningStratum stratum = MiningStratum.match(state);
        if (stratum != null) {
            return mineStratumBlock(level, pos, state, stratum, pool, profile);
        }

        // 非地质人造方块：直接 1x 正常清障并 100% 破坏，防止无限复制人造方块
        List<ItemStack> obstacleDrops = rollStandardDrops(level, pos, state);
        return new MiningOutcome(MiningOutcome.ActionType.CLEAR_OBSTACLE, obstacleDrops, true, 1, null);
    }

    @Override
    public MiningEngineHook.TargetInfo inspect(ServerLevel level, BlockPos pos, MiningProfile profile) {
        BlockState state = level.getBlockState(pos);
        if (isPassThrough(level, pos, state)) {
            return new MiningEngineHook.TargetInfo(MiningEngineHook.TargetKind.PASS_THROUGH, null, 0.0D, 0.0D);
        }
        if (isUnbreakable(level, pos, state)) {
            return new MiningEngineHook.TargetInfo(MiningEngineHook.TargetKind.UNBREAKABLE, null, 0.0D, 0.0D);
        }
        DimensionMiningPool pool = manager.poolFor(level);
        ResourceLocation blockId = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        MiningPoolRule.OverrideSpec override = blockId != null ? pool.overrideFor(blockId) : null;
        if (isOre(state, override)) {
            boolean selfDrop = (override == null || override.overrideLootItem() == null)
                    && isSelfDropping(level, pos, state, blockId);
            double breakChance = selfDrop ? 1.0D : profile.oreBreakChance();
            return new MiningEngineHook.TargetInfo(MiningEngineHook.TargetKind.ORE, null, breakChance, 1.0D);
        }
        MiningStratum stratum = MiningStratum.match(state);
        if (stratum != null) {
            double breakChance = MathUtils.clamp(stratum.breakChance() * profile.breakChanceMultiplier(), 0.0D, 1.0D);
            return new MiningEngineHook.TargetInfo(
                    MiningEngineHook.TargetKind.STRATUM, stratum, breakChance, stratum.oreChance());
        }
        return new MiningEngineHook.TargetInfo(MiningEngineHook.TargetKind.OBSTACLE, null, 1.0D, 0.0D);
    }

    @Override
    public MiningPoolSnapshot clientSnapshot() {
        return manager.clientSnapshot();
    }

    @Nullable
    ResourceLocation resolvePreviewDrop(
            ServerLevel level, ResourceLocation blockId, @Nullable ResourceLocation override) {
        if (override != null) {
            return override;
        }
        return previewDropCache.computeIfAbsent(blockId, id -> {
            Block block = ForgeRegistries.BLOCKS.getValue(id);
            if (block == null || block == Blocks.AIR) {
                return id;
            }
            List<ItemStack> drops = rollStandardDrops(level, BlockPos.ZERO, block.defaultBlockState());
            for (ItemStack drop : drops) {
                if (!drop.isEmpty()) {
                    ResourceLocation itemId = ForgeRegistries.ITEMS.getKey(drop.getItem());
                    if (itemId != null) {
                        return itemId;
                    }
                }
            }
            ResourceLocation selfId = ForgeRegistries.ITEMS.getKey(block.asItem());
            return selfId != null ? selfId : id;
        });
    }

    private MiningOutcome mineOreBlock(
            ServerLevel level,
            BlockPos pos,
            BlockState state,
            @Nullable ResourceLocation blockId,
            @Nullable MiningPoolRule.OverrideSpec override,
            MiningProfile profile) {
        RandomSource random = level.getRandom();
        Item overrideItem = resolveOverrideItem(override != null ? override.overrideLootItem() : null);

        // 存在安全定向产出（如远古残骸 -> 下界合金碎片）时按限定倍率安全富集
        if (overrideItem != null) {
            boolean enrich = ServerConfig.MINER_ENABLE_ORE_ENRICHMENT.get();
            int multiplier = enrich
                    ? profile.sampleEnrichment(random.nextDouble(), override.enrichmentMin(), override.enrichmentMax())
                    : 1;
            List<ItemStack> drops = splitIntoStacks(overrideItem, multiplier);
            boolean shouldBreak = random.nextDouble() < profile.oreBreakChance();
            return new MiningOutcome(MiningOutcome.ActionType.ENRICHED_ORE, drops, shouldBreak, multiplier, blockId);
        }

        // 自指掉落防刷保护：无定向覆盖却直接掉落矿石自身方块时，强制降级为 1x + 100% 破坏
        if (isSelfDropping(level, pos, state, blockId)) {
            List<ItemStack> singleDrops = rollStandardDrops(level, pos, state);
            return new MiningOutcome(MiningOutcome.ActionType.ENRICHED_ORE, singleDrops, true, 1, blockId);
        }

        boolean enrich = ServerConfig.MINER_ENABLE_ORE_ENRICHMENT.get();
        int minOverride = override != null ? override.enrichmentMin() : 0;
        int maxOverride = override != null ? override.enrichmentMax() : 0;
        int multiplier = enrich ? profile.sampleEnrichment(random.nextDouble(), minOverride, maxOverride) : 1;

        List<ItemStack> drops = rollMultipliedDrops(level, pos, state, multiplier);
        boolean shouldBreak = random.nextDouble() < profile.oreBreakChance();
        return new MiningOutcome(MiningOutcome.ActionType.ENRICHED_ORE, drops, shouldBreak, multiplier, blockId);
    }

    private MiningOutcome mineStratumBlock(
            ServerLevel level,
            BlockPos pos,
            BlockState state,
            MiningStratum stratum,
            DimensionMiningPool pool,
            MiningProfile profile) {
        RandomSource random = level.getRandom();
        double breakChance = MathUtils.clamp(stratum.breakChance() * profile.breakChanceMultiplier(), 0.0D, 1.0D);
        boolean shouldBreak = random.nextDouble() < breakChance;

        if (random.nextDouble() < stratum.oreChance()) {
            Holder<Biome> biomeHolder = level.getBiome(pos);
            ResourceLocation biomeId =
                    biomeHolder.unwrapKey().map(ResourceKey::location).orElse(null);
            double biomeMultiplier = ServerConfig.MINER_LOCAL_BIOME_MULTIPLIER.get();
            MiningPoolEntry picked = pool.sampleOre(
                    random, stratum, pos.getY(), biomeId, biomeMultiplier, manager.entryFilterAt(level, pos));
            if (picked != null) {
                List<ItemStack> oreDrops = rollSampledOreDrops(level, pos, picked);
                if (!oreDrops.isEmpty()) {
                    return new MiningOutcome(
                            MiningOutcome.ActionType.SEMI_VOID_ORE, oreDrops, shouldBreak, 1, picked.blockId());
                }
            }
        }

        List<ItemStack> selfDrops = rollStandardDrops(level, pos, state);
        return new MiningOutcome(MiningOutcome.ActionType.SEMI_VOID_SELF, selfDrops, shouldBreak, 1, null);
    }

    private List<ItemStack> rollSampledOreDrops(ServerLevel level, BlockPos pos, MiningPoolEntry entry) {
        Item overrideItem = resolveOverrideItem(entry.overrideLootItem());
        if (overrideItem != null) {
            return List.of(new ItemStack(overrideItem, 1));
        }
        Block block = ForgeRegistries.BLOCKS.getValue(entry.blockId());
        if (block == null || block == Blocks.AIR) {
            return List.of();
        }
        return rollStandardDrops(level, pos, block.defaultBlockState());
    }

    private boolean isSelfDropping(
            ServerLevel level, BlockPos pos, BlockState state, @Nullable ResourceLocation blockId) {
        if (blockId == null) {
            return false;
        }
        return selfDropCache.computeIfAbsent(blockId, id -> {
            Item selfItem = state.getBlock().asItem();
            if (selfItem == Items.AIR) {
                return false;
            }
            List<ItemStack> probe = rollStandardDrops(level, pos, state);
            for (ItemStack drop : probe) {
                if (drop.is(selfItem)) {
                    return true;
                }
            }
            return false;
        });
    }

    private static boolean isPassThrough(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.isAir()) {
            return true;
        }
        if (!state.getFluidState().isEmpty()
                && state.getCollisionShape(level, pos).isEmpty()) {
            return true;
        }
        return state.canBeReplaced() && state.getCollisionShape(level, pos).isEmpty();
    }

    private static boolean isUnbreakable(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.is(MiningStratum.UNBREAKABLE)) {
            return true;
        }
        if (state.hasBlockEntity()) {
            return true;
        }
        return state.getDestroySpeed(level, pos) < 0.0F;
    }

    private static boolean isOre(BlockState state, @Nullable MiningPoolRule.OverrideSpec override) {
        return MiningStratum.isOreBlock(state) || override != null;
    }

    @Nullable
    private static Item resolveOverrideItem(@Nullable ResourceLocation itemId) {
        if (itemId == null) {
            return null;
        }
        Item item = ForgeRegistries.ITEMS.getValue(itemId);
        return item == null || item == Items.AIR ? null : item;
    }

    private static List<ItemStack> rollMultipliedDrops(
            ServerLevel level, BlockPos pos, BlockState state, int multiplier) {
        if (multiplier <= 1) {
            return rollStandardDrops(level, pos, state);
        }
        List<ItemStack> merged = new ArrayList<>();
        int sampleRolls = Math.min(multiplier, MAX_ENRICHMENT_ROLL_SAMPLES);
        int baseScale = multiplier / sampleRolls;
        int remainder = multiplier % sampleRolls;
        for (int i = 0; i < sampleRolls; i++) {
            int weight = baseScale + (i < remainder ? 1 : 0);
            List<ItemStack> roll = rollStandardDrops(level, pos, state);
            for (ItemStack stack : roll) {
                if (stack.isEmpty()) {
                    continue;
                }
                int total = MathUtils.saturateInt((long) stack.getCount() * weight);
                addMergedStacks(merged, stack, total);
            }
        }
        return merged;
    }

    private static List<ItemStack> rollStandardDrops(ServerLevel level, BlockPos pos, BlockState state) {
        LootParams.Builder params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                .withParameter(LootContextParams.TOOL, new ItemStack(Items.NETHERITE_PICKAXE));
        List<ItemStack> drops = state.getDrops(params);
        if (!drops.isEmpty()) {
            return drops;
        }
        Item fallback = state.getBlock().asItem();
        return fallback != Items.AIR ? List.of(new ItemStack(fallback)) : List.of();
    }

    private static List<ItemStack> splitIntoStacks(Item item, int totalCount) {
        List<ItemStack> list = new ArrayList<>();
        addMergedStacks(list, new ItemStack(item), totalCount);
        return list;
    }

    private static void addMergedStacks(List<ItemStack> target, ItemStack template, int count) {
        int remaining = count;
        int maxStack = Math.max(1, template.getMaxStackSize());
        for (ItemStack existing : target) {
            if (remaining <= 0) {
                return;
            }
            if (ItemStack.isSameItemSameTags(existing, template) && existing.getCount() < maxStack) {
                int add = Math.min(remaining, maxStack - existing.getCount());
                existing.grow(add);
                remaining -= add;
            }
        }
        while (remaining > 0) {
            int take = Math.min(remaining, maxStack);
            target.add(template.copyWithCount(take));
            remaining -= take;
        }
    }
}
