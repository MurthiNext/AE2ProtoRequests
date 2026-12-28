package com.murthinext.ae2pr.client.render.scene;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.model.data.ModelData;

@OnlyIn(Dist.CLIENT)
public interface SceneBlockAccess extends BlockAndTintGetter {

    @FunctionalInterface
    interface BlockVisitor {
        boolean visit(int x, int y, int z, BlockState state);
    }

    int visibleBlockCount();

    void forEachVisibleBlock(BlockVisitor visitor);

    BlockState getBlockState(int x, int y, int z);

    // 忽略分层裁剪的完整结构方块状态，供预览态成型外观查询使用
    default BlockState getStructureBlockState(BlockPos pos) {
        return getBlockState(pos);
    }

    default boolean isPreviewWorld() {
        return false;
    }

    default boolean isLayerSliced() {
        return false;
    }

    default boolean hasFluidBlocks() {
        return false;
    }

    default boolean hasBlockEntities() {
        return false;
    }

    default ModelData blockEntityModelData(int x, int y, int z) {
        return ModelData.EMPTY;
    }
}
