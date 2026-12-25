package com.murthinext.ae2pr.integration.jei.scene;

import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

public final class VirtualWorldScene implements VirtualWorld {

    private final Map<BlockPos, BlockState> blocks;
    private final List<BlockPos> positions;
    private final AABB bounds;
    private final LevelLightEngine lightEngine;
    private final boolean hasFluids;

    public VirtualWorldScene(Map<BlockPos, BlockState> blocks, AABB bounds, LevelLightEngine lightEngine) {
        this.blocks = Map.copyOf(blocks);
        this.positions = List.copyOf(this.blocks.keySet());
        this.bounds = bounds;
        this.lightEngine = lightEngine;
        boolean fluids = false;
        for (BlockState state : this.blocks.values()) {
            if (!state.getFluidState().isEmpty()) {
                fluids = true;
                break;
            }
        }
        this.hasFluids = fluids;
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
    public boolean isPreviewWorld() {
        return true;
    }

    @Override
    public boolean hasFluidBlocks() {
        return hasFluids;
    }

    @Override
    public BlockState getBlockState(BlockPos pos) {
        return blocks.getOrDefault(pos, Blocks.AIR.defaultBlockState());
    }

    @Override
    public FluidState getFluidState(BlockPos pos) {
        return getBlockState(pos).getFluidState();
    }

    @Nullable
    @Override
    public BlockEntity getBlockEntity(BlockPos pos) {
        return null;
    }

    @Override
    public int getHeight() {
        return (int) bounds.getYsize();
    }

    @Override
    public int getMinBuildHeight() {
        return (int) bounds.minY;
    }

    @Override
    public float getShade(Direction direction, boolean shade) {
        return 1.0F;
    }

    @Override
    public LevelLightEngine getLightEngine() {
        return lightEngine;
    }

    @Override
    public int getBrightness(LightLayer lightLayer, BlockPos pos) {
        return 15;
    }

    @Override
    public int getRawBrightness(BlockPos pos, int skyDarken) {
        return 15;
    }

    @Override
    public int getBlockTint(BlockPos pos, ColorResolver resolver) {
        return 0xFFFFFF;
    }
}
