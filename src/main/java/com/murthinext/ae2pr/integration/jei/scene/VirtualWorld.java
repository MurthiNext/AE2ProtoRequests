package com.murthinext.ae2pr.integration.jei.scene;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.phys.AABB;

public interface VirtualWorld extends BlockAndTintGetter {

    AABB bounds();

    List<BlockPos> positions();

    default boolean isVisible(BlockPos pos) {
        return true;
    }
}
