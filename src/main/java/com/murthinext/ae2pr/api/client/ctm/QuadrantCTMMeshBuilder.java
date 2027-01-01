package com.murthinext.ae2pr.api.client.ctm;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

/**
 * 象限连接纹理的面重写：把一个面按面内 U/V 中点拆成 4 个象限，
 * 每个象限按四邻接与对角连接状态从象限图集中取一块切片。
 *
 * <p>象限编号 {@code qx}/{@code qy}：0 为最小 U/V 一侧，1 为最大 U/V 一侧。
 * 设 {@code horizontal} 表示该象限对应 U 侧边连接，{@code vertical} 表示 V 侧边连接，
 * {@code diagonal} 表示该象限对角邻居连接。标准 4×4 图集映射如下：
 * <ul>
 *     <li>四边均不连：返回 {@code null}，沿用基础贴图的对应象限，保留外框、铆钉与槽纹</li>
 *     <li>两邻边相连且对角相连：图集 {@code (qx, qy)}，无缝面板</li>
 *     <li>两邻边相连但缺对角：图集 {@code (qx + 2, qy + 2)}，凹角</li>
 *     <li>仅水平相连：图集 {@code (qx, qy + 2)}</li>
 *     <li>仅竖直相连：图集 {@code (qx + 2, qy)}</li>
 * </ul>
 *
 * <p>图集分段：图集高度为宽度的整数倍时视为沿 V 轴叠放的若干方形分段
 * （见 {@link CTMGeometry#sectionCount(TextureAtlasSprite)}）：
 * <ul>
 *     <li>1 段：普通 4×4 象限图集</li>
 *     <li>2 段：两套相位，上半面（{@code qy = 0}）用 {@code topPhase}，下半面（{@code qy = 1}）用 {@code bottomPhase}</li>
 *     <li>3 段：前两段为相位，第三段为反相位外角块；未连接象限在相位与所在半面不匹配时改取该段</li>
 * </ul>
 *
 * <p>入口按用途区分：{@link #build} 为标准象限映射，{@link #buildPhased} 支持相位分段图集，
 * {@link #buildWithSelector} 支持自定义网格与逐象限选块（供 {@link FlowCTM} 等使用）。
 */
@OnlyIn(Dist.CLIENT)
public final class QuadrantCTMMeshBuilder {

    private static final int GRID = CTMLayout.QUADRANT.grid();
    private static final int STRIDE = CTMGeometry.STRIDE;
    private static final int UV_OFFSET = CTMGeometry.UV_OFFSET;
    private static final float HALF = 0.5F;
    private static final float EPS = 1.0E-4F;

    /**
     * 象限图集中的一个切片位置，支持在切片内翻转或转置 UV。
     */
    public record QuadrantTile(int col, int row, boolean flipU, boolean flipV, boolean transpose) {

        public QuadrantTile(int col, int row) {
            this(col, row, false, false, false);
        }
    }

    /**
     * 自定义象限选块器：按象限位置与邻接状态返回目标切片。
     */
    @FunctionalInterface
    public interface QuadrantTileSelector {

        @Nullable
        QuadrantTile select(int qx, int qy, boolean horizontal, boolean vertical, boolean diagonal);
    }

    private QuadrantCTMMeshBuilder() {}

    public static List<BakedQuad> build(
            BakedQuad quad, TextureAtlasSprite base, TextureAtlasSprite atlas, int worldMask) {
        return build(quad, base, atlas, worldMask, CTMGeometry.uAxis(quad), CTMGeometry.vAxis(quad));
    }

    public static List<BakedQuad> build(
            BakedQuad quad,
            TextureAtlasSprite base,
            TextureAtlasSprite atlas,
            int worldMask,
            @Nullable Direction uAxis,
            @Nullable Direction vAxis) {
        return buildStandard(quad, base, atlas, worldMask, 0, 0, uAxis, vAxis);
    }

    public static List<BakedQuad> buildPhased(
            BakedQuad quad,
            TextureAtlasSprite base,
            TextureAtlasSprite atlas,
            int worldMask,
            int topPhase,
            int bottomPhase) {
        return buildPhased(
                quad, base, atlas, worldMask, topPhase, bottomPhase, CTMGeometry.uAxis(quad), CTMGeometry.vAxis(quad));
    }

    public static List<BakedQuad> buildPhased(
            BakedQuad quad,
            TextureAtlasSprite base,
            TextureAtlasSprite atlas,
            int worldMask,
            int topPhase,
            int bottomPhase,
            @Nullable Direction uAxis,
            @Nullable Direction vAxis) {
        return buildStandard(quad, base, atlas, worldMask, topPhase, bottomPhase, uAxis, vAxis);
    }

    public static List<BakedQuad> buildWithSelector(
            BakedQuad quad,
            TextureAtlasSprite base,
            TextureAtlasSprite atlas,
            int worldMask,
            int gridCols,
            int gridRows,
            QuadrantTileSelector selector) {
        return buildWithSelector(
                quad,
                base,
                atlas,
                worldMask,
                gridCols,
                gridRows,
                CTMGeometry.uAxis(quad),
                CTMGeometry.vAxis(quad),
                selector);
    }

    public static List<BakedQuad> buildWithSelector(
            BakedQuad quad,
            TextureAtlasSprite base,
            TextureAtlasSprite atlas,
            int worldMask,
            int gridCols,
            int gridRows,
            @Nullable Direction uAxis,
            @Nullable Direction vAxis,
            QuadrantTileSelector selector) {
        return buildTiles(quad, base, atlas, worldMask, gridCols, gridRows, uAxis, vAxis, selector);
    }

    private static List<BakedQuad> buildStandard(
            BakedQuad quad,
            TextureAtlasSprite base,
            TextureAtlasSprite atlas,
            int worldMask,
            int topPhase,
            int bottomPhase,
            @Nullable Direction uAxis,
            @Nullable Direction vAxis) {
        int sectionCount = CTMGeometry.sectionCount(atlas);
        boolean hasAltCorner = sectionCount == 3;
        int phaseCount = hasAltCorner ? 2 : sectionCount;
        QuadrantTileSelector resolver = (qx, qy, horizontal, vertical, diagonal) -> {
            QuadrantTile tile = standardTile(qx, qy, horizontal, vertical, diagonal);
            if (phaseCount <= 1) {
                return tile;
            }
            int phase = Math.floorMod(qy == 0 ? topPhase : bottomPhase, phaseCount);
            if (tile != null) {
                int rowOffset = phase * GRID;
                return rowOffset == 0
                        ? tile
                        : new QuadrantTile(
                                tile.col(), tile.row() + rowOffset, tile.flipU(), tile.flipV(), tile.transpose());
            }
            if (hasAltCorner && phase != qy) {
                return new QuadrantTile(qx, 2 * GRID + qy);
            }
            return null;
        };
        return buildTiles(quad, base, atlas, worldMask, GRID, GRID * sectionCount, uAxis, vAxis, resolver);
    }

    @Nullable
    private static QuadrantTile standardTile(int qx, int qy, boolean horizontal, boolean vertical, boolean diagonal) {
        if (!horizontal && !vertical) {
            return null;
        }
        if (horizontal && vertical) {
            return diagonal ? new QuadrantTile(qx, qy) : new QuadrantTile(qx + 2, qy + 2);
        }
        return horizontal ? new QuadrantTile(qx, qy + 2) : new QuadrantTile(qx + 2, qy);
    }

    private static List<BakedQuad> buildTiles(
            BakedQuad quad,
            TextureAtlasSprite base,
            TextureAtlasSprite atlas,
            int worldMask,
            int gridCols,
            int gridRows,
            @Nullable Direction uAxis,
            @Nullable Direction vAxis,
            QuadrantTileSelector selector) {
        int edgeMask = CTMGeometry.edgeMask(uAxis, vAxis, worldMask);
        Corners corners = Corners.of(quad, base);
        float tileWidth = (atlas.getU1() - atlas.getU0()) / gridCols;
        float tileHeight = (atlas.getV1() - atlas.getV0()) / gridRows;

        List<BakedQuad> result = new ArrayList<>(4);
        for (int qx = 0; qx < 2; qx++) {
            for (int qy = 0; qy < 2; qy++) {
                boolean horizontal = (edgeMask & (1 << qx)) != 0;
                boolean vertical = (edgeMask & (1 << (2 + qy))) != 0;
                boolean diagonal = CTMGeometry.diagonalConnected(1 << (qy * 2 + qx), edgeMask, worldMask, uAxis, vAxis);
                QuadrantTile tile = selector.select(qx, qy, horizontal, vertical, diagonal);
                BakedQuad sub = corners.subQuad(quad, base, atlas, qx, qy, tile, tileWidth, tileHeight);
                if (sub != null) {
                    result.add(sub);
                }
            }
        }
        return result;
    }

    private record Corners(float[][] pos, float uMin, float uMax, float vMin, float vMax, boolean ccw) {

        static Corners of(BakedQuad quad, TextureAtlasSprite base) {
            int[] src = quad.getVertices();
            float[] stS = new float[4];
            float[] stT = new float[4];
            float uMin = Float.MAX_VALUE;
            float uMax = -Float.MAX_VALUE;
            float vMin = Float.MAX_VALUE;
            float vMax = -Float.MAX_VALUE;
            for (int i = 0; i < 4; i++) {
                int offset = i * STRIDE;
                float u = Float.intBitsToFloat(src[offset + UV_OFFSET]);
                float v = Float.intBitsToFloat(src[offset + UV_OFFSET + 1]);
                float s = CTMGeometry.relativeU(base, u, 0.0F);
                float t = CTMGeometry.relativeV(base, v, 0.0F);
                stS[i] = s;
                stT[i] = t;
                uMin = Math.min(uMin, s);
                uMax = Math.max(uMax, s);
                vMin = Math.min(vMin, t);
                vMax = Math.max(vMax, t);
            }
            float midS = (uMin + uMax) * HALF;
            float midT = (vMin + vMax) * HALF;
            float[][] pos = new float[4][3];
            for (int i = 0; i < 4; i++) {
                int offset = i * STRIDE;
                int index = (stS[i] > midS ? 1 : 0) + (stT[i] > midT ? 2 : 0);
                pos[index][0] = Float.intBitsToFloat(src[offset]);
                pos[index][1] = Float.intBitsToFloat(src[offset + 1]);
                pos[index][2] = Float.intBitsToFloat(src[offset + 2]);
            }
            float area = 0.0F;
            for (int i = 0; i < 4; i++) {
                int next = (i + 1) % 4;
                area += stS[i] * stT[next] - stS[next] * stT[i];
            }
            return new Corners(pos, uMin, uMax, vMin, vMax, area >= 0.0F);
        }

        // 按面内归一化 (ps, pt) 双线性插值取位置分量
        float posAt(int component, float ps, float pt) {
            float near = pos[0][component] * (1.0F - ps) + pos[1][component] * ps;
            float far = pos[2][component] * (1.0F - ps) + pos[3][component] * ps;
            return near * (1.0F - pt) + far * pt;
        }

        @Nullable
        BakedQuad subQuad(
                BakedQuad quad,
                TextureAtlasSprite base,
                TextureAtlasSprite atlas,
                int qx,
                int qy,
                @Nullable QuadrantTile tile,
                float tileWidth,
                float tileHeight) {
            float cu0 = Math.max(uMin, qx * HALF);
            float cu1 = Math.min(uMax, qx * HALF + HALF);
            float cv0 = Math.max(vMin, qy * HALF);
            float cv1 = Math.min(vMax, qy * HALF + HALF);
            if (cu1 - cu0 <= EPS || cv1 - cv0 <= EPS) {
                return null;
            }

            int[] src = quad.getVertices();
            int[] out = src.clone();

            // 与原面同向的两个环绕顺序
            float[][] forward = {{cu0, cv0}, {cu1, cv0}, {cu1, cv1}, {cu0, cv1}};
            float[][] reverse = {{cu0, cv0}, {cu0, cv1}, {cu1, cv1}, {cu1, cv0}};
            float[][] order = ccw ? forward : reverse;

            float baseWidth = base.getU1() - base.getU0();
            float baseHeight = base.getV1() - base.getV0();
            float spanS = uMax - uMin;
            float spanT = vMax - vMin;
            // 未连接时取基础贴图里对应的那一个象限，而不是整张底图
            float cellU0 = tile == null ? base.getU0() + qx * baseWidth * HALF : atlas.getU0() + tile.col() * tileWidth;
            float cellV0 =
                    tile == null ? base.getV0() + qy * baseHeight * HALF : atlas.getV0() + tile.row() * tileHeight;
            float spanU = tile == null ? baseWidth * HALF : tileWidth;
            float spanV = tile == null ? baseHeight * HALF : tileHeight;

            for (int i = 0; i < 4; i++) {
                float s = order[i][0];
                float t = order[i][1];
                float ps = spanS <= EPS ? 0.0F : (s - uMin) / spanS;
                float pt = spanT <= EPS ? 0.0F : (t - vMin) / spanT;
                float localU = s * 2.0F - qx;
                float localV = t * 2.0F - qy;
                if (tile != null) {
                    if (tile.flipU()) {
                        localU = 1.0F - localU;
                    }
                    if (tile.flipV()) {
                        localV = 1.0F - localV;
                    }
                    if (tile.transpose()) {
                        float tmp = localU;
                        localU = localV;
                        localV = tmp;
                    }
                }
                int offset = i * STRIDE;
                out[offset] = Float.floatToRawIntBits(posAt(0, ps, pt));
                out[offset + 1] = Float.floatToRawIntBits(posAt(1, ps, pt));
                out[offset + 2] = Float.floatToRawIntBits(posAt(2, ps, pt));
                out[offset + UV_OFFSET] = Float.floatToRawIntBits(cellU0 + localU * spanU);
                out[offset + UV_OFFSET + 1] = Float.floatToRawIntBits(cellV0 + localV * spanV);
            }
            return new BakedQuad(
                    out,
                    quad.getTintIndex(),
                    quad.getDirection(),
                    tile == null ? base : atlas,
                    quad.isShade(),
                    quad.hasAmbientOcclusion());
        }
    }
}
