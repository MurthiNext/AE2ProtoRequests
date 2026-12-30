package com.murthinext.ae2pr.item.laser_pointer;

record LaserPointerSpec(
        double maxPower,
        double chargeRate,
        double drainPerTick,
        double maxRange,
        int blindnessTicks,
        int nauseaTicks,
        float damagePerSecond,
        int glowColor,
        int coreColor,
        float coreHalfWidth,
        float glowHalfWidth,
        float dotRadius) {

    static final LaserPointerSpec NORMAL = new LaserPointerSpec(
            200_000.0D, 1_600.0D, 20.0D, 32.0D, 15 * 20, 45 * 20, 4.0F, 0x3BC3D9, 0xE6FFFF, 0.011F, 0.028F, 0.065F);

    static final LaserPointerSpec HIGH_ENERGY = new LaserPointerSpec(
            800_000.0D, 6_400.0D, 80.0D, 64.0D, 45 * 20, 120 * 20, 10.0F, 0xFF42B8, 0xFFE8FA, 0.016F, 0.042F, 0.095F);
}
