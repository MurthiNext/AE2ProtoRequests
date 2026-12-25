package com.murthinext.ae2pr.api.client.ctm;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.model.data.ModelProperty;

// 连接纹理使用的模型数据属性
@OnlyIn(Dist.CLIENT)
final class CTMModelProperties {

    static final ModelProperty<BlockAndTintGetter> LEVEL = new ModelProperty<>();
    static final ModelProperty<BlockPos> POS = new ModelProperty<>();
    static final ModelProperty<ModelData> PARENT = new ModelProperty<>();
    static final ModelProperty<MaskCache> MASK_CACHE = new ModelProperty<>();

    static final class MaskCache {
        static final int UNCOMPUTED = -1;
        int mask = UNCOMPUTED;
    }

    private CTMModelProperties() {}
}
