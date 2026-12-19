package com.murthinext.ae2pr.api.multiblock;

import java.util.Comparator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

// 结构模式中的相对方向：由控制器朝向与镜像推算实际方向
public enum RelativeDirection {
    UP,
    DOWN,
    LEFT,
    RIGHT,
    FRONT,
    BACK;

    public Direction getFacing(Direction front, Direction up, Mirror mirror) {
        return switch (this) {
            case UP -> up;
            case DOWN -> up.getOpposite();
            case LEFT -> mirror.side() ? front.getClockWise() : front.getCounterClockWise();
            case RIGHT -> mirror.side() ? front.getCounterClockWise() : front.getClockWise();
            case FRONT -> mirror.front() ? front.getOpposite() : front;
            case BACK -> mirror.front() ? front : front.getOpposite();
        };
    }

    public Direction getFacing(Direction front, Direction up, boolean flipSide, boolean flipFront) {
        return getFacing(front, up, Mirror.of(flipSide, flipFront));
    }

    public Comparator<BlockPos> getPosComparator(Direction front, Direction up, Mirror mirror) {
        Direction facing = getFacing(front, up, mirror);
        return switch (facing) {
            case UP -> Comparator.comparingInt(BlockPos::getY);
            case DOWN -> Comparator.comparingInt(pos -> -pos.getY());
            case EAST -> Comparator.comparingInt(BlockPos::getX);
            case WEST -> Comparator.comparingInt(pos -> -pos.getX());
            case SOUTH -> Comparator.comparingInt(BlockPos::getZ);
            case NORTH -> Comparator.comparingInt(pos -> -pos.getZ());
        };
    }

    public Comparator<BlockPos> getPosComparator(
            Direction front, Direction up, boolean flipSide, boolean flipFront) {
        return getPosComparator(front, up, Mirror.of(flipSide, flipFront));
    }

    int axisIndex() {
        return ordinal() / 2;
    }
}
