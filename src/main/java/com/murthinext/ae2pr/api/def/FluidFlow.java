package com.murthinext.ae2pr.api.def;

/**
 * Forge 流体流动参数：tick 间隔、寻坡半径、每格液面下降。
 * 默认值与原版水一致。
 */
public record FluidFlow(int tickRate, int slopeFindDistance, int levelDecreasePerBlock) {

    public static final FluidFlow DEFAULT = new FluidFlow(5, 4, 1);

    public FluidFlow {
        if (tickRate <= 0) {
            throw new IllegalArgumentException("tickRate must be positive: " + tickRate);
        }
        if (slopeFindDistance < 0) {
            throw new IllegalArgumentException("slopeFindDistance must not be negative: " + slopeFindDistance);
        }
        if (levelDecreasePerBlock <= 0) {
            throw new IllegalArgumentException("levelDecreasePerBlock must be positive: " + levelDecreasePerBlock);
        }
    }
}
