package com.murthinext.ae2pr.client.ctm;

import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.api.client.ctm.CTMContext;
import com.murthinext.ae2pr.api.client.ctm.CTMTextures;
import com.murthinext.ae2pr.api.client.ctm.FlowCTM;
import com.murthinext.ae2pr.api.client.ctm.QuadrantCTMMeshBuilder;
import com.murthinext.ae2pr.block.feature.FormedActiveBlock;
import com.murthinext.ae2pr.core.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

final class DenseMatterFrameCTM {

    private static final ResourceLocation ACTIVE_EMISSIVE = Ids.of("block/feature/dense_matter_frame_active_emissive");
    private static final Object FLOW_AXIS_KEY = new Object();

    private DenseMatterFrameCTM() {}

    @Nullable
    static List<BakedQuad> appearance(List<BakedQuad> quads, CTMContext context) {
        BlockState state = context.state();
        if (!state.is(ModBlocks.DENSE_MATTER_FRAME.get())
                || !state.getValue(FormedActiveBlock.FORMED)
                || !state.getValue(FormedActiveBlock.ACTIVE)) {
            return null;
        }
        TextureAtlasSprite activeBase = CTMTextures.baseSprite(ACTIVE_EMISSIVE);
        TextureAtlasSprite activeAtlas = activeBase == null ? null : CTMTextures.atlasFor(activeBase);
        if (activeBase == null || activeAtlas == null) {
            return null;
        }

        BlockAndTintGetter level = context.level();
        BlockPos pos = context.pos();
        int worldMask = context.worldMask();
        FlowCTM.FlowAxis flowAxis = context.globalState(
                FLOW_AXIS_KEY,
                () -> FlowCTM.resolveAxis(
                        pos, cursor -> MachineCTM.connects(level.getBlockState(cursor), state), true));

        List<BakedQuad> result = new ArrayList<>(quads.size() * 4);
        for (BakedQuad quad : quads) {
            TextureAtlasSprite sprite = quad.getSprite();
            if (sprite == activeBase) {
                result.addAll(FlowCTM.build(quad, activeBase, activeAtlas, worldMask, pos, flowAxis));
            } else {
                TextureAtlasSprite atlas = CTMTextures.atlasFor(sprite);
                if (atlas != null) {
                    result.addAll(QuadrantCTMMeshBuilder.build(quad, sprite, atlas, worldMask));
                } else {
                    result.add(quad);
                }
            }
        }
        return result;
    }
}
