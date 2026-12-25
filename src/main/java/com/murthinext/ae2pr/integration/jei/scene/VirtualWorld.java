package com.murthinext.ae2pr.integration.jei.scene;

import com.murthinext.ae2pr.client.render.scene.SceneBlockAccess;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public interface VirtualWorld extends SceneBlockAccess {

    AABB bounds();

    List<BlockPos> positions();

    default boolean isVisible(BlockPos pos) {
        return true;
    }

    default long revision() {
        return 0L;
    }

    @Override
    default int visibleBlockCount() {
        return positions().size();
    }

    @Override
    default void forEachVisibleBlock(BlockVisitor visitor) {
        for (BlockPos pos : positions()) {
            if (!isVisible(pos)) {
                continue;
            }
            if (!visitor.visit(pos.getX(), pos.getY(), pos.getZ(), getBlockState(pos))) {
                return;
            }
        }
    }

    @Override
    default BlockState getBlockState(int x, int y, int z) {
        return getBlockState(new BlockPos(x, y, z));
    }

    default SceneBlockAccess createRenderSnapshot() {
        return this;
    }
}
