package com.murthinext.ae2pr.api.multiblock;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

// 按结构模板展开默认预览方块的共享工具
public final class MultiblockPreviewLayout {

    @FunctionalInterface
    public interface ShapeRefiner {
        BlockState refine(BlockState state, BlockGetter level, BlockPos pos);
    }

    private MultiblockPreviewLayout() {}

    public static List<Block> previewCandidates(StructurePredicate predicate) {
        return predicate.previewBlocks().stream()
                .filter(block -> !block.defaultBlockState().isAir())
                .toList();
    }

    public static AABB computeBounds(Collection<BlockPos> positions) {
        if (positions.isEmpty()) {
            return new AABB(BlockPos.ZERO);
        }
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (BlockPos pos : positions) {
            minX = Math.min(minX, pos.getX());
            minY = Math.min(minY, pos.getY());
            minZ = Math.min(minZ, pos.getZ());
            maxX = Math.max(maxX, pos.getX());
            maxY = Math.max(maxY, pos.getY());
            maxZ = Math.max(maxZ, pos.getZ());
        }
        return new AABB(minX, minY, minZ, maxX + 1, maxY + 1, maxZ + 1);
    }

    // 先按几何给出自然朝向，再让谓词的朝向要求覆盖成可成型姿态
    public static BlockState stateFor(
            BlockPos pos,
            BlockPos originPos,
            AABB bounds,
            StructurePredicate predicate,
            Block block,
            Direction controllerFacing,
            StructureOrientation orientation) {
        BlockState state = block.defaultBlockState();
        Direction facing = controllerFacing;
        if (!pos.equals(originPos)) {
            double x = pos.getX() + 0.5 - bounds.getCenter().x;
            double z = pos.getZ() + 0.5 - bounds.getCenter().z;
            facing = Math.abs(x) > Math.abs(z)
                    ? (x < 0 ? Direction.WEST : Direction.EAST)
                    : (z < 0 ? Direction.NORTH : Direction.SOUTH);
        }
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
        }
        if (state.hasProperty(BlockStateProperties.FACING)) {
            state = state.setValue(BlockStateProperties.FACING, facing);
        }
        return predicate.orient(state, orientation);
    }

    public static void applyShapes(Map<BlockPos, BlockState> states, AABB bounds, ShapeRefiner refiner) {
        View view = new View(states, bounds);
        List<BlockPos> positions = new ArrayList<>(states.keySet());
        for (BlockPos pos : positions) {
            states.put(pos, refiner.refine(states.get(pos), view, pos));
        }
    }

    public static Map<BlockPos, BlockState> buildNormalizedStates(
            MultiblockPattern pattern, Direction facing, int repeatSlices, ShapeRefiner refiner) {
        StructureOrientation orientation = new StructureOrientation(facing, Direction.UP, Mirror.NONE);
        Map<StructurePredicate, List<Block>> candidates = new HashMap<>();
        List<MultiblockPattern.PatternCell> rawCells =
                pattern.patternCells(BlockPos.ZERO, facing, Direction.UP, Mirror.NONE, repeatSlices);
        List<Placement> placements = new ArrayList<>(rawCells.size());
        List<BlockPos> positions = new ArrayList<>(rawCells.size());
        for (MultiblockPattern.PatternCell cell : rawCells) {
            StructurePredicate predicate = pattern.predicate(cell.symbol());
            List<Block> blocks = candidates.computeIfAbsent(predicate, MultiblockPreviewLayout::previewCandidates);
            if (blocks.isEmpty()) {
                continue;
            }
            placements.add(new Placement(cell.pos(), predicate, blocks.get(0)));
            positions.add(cell.pos());
        }
        if (placements.isEmpty()) {
            return Map.of();
        }
        AABB rawBounds = computeBounds(positions);
        int shiftX = (int) -rawBounds.minX;
        int shiftY = (int) -rawBounds.minY;
        int shiftZ = (int) -rawBounds.minZ;
        BlockPos originPos = new BlockPos(shiftX, shiftY, shiftZ);
        AABB bounds = rawBounds.move(shiftX, shiftY, shiftZ);
        Map<BlockPos, BlockState> states = new LinkedHashMap<>(placements.size());
        for (Placement placement : placements) {
            BlockPos pos = placement.pos().offset(shiftX, shiftY, shiftZ);
            states.put(
                    pos,
                    stateFor(pos, originPos, bounds, placement.predicate(), placement.block(), facing, orientation));
        }
        applyShapes(states, bounds, refiner);
        return states;
    }

    private record Placement(BlockPos pos, StructurePredicate predicate, Block block) {}

    // 忽略分层可见性的完整方块视图，供连接形状推导读取邻居
    private static final class View implements BlockGetter {

        private final Map<BlockPos, BlockState> states;
        private final AABB bounds;

        private View(Map<BlockPos, BlockState> states, AABB bounds) {
            this.states = states;
            this.bounds = bounds;
        }

        @Override
        public BlockState getBlockState(BlockPos pos) {
            BlockState state = states.get(pos);
            return state == null ? Blocks.AIR.defaultBlockState() : state;
        }

        @Override
        public FluidState getFluidState(BlockPos pos) {
            return getBlockState(pos).getFluidState();
        }

        @Nullable
        @Override
        public BlockEntity getBlockEntity(BlockPos pos) {
            return null;
        }

        @Override
        public int getHeight() {
            return (int) bounds.getYsize();
        }

        @Override
        public int getMinBuildHeight() {
            return (int) bounds.minY;
        }
    }
}
