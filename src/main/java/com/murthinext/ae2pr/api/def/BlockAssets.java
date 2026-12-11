package com.murthinext.ae2pr.api.def;

import java.util.List;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

/**
 * 方块注册时携带的 datagen 元数据。模型与资产路径仍由实际资源文件决定。
 */
public record BlockAssets(
        BlockModel model,
        @Nullable String modelPath,
        ItemModel itemModel,
        @Nullable String itemParent,
        ToolTier toolTier,
        LootSpec loot,
        List<TagKey<Block>> tags,
        boolean automaticToolTags,
        boolean uvLock) {

    public BlockAssets {
        tags = List.copyOf(tags);
    }
}
