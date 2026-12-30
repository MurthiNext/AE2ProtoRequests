package com.murthinext.ae2pr.api.client.scene;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;

// 预览场景不可变快照的公共实现
@OnlyIn(Dist.CLIENT)
public abstract class SnapshotBlockAccess implements SceneBlockAccess {

    public static final int MAX_DENSE_VOLUME = 4_194_304;
    public static final BlockState AIR = Blocks.AIR.defaultBlockState();

    private final int minY;
    private final int sizeY;
    private final boolean hasFluids;

    @Nullable
    private final Biome tintBiome;

    private final LevelLightEngine lightEngine;

    @Nullable
    private final Long2ObjectOpenHashMap<ModelData> blockEntityModelData;

    private final boolean previewWorld;

    protected SnapshotBlockAccess(
            int minY,
            int sizeY,
            boolean hasFluids,
            @Nullable Biome tintBiome,
            LevelLightEngine lightEngine,
            @Nullable Long2ObjectOpenHashMap<ModelData> blockEntityModelData,
            boolean previewWorld) {
        this.minY = minY;
        this.sizeY = sizeY;
        this.hasFluids = hasFluids;
        this.tintBiome = tintBiome;
        this.lightEngine = lightEngine;
        this.blockEntityModelData = blockEntityModelData;
        this.previewWorld = previewWorld;
    }

    @Override
    public final BlockState getBlockState(BlockPos pos) {
        return getBlockState(pos.getX(), pos.getY(), pos.getZ());
    }

    @Override
    public final FluidState getFluidState(BlockPos pos) {
        return getBlockState(pos).getFluidState();
    }

    @Nullable
    @Override
    public final BlockEntity getBlockEntity(BlockPos pos) {
        return null;
    }

    @Override
    public final int getHeight() {
        return sizeY;
    }

    @Override
    public final int getMinBuildHeight() {
        return minY;
    }

    @Override
    public float getShade(Direction direction, boolean shade) {
        return shadeFor(direction, shade);
    }

    public static float shadeFor(Direction direction, boolean shade) {
        if (!shade) {
            return 1.0F;
        }
        return switch (direction) {
            case DOWN -> 0.5F;
            case UP -> 1.0F;
            case NORTH, SOUTH -> 0.8F;
            case WEST, EAST -> 0.6F;
        };
    }

    @Override
    public final LevelLightEngine getLightEngine() {
        return lightEngine;
    }

    @Override
    public final int getBrightness(LightLayer lightLayer, BlockPos pos) {
        return 15;
    }

    @Override
    public final int getRawBrightness(BlockPos pos, int skyDarken) {
        return 15;
    }

    @Override
    public final int getBlockTint(BlockPos pos, ColorResolver resolver) {
        return tintBiome == null ? 0xFFFFFF : resolver.getColor(tintBiome, pos.getX(), pos.getZ());
    }

    @Override
    public final boolean isPreviewWorld() {
        return previewWorld;
    }

    @Override
    public final boolean hasFluidBlocks() {
        return hasFluids;
    }

    @Override
    public final boolean hasBlockEntities() {
        return blockEntityModelData != null;
    }

    @Override
    public final ModelData blockEntityModelData(int x, int y, int z) {
        if (blockEntityModelData == null) {
            return ModelData.EMPTY;
        }
        ModelData data = blockEntityModelData.get(BlockPos.asLong(x, y, z));
        return data == null ? ModelData.EMPTY : data;
    }
}
