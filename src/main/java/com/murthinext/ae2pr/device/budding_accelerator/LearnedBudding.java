package com.murthinext.ae2pr.device.budding_accelerator;

import com.murthinext.ae2pr.api.Log;
import com.murthinext.ae2pr.core.registry.BuddingTable;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import org.jetbrains.annotations.Nullable;

/**
 * 未知母岩识别与生长链学习缓存：内置表未收录的母岩靠观察自身生长补全四级晶簇链。
 */
final class LearnedBudding {

    private static final TagKey<Block> FORGE_BUDDING = blockTag("forge", "budding");
    private static final TagKey<Block> COMMON_BUDDING = blockTag("c", "budding_blocks");
    private static final TagKey<Item> FORGE_BUDDING_ITEM = itemTag("forge", "budding");
    private static final TagKey<Item> COMMON_BUDDING_ITEM = itemTag("c", "budding_blocks");

    private static final Map<Block, LearnedChain> LEARNED = new HashMap<>();

    private LearnedBudding() {}

    @Nullable
    static BuddingTable.Clusters clusters(Block budding) {
        LearnedChain learned = LEARNED.get(budding);
        return learned != null ? learned.clusters() : null;
    }

    static boolean isBudding(BlockState state) {
        Block block = state.getBlock();
        if (BuddingTable.clusters(block) != null || LEARNED.containsKey(block)) {
            return true;
        }
        if (state.is(FORGE_BUDDING) || state.is(COMMON_BUDDING)) {
            return true;
        }
        Item item = block.asItem();
        if (item == Items.AIR) {
            return false;
        }
        Holder<Item> holder = item.builtInRegistryHolder();
        return holder.is(FORGE_BUDDING_ITEM) || holder.is(COMMON_BUDDING_ITEM);
    }

    static void observe(Block budding, BlockState from, BlockState to, Direction face) {
        if (!to.hasProperty(BlockStateProperties.FACING) || to.getValue(BlockStateProperties.FACING) != face) {
            return;
        }
        if (from.getBlock() == to.getBlock()) {
            return;
        }
        if (from.isAir() || from.getFluidState().getType() == Fluids.WATER) {
            record(budding, null, to.getBlock());
            return;
        }
        if (!from.hasProperty(BlockStateProperties.FACING) || from.getValue(BlockStateProperties.FACING) != face) {
            return;
        }
        record(budding, from.getBlock(), to.getBlock());
    }

    static void inherit(Block from, Block to) {
        LearnedChain chain = LEARNED.get(from);
        if (chain != null) {
            LEARNED.putIfAbsent(to, chain);
        }
    }

    private static void record(Block budding, @Nullable Block from, Block to) {
        LearnedChain chain = LEARNED.computeIfAbsent(budding, key -> new LearnedChain());
        BuddingTable.Clusters learned = chain.record(from, to);
        if (learned == null) {
            return;
        }
        Log.LOGGER.info(
                "[BuddingAccelerator] learned {} -> {} -> {} -> {} for {}",
                id(learned.small()),
                id(learned.medium()),
                id(learned.large()),
                id(learned.cluster()),
                id(budding));
    }

    private static ResourceLocation id(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block);
    }

    private static TagKey<Block> blockTag(String namespace, String path) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(namespace, path));
    }

    private static TagKey<Item> itemTag(String namespace, String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(namespace, path));
    }

    // 四条边齐全后固化
    private static final class LearnedChain {

        @Nullable
        private Block small;

        private final Map<Block, Block> next = new HashMap<>();

        @Nullable
        private BuddingTable.Clusters clusters;

        @Nullable
        private BuddingTable.Clusters record(@Nullable Block from, Block to) {
            if (from == null) {
                if (small == null) {
                    small = to;
                }
            } else {
                next.putIfAbsent(from, to);
            }
            if (clusters != null) {
                return null;
            }
            clusters = resolve();
            return clusters;
        }

        @Nullable
        private BuddingTable.Clusters clusters() {
            return clusters;
        }

        @Nullable
        private BuddingTable.Clusters resolve() {
            if (small == null) {
                return null;
            }
            Block medium = next.get(small);
            Block large = medium != null ? next.get(medium) : null;
            Block cluster = large != null ? next.get(large) : null;
            return cluster != null ? new BuddingTable.Clusters(small, medium, large, cluster) : null;
        }
    }
}
