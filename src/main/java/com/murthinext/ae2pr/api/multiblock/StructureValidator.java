package com.murthinext.ae2pr.api.multiblock;

import com.murthinext.ae2pr.api.machine.multiblock.port.MachinePart;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jetbrains.annotations.Nullable;

// 控制器侧的结构验证器：比较方块类型、朝向属性与方块实体引用，不比较连接纹理等形状状态
public final class StructureValidator {

    private final MultiblockPattern pattern;
    private final Map<BlockPos, Snapshot> blocks = new HashMap<>();
    private final Map<BlockPos, BlockEntity> blockEntities = new HashMap<>();
    private boolean hasExternalParts;

    @Nullable
    private StructureResult lastFormed;

    @Nullable
    private BlockPos lastControllerPos;

    @Nullable
    private Direction lastFront;

    @Nullable
    private Direction lastUp;

    // 成型时的方块快照：类型 + 朝向，忽略成型换装会改动的其它属性
    private record Snapshot(
            Block block,
            @Nullable Direction facing,
            @Nullable Direction.Axis axis) {

        private static Snapshot of(BlockState state) {
            Direction facing = state.hasProperty(BlockStateProperties.FACING)
                    ? state.getValue(BlockStateProperties.FACING)
                    : state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                            ? state.getValue(BlockStateProperties.HORIZONTAL_FACING)
                            : null;
            Direction.Axis axis = state.hasProperty(BlockStateProperties.AXIS)
                    ? state.getValue(BlockStateProperties.AXIS)
                    : state.hasProperty(BlockStateProperties.HORIZONTAL_AXIS)
                            ? state.getValue(BlockStateProperties.HORIZONTAL_AXIS)
                            : null;
            return new Snapshot(state.getBlock(), facing, axis);
        }

        private boolean matches(BlockState state) {
            if (block != state.getBlock()) {
                return false;
            }
            if (facing != null) {
                Direction currentFacing = state.hasProperty(BlockStateProperties.FACING)
                        ? state.getValue(BlockStateProperties.FACING)
                        : state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                                ? state.getValue(BlockStateProperties.HORIZONTAL_FACING)
                                : null;
                if (facing != currentFacing) {
                    return false;
                }
            }
            if (axis != null) {
                Direction.Axis currentAxis = state.hasProperty(BlockStateProperties.AXIS)
                        ? state.getValue(BlockStateProperties.AXIS)
                        : state.hasProperty(BlockStateProperties.HORIZONTAL_AXIS)
                                ? state.getValue(BlockStateProperties.HORIZONTAL_AXIS)
                                : null;
                return axis == currentAxis;
            }
            return true;
        }
    }

    public StructureValidator(MultiblockPattern pattern) {
        this.pattern = pattern;
    }

    // 验证结构；{@link StructureResult#fromCache()} 为 true 时无需刷新外观与部件引用
    public StructureResult validate(
            Level level, BlockPos controllerPos, Direction front, Direction up, int maxRepeatSlices) {
        if (lastFormed != null
                && controllerPos.equals(lastControllerPos)
                && front == lastFront
                && up == lastUp
                && lastFormed.repeatSlices() <= maxRepeatSlices
                && verified(level)) {
            return lastFormed.asCached();
        }
        StructureResult result = pattern.match(level, controllerPos, front, up, maxRepeatSlices);
        if (result.formed()) {
            lastFormed = result;
            lastControllerPos = controllerPos.immutable();
            lastFront = front;
            lastUp = up;
            capture(level, controllerPos, front, up, result);
        } else {
            invalidate();
        }
        return result;
    }

    public void invalidate() {
        lastFormed = null;
        lastControllerPos = null;
        lastFront = null;
        lastUp = null;
        blocks.clear();
        blockEntities.clear();
        hasExternalParts = false;
    }

    private void capture(Level level, BlockPos controllerPos, Direction front, Direction up, StructureResult result) {
        blocks.clear();
        blockEntities.clear();
        hasExternalParts = false;
        for (BlockPos pos : result.cells()) {
            BlockState state = level.getBlockState(pos);
            blocks.put(pos, Snapshot.of(state));
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (blockEntity != null) {
                blockEntities.put(pos, blockEntity);
                if (!hasExternalParts
                        && !(blockEntity instanceof MachinePart)
                        && StructureHooks.matchesExternalPart(level, pos, state)) {
                    hasExternalParts = true;
                }
            }
        }
        // 管道等依赖外部邻居连接的谓词需要连带监听邻格快照
        if (pattern.hasNeighborWatched()) {
            for (BlockPos cellPos :
                    pattern.neighborWatchedCells(controllerPos, front, up, result.mirror(), result.repeatSlices())) {
                for (Direction dir : Direction.values()) {
                    BlockPos neighbor = cellPos.relative(dir);
                    blocks.computeIfAbsent(neighbor, key -> Snapshot.of(level.getBlockState(key)));
                }
            }
        }
    }

    private boolean verified(Level level) {
        if (hasExternalParts && !StructureHooks.externalPartsEnabled()) {
            return false;
        }
        for (Map.Entry<BlockPos, Snapshot> entry : blocks.entrySet()) {
            if (!entry.getValue().matches(level.getBlockState(entry.getKey()))) {
                return false;
            }
        }
        for (Map.Entry<BlockPos, BlockEntity> entry : blockEntities.entrySet()) {
            if (level.getBlockEntity(entry.getKey()) != entry.getValue()) {
                return false;
            }
        }
        return true;
    }
}
