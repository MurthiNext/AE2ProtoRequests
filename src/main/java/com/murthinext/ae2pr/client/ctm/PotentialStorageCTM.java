package com.murthinext.ae2pr.client.ctm;

import com.murthinext.ae2pr.api.client.ctm.CTMContext;
import com.murthinext.ae2pr.api.client.ctm.CTMMeshBuilder;
import com.murthinext.ae2pr.api.client.ctm.CTMRegion;
import com.murthinext.ae2pr.api.client.ctm.CTMTextures;
import com.murthinext.ae2pr.api.client.ctm.QuadrantCTMMeshBuilder;
import com.murthinext.ae2pr.core.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public final class PotentialStorageCTM {

    private static final int MAX_RADIUS = 16;
    private static final int MAX_VISIT = 256;

    private PotentialStorageCTM() {}

    @Nullable
    public static List<BakedQuad> appearance(List<BakedQuad> quads, CTMContext context) {
        BlockState state = context.state();
        if (!MachineCTM.connects(state, ModBlocks.POTENTIAL_STORAGE_BLOCK.get().defaultBlockState())) {
            return null;
        }
        BlockAndTintGetter level = context.level();
        BlockPos pos = context.pos();
        int worldMask = context.worldMask();
        List<BakedQuad> result = new ArrayList<>(quads.size() * 4);
        for (BakedQuad quad : quads) {
            TextureAtlasSprite base = quad.getSprite();
            TextureAtlasSprite atlas = CTMTextures.atlasFor(base);
            if (atlas == null) {
                result.add(quad);
                continue;
            }
            Direction face = quad.getDirection();
            Direction uAxis = CTMMeshBuilder.uAxis(quad);
            Direction vAxis = CTMMeshBuilder.vAxis(quad);
            CTMRegion.PlaneBounds bounds =
                    context.globalState(face, () -> verticalBounds(level, pos, state, face, uAxis, vAxis));
            int upDist = -bounds.minV();
            int downDist = bounds.maxV();
            int topPhase = upDist <= downDist ? 0 : 1;
            int bottomPhase = upDist < downDist ? 0 : 1;
            result.addAll(QuadrantCTMMeshBuilder.buildPhased(quad, base, atlas, worldMask, topPhase, bottomPhase));
        }
        return result;
    }

    private static CTMRegion.PlaneBounds verticalBounds(
            BlockAndTintGetter level,
            BlockPos origin,
            BlockState self,
            Direction face,
            @Nullable Direction uAxis,
            @Nullable Direction vAxis) {
        int fx = face.getStepX();
        int fy = face.getStepY();
        int fz = face.getStepZ();
        BlockPos.MutableBlockPos front = new BlockPos.MutableBlockPos();
        return CTMRegion.scanPlane(origin, uAxis, vAxis, MAX_RADIUS, MAX_VISIT, cursor -> {
            if (!MachineCTM.connects(level.getBlockState(cursor), self)) {
                return false;
            }
            front.set(cursor.getX() + fx, cursor.getY() + fy, cursor.getZ() + fz);
            return !MachineCTM.connects(level.getBlockState(front), self);
        });
    }
}
