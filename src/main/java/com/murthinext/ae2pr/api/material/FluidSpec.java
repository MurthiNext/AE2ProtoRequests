package com.murthinext.ae2pr.api.material;

import com.murthinext.ae2pr.api.def.FluidFlow;

public record FluidSpec(
        String id, boolean lavaLike, int lightLevel, int density, int viscosity, int temperature, FluidFlow flow) {

    public FluidSpec(String id, boolean lavaLike, int lightLevel, int density, int viscosity, int temperature) {
        this(id, lavaLike, lightLevel, density, viscosity, temperature, FluidFlow.DEFAULT);
    }

    public static FluidSpec water(String id, int lightLevel, int density, int viscosity, int temperature) {
        return new FluidSpec(id, false, lightLevel, density, viscosity, temperature);
    }

    public static FluidSpec lava(String id, int lightLevel, int density, int viscosity, int temperature) {
        return new FluidSpec(id, true, lightLevel, density, viscosity, temperature);
    }

    public FluidSpec flow(int tickRate, int slopeFindDistance, int levelDecreasePerBlock) {
        return new FluidSpec(
                id,
                lavaLike,
                lightLevel,
                density,
                viscosity,
                temperature,
                new FluidFlow(tickRate, slopeFindDistance, levelDecreasePerBlock));
    }
}
