package com.murthinext.ae2pr.api.wrench;

import java.util.Collection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import org.jetbrains.annotations.Nullable;

public interface Wrenchable {

    @Nullable
    default DirectionProperty wrenchFacing() {
        return null;
    }

    default BlockState rotateWithWrench(BlockState state) {
        DirectionProperty facing = wrenchFacing();
        if (facing == null) {
            return state;
        }
        Collection<Direction> allowed = facing.getPossibleValues();
        Direction current = state.getValue(facing);
        boolean horizontalOnly = !allowed.contains(Direction.UP) && !allowed.contains(Direction.DOWN);
        Direction next = current;
        int steps = horizontalOnly ? 4 : 6;
        for (int i = 0; i < steps; i++) {
            next = horizontalOnly ? next.getClockWise() : nextSixWay(next);
            if (allowed.contains(next)) {
                return state.setValue(facing, next);
            }
        }
        return state;
    }

    private static Direction nextSixWay(Direction current) {
        return switch (current) {
            case DOWN -> Direction.UP;
            case UP -> Direction.NORTH;
            case NORTH -> Direction.SOUTH;
            case SOUTH -> Direction.WEST;
            case WEST -> Direction.EAST;
            case EAST -> Direction.DOWN;
        };
    }

    default boolean canRotateWithWrench(BlockState state) {
        return true;
    }

    default boolean canDisassembleWithWrench(BlockState state) {
        return true;
    }

    // 扳手旋转成功后的服务端回调
    default void onWrenchRotated(Level level, BlockPos pos, BlockState state) {}
}
