package com.murthinext.ae2pr.api.client.scene;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;

// 稠密网格快照：以包围盒体积换取无哈希查找
@OnlyIn(Dist.CLIENT)
public final class DenseSnapshotBlockAccess extends SnapshotBlockAccess {

    private final BlockState[] grid;
    private final int[] xs;
    private final int[] ys;
    private final int[] zs;
    private final int start;
    private final int end;
    private final int visibleCount;
    private final int minX;
    private final int minZ;
    private final int sizeX;
    private final int sizeZ;
    private final int strideY;
    private final int strideZ;
    private final int targetY;

    public DenseSnapshotBlockAccess(
            BlockState[] grid,
            @Nullable Long2ObjectOpenHashMap<ModelData> blockEntityModelData,
            int[] xs,
            int[] ys,
            int[] zs,
            int start,
            int end,
            int visibleCount,
            int minX,
            int minY,
            int minZ,
            int sizeX,
            int sizeY,
            int sizeZ,
            int strideY,
            int strideZ,
            int targetY,
            boolean hasFluids,
            @Nullable Biome tintBiome,
            LevelLightEngine lightEngine,
            boolean previewWorld) {
        super(minY, sizeY, hasFluids, tintBiome, lightEngine, blockEntityModelData, previewWorld);
        this.grid = grid;
        this.xs = xs;
        this.ys = ys;
        this.zs = zs;
        this.start = start;
        this.end = end;
        this.visibleCount = visibleCount;
        this.minX = minX;
        this.minZ = minZ;
        this.sizeX = sizeX;
        this.sizeZ = sizeZ;
        this.strideY = strideY;
        this.strideZ = strideZ;
        this.targetY = targetY;
    }

    @Override
    public int visibleBlockCount() {
        return visibleCount;
    }

    @Override
    public void forEachVisibleBlock(BlockVisitor visitor) {
        for (int i = start; i < end; i++) {
            int x = xs[i];
            int y = ys[i];
            int z = zs[i];
            BlockState state = rawGridState(x, y, z);
            if (state != null && !visitor.visit(x, y, z, state)) {
                return;
            }
        }
    }

    @Override
    public BlockState getBlockState(int x, int y, int z) {
        if (targetY != Integer.MIN_VALUE && y != targetY) {
            return AIR;
        }
        BlockState state = rawGridState(x, y, z);
        return state == null ? AIR : state;
    }

    @Override
    public BlockState getStructureBlockState(BlockPos pos) {
        BlockState state = rawGridState(pos.getX(), pos.getY(), pos.getZ());
        return state == null ? AIR : state;
    }

    @Override
    public boolean isLayerSliced() {
        return targetY != Integer.MIN_VALUE;
    }

    @Nullable
    private BlockState rawGridState(int x, int y, int z) {
        int lx = x - minX;
        int ly = y - getMinBuildHeight();
        int lz = z - minZ;
        if (lx < 0 || ly < 0 || lz < 0 || lx >= sizeX || ly >= getHeight() || lz >= sizeZ) {
            return null;
        }
        return grid[ly * strideY + lz * strideZ + lx];
    }
}
