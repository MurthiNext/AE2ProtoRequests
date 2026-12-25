package com.murthinext.ae2pr.api.client.ctm;

import java.util.List;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;

// 连接纹理的模型包装：注入方块位置，并按绑定规则重写 UV
@OnlyIn(Dist.CLIENT)
public class CTMBakedModel extends BakedModelWrapper<BakedModel> {

    private final CTMBinding binding;

    public CTMBakedModel(BakedModel originalModel, CTMBinding binding) {
        super(originalModel);
        this.binding = binding;
    }

    public BakedModel wrappedModel() {
        return originalModel;
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData modelData) {
        ModelData parent = super.getModelData(level, pos, state, modelData);
        return ModelData.builder()
                .with(CTMModelProperties.LEVEL, level)
                .with(CTMModelProperties.POS, pos)
                .with(CTMModelProperties.PARENT, parent)
                .with(CTMModelProperties.MASK_CACHE, new CTMModelProperties.MaskCache())
                .build();
    }

    @Override
    public List<BakedQuad> getQuads(
            @Nullable BlockState state,
            @Nullable Direction side,
            RandomSource rand,
            ModelData data,
            @Nullable RenderType renderType) {
        ModelData parent = data.has(CTMModelProperties.PARENT) ? data.get(CTMModelProperties.PARENT) : data;
        List<BakedQuad> quads = super.getQuads(state, side, rand, parent, renderType);
        if (state == null || quads.isEmpty()) {
            return quads;
        }

        // 多方块成型换装：先把基础面贴图整组换掉，再参与连接
        CTMBinding.Retarget retarget = binding.retarget(state);
        if (retarget != null) {
            quads = CTMMeshBuilder.retarget(quads, retarget.from(), retarget.to());
        }
        BlockAndTintGetter level = data.get(CTMModelProperties.LEVEL);
        BlockPos pos = data.get(CTMModelProperties.POS);
        if (level == null || pos == null) {
            return quads;
        }
        List<BakedQuad> appearance = binding.appearance(quads, side, level, pos);
        if (appearance != null) {
            return appearance;
        }
        if (!binding.enabled(state)) {
            return quads;
        }
        CTMModelProperties.MaskCache cache = data.get(CTMModelProperties.MASK_CACHE);
        int worldMask;
        if (cache != null) {
            worldMask = cache.mask;
            if (worldMask == CTMModelProperties.MaskCache.UNCOMPUTED) {
                worldMask = binding.mask(level, pos, state);
                cache.mask = worldMask;
            }
        } else {
            worldMask = binding.mask(level, pos, state);
        }
        return CTMMeshBuilder.rewrite(quads, worldMask, pos);
    }
}
