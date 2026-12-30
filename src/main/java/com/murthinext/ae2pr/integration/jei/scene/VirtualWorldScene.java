package com.murthinext.ae2pr.integration.jei.scene;

import com.murthinext.ae2pr.api.client.scene.SnapshotBlockAccess;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.phys.AABB;

public final class VirtualWorldScene extends SnapshotBlockAccess implements VirtualWorld {

    private final Map<BlockPos, BlockState> blocks;
    private final List<BlockPos> positions;
    private final AABB bounds;

    public VirtualWorldScene(Map<BlockPos, BlockState> blocks, AABB bounds, LevelLightEngine lightEngine) {
        super((int) bounds.minY, (int) bounds.getYsize(), hasFluidBlocks(blocks), null, lightEngine, null, true);
        this.blocks = Map.copyOf(blocks);
        this.positions = List.copyOf(this.blocks.keySet());
        this.bounds = bounds;
    }

    private static boolean hasFluidBlocks(Map<BlockPos, BlockState> blocks) {
        for (BlockState state : blocks.values()) {
            if (!state.getFluidState().isEmpty()) {
                return true;
            }
        }
        return false;
    }

    @Override
    public AABB bounds() {
        return bounds;
    }

    @Override
    public List<BlockPos> positions() {
        return positions;
    }

    @Override
    public BlockState getBlockState(int x, int y, int z) {
        return blocks.getOrDefault(new BlockPos(x, y, z), AIR);
    }

    @Override
    public float getShade(Direction direction, boolean shade) {
        return 1.0F;
    }
}
