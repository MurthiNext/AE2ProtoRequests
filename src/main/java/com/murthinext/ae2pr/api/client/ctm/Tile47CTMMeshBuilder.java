package com.murthinext.ae2pr.api.client.ctm;

import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * 47-tile 连接纹理的面重写：以整面为单位，按四边与四角的连接状态从 8×8 图集中选出一块图块。
 *
 * <p>图集布局：
 * <ul>
 *     <li>每套斑点变体占一个 8×8 方格，图块序号 0..46 按紧凑 47-tile 顺序填充，剩余格留空</li>
 *     <li>图集高度为宽度的整数倍时，多套变体沿 V 轴依次叠放（见 {@link CTMGeometry#sectionCount}）</li>
 *     <li>变体号由方块位置哈希与面朝向共同决定，使同族方块表面呈现稳定的斑点变化</li>
 * </ul>
 *
 * <p>选块规则：
 * <ul>
 *     <li>四边连接位掩码先映射为 16 种边形态之一，每种边形态对应 {@link #TILE_OFFSET} 中的起始序号</li>
 *     <li>只有两条邻边均已连接的角才有效（{@link #VALID_CORNERS}），再按对角邻居是否连接生成 0..15 的角变体</li>
 *     <li>图块序号 = 起始序号 + 角变体号，随后把整面 UV 重映射到该图块矩形内</li>
 * </ul>
 */
@OnlyIn(Dist.CLIENT)
public final class Tile47CTMMeshBuilder {

    private static final int GRID = CTMLayout.TILE_47.grid();

    private static final int[] VALID_CORNERS = {0, 0, 0, 0, 0, 1, 2, 3, 0, 4, 8, 12, 0, 5, 10, 15};

    private static final int[] TILE_OFFSET = {0, 1, 2, 3, 4, 5, 7, 9, 13, 14, 16, 18, 22, 23, 27, 31};

    private Tile47CTMMeshBuilder() {}

    public static BakedQuad build(
            BakedQuad quad, TextureAtlasSprite base, TextureAtlasSprite atlas, int worldMask, BlockPos pos) {
        int[] src = quad.getVertices();
        int[] out = src.clone();

        int variantCount = CTMGeometry.sectionCount(atlas);
        int positionHash = Long.hashCode(Mth.getSeed(pos.getX(), pos.getY(), pos.getZ()));
        int variant = Math.floorMod(positionHash + quad.getDirection().ordinal(), variantCount);
        int tileIndex = tileIndex(quad, worldMask);
        int tileX = tileIndex % GRID;
        int tileY = variant * GRID + tileIndex / GRID;

        float tileWidth = (atlas.getU1() - atlas.getU0()) / GRID;
        float tileHeight = (atlas.getV1() - atlas.getV0()) / (variantCount * GRID);
        float tileU0 = atlas.getU0() + tileX * tileWidth;
        float tileV0 = atlas.getV0() + tileY * tileHeight;

        CTMGeometry.remapQuadUv(out, src, base, tileU0, tileV0, tileWidth, tileHeight);
        return new BakedQuad(
                out, quad.getTintIndex(), quad.getDirection(), atlas, quad.isShade(), quad.hasAmbientOcclusion());
    }

    private static int tileIndex(BakedQuad quad, int worldMask) {
        Direction uAxis = CTMGeometry.uAxis(quad);
        Direction vAxis = CTMGeometry.vAxis(quad);
        int edgeMask = CTMGeometry.edgeMask(uAxis, vAxis, worldMask);
        int cornerMask = 0;
        for (int corner = 0; corner < 4; corner++) {
            int bit = 1 << corner;
            if (CTMGeometry.diagonalConnected(bit, edgeMask, worldMask, uAxis, vAxis)) {
                cornerMask |= bit;
            }
        }
        return TILE_OFFSET[edgeMask] + cornerVariant(edgeMask, cornerMask);
    }

    private static int cornerVariant(int edgeMask, int cornerMask) {
        int valid = VALID_CORNERS[edgeMask];
        int variant = 0;
        int shift = 0;
        for (int corner = 0; corner < 4; corner++) {
            int bit = 1 << corner;
            if ((valid & bit) == 0) {
                continue;
            }
            if ((cornerMask & bit) != 0) {
                variant |= 1 << shift;
            }
            shift++;
        }
        return variant;
    }
}
