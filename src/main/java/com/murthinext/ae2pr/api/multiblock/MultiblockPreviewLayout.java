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

    public static BlockState stateFor(
            int x,
            int y,
            int z,
            int originX,
            int originY,
            int originZ,
            double centerX,
            double centerZ,
            StructurePredicate predicate,
            Block block,
            Direction controllerFacing,
            StructureOrientation orientation) {
        BlockState state = block.defaultBlockState();
        Direction facing = controllerFacing;
        if (x != originX || y != originY || z != originZ) {
            double dx = x + 0.5 - centerX;
            double dz = z + 0.5 - centerZ;
            facing = Math.abs(dx) > Math.abs(dz)
                    ? (dx < 0 ? Direction.WEST : Direction.EAST)
                    : (dz < 0 ? Direction.NORTH : Direction.SOUTH);
        }
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
        }
        if (state.hasProperty(BlockStateProperties.FACING)) {
            state = state.setValue(BlockStateProperties.FACING, facing);
        }
        return predicate.orient(state, orientation);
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
        return stateFor(
                pos.getX(),
                pos.getY(),
                pos.getZ(),
                originPos.getX(),
                originPos.getY(),
                originPos.getZ(),
                bounds.getCenter().x,
                bounds.getCenter().z,
                predicate,
                block,
                controllerFacing,
                orientation);
    }

    public static void applyShapes(Map<BlockPos, BlockState> states, AABB bounds, ShapeRefiner refiner) {
        View view = new View(states, bounds);
        Map<BlockPos, BlockState> updates = null;
        for (Map.Entry<BlockPos, BlockState> entry : states.entrySet()) {
            BlockState current = entry.getValue();
            BlockState refined = refiner.refine(current, view, entry.getKey());
            if (refined != current) {
                if (updates == null) {
                    updates = new HashMap<>();
                }
                updates.put(entry.getKey(), refined);
            }
        }
        if (updates != null) {
            states.putAll(updates);
        }
    }

    public static Map<BlockPos, BlockState> buildNormalizedStates(
            MultiblockPattern pattern, Direction facing, int repeatSlices, ShapeRefiner refiner) {
        StructureOrientation orientation = new StructureOrientation(facing, Direction.UP, Mirror.NONE);
        Map<StructurePredicate, List<Block>> candidates = new HashMap<>();
        List<Placement> placements = new ArrayList<>();
        int[] minMax = {
            Integer.MAX_VALUE,
            Integer.MAX_VALUE,
            Integer.MAX_VALUE,
            Integer.MIN_VALUE,
            Integer.MIN_VALUE,
            Integer.MIN_VALUE
        };
        pattern.forEachCell(BlockPos.ZERO, facing, Direction.UP, Mirror.NONE, repeatSlices, (x, y, z, symbol) -> {
            StructurePredicate predicate = pattern.predicate(symbol);
            List<Block> blocks = candidates.computeIfAbsent(predicate, MultiblockPreviewLayout::previewCandidates);
            if (blocks.isEmpty()) {
                return;
            }
            placements.add(new Placement(x, y, z, predicate, blocks.get(0)));
            if (x < minMax[0]) {
                minMax[0] = x;
            }
            if (y < minMax[1]) {
                minMax[1] = y;
            }
            if (z < minMax[2]) {
                minMax[2] = z;
            }
            if (x > minMax[3]) {
                minMax[3] = x;
            }
            if (y > minMax[4]) {
                minMax[4] = y;
            }
            if (z > minMax[5]) {
                minMax[5] = z;
            }
        });
        if (placements.isEmpty()) {
            return Map.of();
        }
        int shiftX = -minMax[0];
        int shiftY = -minMax[1];
        int shiftZ = -minMax[2];
        AABB bounds =
                new AABB(0, 0, 0, minMax[3] - minMax[0] + 1, minMax[4] - minMax[1] + 1, minMax[5] - minMax[2] + 1);
        double centerX = bounds.getCenter().x;
        double centerZ = bounds.getCenter().z;
        Map<BlockPos, BlockState> states = new LinkedHashMap<>(placements.size() * 4 / 3 + 1);
        for (Placement placement : placements) {
            int px = placement.x() + shiftX;
            int py = placement.y() + shiftY;
            int pz = placement.z() + shiftZ;
            states.put(
                    new BlockPos(px, py, pz),
                    stateFor(
                            px,
                            py,
                            pz,
                            shiftX,
                            shiftY,
                            shiftZ,
                            centerX,
                            centerZ,
                            placement.predicate(),
                            placement.block(),
                            facing,
                            orientation));
        }
        applyShapes(states, bounds, refiner);
        return states;
    }

    private record Placement(int x, int y, int z, StructurePredicate predicate, Block block) {}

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
