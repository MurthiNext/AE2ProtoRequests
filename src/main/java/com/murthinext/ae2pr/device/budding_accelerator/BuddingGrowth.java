package com.murthinext.ae2pr.device.budding_accelerator;

import com.murthinext.ae2pr.core.config.ExtraConfig;
import com.murthinext.ae2pr.core.registry.BuddingTable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import org.jetbrains.annotations.Nullable;

/**
 * 母岩催生器的生长逻辑：已知家族逐面直接升级，未知母岩先催生再观察。
 */
final class BuddingGrowth {

    private static final Direction[] DIRECTIONS = Direction.values();

    private BuddingGrowth() {}

    // 加速器六面的母岩各自独立判定，母岩的六个面也各自独立判定
    static void accelerate(ServerLevel level, BlockPos acceleratorPos, RandomSource random) {
        for (Direction direction : DIRECTIONS) {
            BlockPos buddingPos = acceleratorPos.relative(direction);
            if (!level.isLoaded(buddingPos)) {
                continue;
            }
            BlockState buddingState = level.getBlockState(buddingPos);
            BuddingTable.Clusters clusters = BuddingTable.clusters(buddingState.getBlock());
            if (clusters == null) {
                clusters = LearnedBudding.clusters(buddingState.getBlock());
            }
            if (clusters != null) {
                for (Direction face : DIRECTIONS) {
                    advance(level, buddingPos, face, clusters, random);
                }
            } else if (LearnedBudding.isBudding(buddingState)) {
                probe(level, buddingPos, buddingState, random);
            }
        }
    }

    // 未登记晶簇链的母岩：按 AE2 催生器的方式驱动一次随机刻，同时观察生长结果补全链条
    private static void probe(ServerLevel level, BlockPos buddingPos, BlockState buddingState, RandomSource random) {
        BlockState[] before = new BlockState[DIRECTIONS.length];
        for (int index = 0; index < DIRECTIONS.length; index++) {
            before[index] = level.getBlockState(buddingPos.relative(DIRECTIONS[index]));
        }
        buddingState.randomTick(level, buddingPos, random);
        for (int index = 0; index < DIRECTIONS.length; index++) {
            Direction face = DIRECTIONS[index];
            BlockPos targetPos = buddingPos.relative(face);
            BlockState after = level.getBlockState(targetPos);
            // 晶簇不是完整方块，完整方块的变化来自邻块更新而不是生长
            if (after == before[index] || after.isCollisionShapeFullBlock(level, targetPos)) {
                continue;
            }
            LearnedBudding.observe(buddingState.getBlock(), before[index], after, face);
        }
        // 非无瑕母岩可能因这次生长降级，链条随材质继承
        BlockState current = level.getBlockState(buddingPos);
        if (current.getBlock() != buddingState.getBlock() && LearnedBudding.isBudding(current)) {
            LearnedBudding.inherit(buddingState.getBlock(), current.getBlock());
        }
    }

    private static void advance(
            ServerLevel level,
            BlockPos buddingPos,
            Direction face,
            BuddingTable.Clusters clusters,
            RandomSource random) {
        BlockPos targetPos = buddingPos.relative(face);
        BlockState targetState = level.getBlockState(targetPos);
        Block next;
        if (canGrowInto(targetState)) {
            next = clusters.small();
        } else {
            next = upgraded(targetState, face, clusters);
            if (next == null) {
                return;
            }
        }
        if (random.nextInt(ExtraConfig.BUDDING_ACCELERATOR_CHANCE_DENOMINATOR) != 0) {
            return;
        }
        level.setBlockAndUpdate(targetPos, place(next, face, targetState));
    }

    // 只有朝向本母岩的那一面上的晶簇才能继续长大
    @Nullable
    private static Block upgraded(BlockState targetState, Direction face, BuddingTable.Clusters clusters) {
        if (!targetState.hasProperty(BlockStateProperties.FACING)
                || targetState.getValue(BlockStateProperties.FACING) != face) {
            return null;
        }
        Block block = targetState.getBlock();
        if (block == clusters.small()) {
            return clusters.medium();
        }
        if (block == clusters.medium()) {
            return clusters.large();
        }
        if (block == clusters.large()) {
            return clusters.cluster();
        }
        return null;
    }

    private static BlockState place(Block block, Direction face, BlockState targetState) {
        BlockState placed = block.defaultBlockState();
        if (placed.hasProperty(BlockStateProperties.FACING)) {
            placed = placed.setValue(BlockStateProperties.FACING, face);
        }
        if (placed.hasProperty(BlockStateProperties.WATERLOGGED)) {
            placed = placed.setValue(
                    BlockStateProperties.WATERLOGGED,
                    targetState.getFluidState().getType() == Fluids.WATER);
        }
        return placed;
    }

    private static boolean canGrowInto(BlockState state) {
        return state.isAir() || state.is(Blocks.WATER) && state.getFluidState().getAmount() == 8;
    }
}
