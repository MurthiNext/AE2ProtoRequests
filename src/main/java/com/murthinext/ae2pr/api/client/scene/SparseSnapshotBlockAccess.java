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

// 稀疏哈希快照：适合离散分布且包围盒过大的结构
@OnlyIn(Dist.CLIENT)
public final class SparseSnapshotBlockAccess extends SnapshotBlockAccess {

    private final Long2ObjectOpenHashMap<BlockState> states;
    private final int[] xs;
    private final int[] ys;
    private final int[] zs;
    private final int start;
    private final int end;
    private final int visibleCount;
    private final int targetY;

    public SparseSnapshotBlockAccess(
            Long2ObjectOpenHashMap<BlockState> states,
            @Nullable Long2ObjectOpenHashMap<ModelData> blockEntityModelData,
            int[] xs,
            int[] ys,
            int[] zs,
            int start,
            int end,
            int visibleCount,
            int minY,
            int sizeY,
            int targetY,
            boolean hasFluids,
            @Nullable Biome tintBiome,
            LevelLightEngine lightEngine,
            boolean previewWorld) {
        super(minY, sizeY, hasFluids, tintBiome, lightEngine, blockEntityModelData, previewWorld);
        this.states = states;
        this.xs = xs;
        this.ys = ys;
        this.zs = zs;
        this.start = start;
        this.end = end;
        this.visibleCount = visibleCount;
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
            BlockState state = states.get(BlockPos.asLong(x, y, z));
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
        BlockState state = states.get(BlockPos.asLong(x, y, z));
        return state == null ? AIR : state;
    }

    @Override
    public BlockState getStructureBlockState(BlockPos pos) {
        BlockState state = states.get(pos.asLong());
        return state == null ? AIR : state;
    }

    @Override
    public boolean isLayerSliced() {
        return targetY != Integer.MIN_VALUE;
    }
}
