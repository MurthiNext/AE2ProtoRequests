package com.murthinext.ae2pr.api.material;

import net.minecraft.world.level.material.MapColor;

public record BlockSpec(MapColor mapColor, int lightLevel) {

    public static BlockSpec fluid(MapColor mapColor, int lightLevel) {
        return new BlockSpec(mapColor, lightLevel);
    }
}
