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
 * 象限连接纹理：把一个面拆成 4 个象限，各自从 4×4 格（32×32）象限图集里取一块。
 * <ul>
 * <li>(0..1, 0..1) 未连接 —— 直接取基础贴图的对应象限，保留外框、铆钉与槽纹</li>
 * <li>(0..1, 0..1) 图集 四邻接 + 对角全连接 —— 无缝面板</li>
 * <li>(0..1, 2..3) 仅水平相连 —— 斜纹横向展开、竖向槽纹消失</li>
 * <li>(2..3, 0..1) 仅竖直相连 —— 竖向槽纹保留并延长</li>
 * <li>(2..3, 2..3) 两邻边相连但缺对角 —— 凹角</li>
 * </ul>
 */
@OnlyIn(Dist.CLIENT)
public final class QuadrantCTMMeshBuilder {

    // 图集每边的格数
    private static final int GRID = CTMLayout.QUADRANT.grid();

    private static final int STRIDE = CTMGeometry.STRIDE;
    private static final int UV_OFFSET = CTMGeometry.UV_OFFSET;
    private static final float HALF = 0.5F;

    /**
     * 自定义象限图集切片描述，支持局部 UV 翻转与转置。
     */
    public record QuadrantTile(int col, int row, boolean flipU, boolean flipV, boolean transpose) {

        public QuadrantTile(int col, int row) {
            this(col, row, false, false, false);
        }
    }

    /**
     * 按象限位置与邻接关系选择目标图集格；返回 {@code null} 时沿用基础贴图的对应象限。
     */
    @FunctionalInterface
    public interface QuadrantTileSelector {

        @Nullable
        QuadrantTile select(int qx, int qy, boolean horizontal, boolean vertical, boolean diagonal);
    }

    private QuadrantCTMMeshBuilder() {}

    // 把单个面拆成 4 个象限面
    public static List<BakedQuad> build(
            BakedQuad quad, TextureAtlasSprite base, TextureAtlasSprite atlas, int worldMask) {
        return build(quad, base, atlas, worldMask, 0, 0);
    }

    // 支持沿 V 轴叠放多套 4×4 相位图集（2 套：相位 0/1；3 套：第 3 套左上 16×16 提供反相位外角块）
    public static List<BakedQuad> build(
            BakedQuad quad,
            TextureAtlasSprite base,
            TextureAtlasSprite atlas,
            int worldMask,
            int topPhase,
            int bottomPhase) {
        Direction uAxis = CTMMeshBuilder.uAxis(quad);
        Direction vAxis = CTMMeshBuilder.vAxis(quad);
        int edgeMask = CTMGeometry.edgeMask(uAxis, vAxis, worldMask);

        int sectionCount = CTMGeometry.sectionCount(atlas);
        boolean hasAltCorner = sectionCount == 3;
        int phaseCount = hasAltCorner ? 2 : sectionCount;

        Corners corners = Corners.of(quad, base);
        float tileWidth = (atlas.getU1() - atlas.getU0()) / GRID;
        float tileHeight = (atlas.getV1() - atlas.getV0()) / (GRID * sectionCount);

        List<BakedQuad> result = new ArrayList<>(4);
        for (int qx = 0; qx < 2; qx++) {
            for (int qy = 0; qy < 2; qy++) {
                boolean horizontal = (edgeMask & (1 << qx)) != 0;
                boolean vertical = (edgeMask & (1 << (2 + qy))) != 0;
                boolean diagonal = CTMGeometry.diagonalConnected(1 << (qy * 2 + qx), edgeMask, worldMask, uAxis, vAxis);
                int[] cell = cell(qx, qy, horizontal, vertical, diagonal);
                if (phaseCount > 1) {
                    int phase = Math.floorMod(qy == 0 ? topPhase : bottomPhase, phaseCount);
                    if (cell != null) {
                        cell[1] += phase * GRID;
                    } else if (hasAltCorner && phase != qy) {
                        cell = new int[] {qx, 2 * GRID + qy};
                    }
                }
                result.add(corners.subQuad(quad, base, atlas, qx, qy, cell, tileWidth, tileHeight));
            }
        }
        return result;
    }

    // 支持自定义网格行列数与逐象限 UV 变换的高级象限图集构建
    public static List<BakedQuad> build(
            BakedQuad quad,
            TextureAtlasSprite base,
            TextureAtlasSprite atlas,
            int worldMask,
            int gridCols,
            int gridRows,
            QuadrantTileSelector selector) {
        Direction uAxis = CTMMeshBuilder.uAxis(quad);
        Direction vAxis = CTMMeshBuilder.vAxis(quad);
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
                result.add(corners.subQuad(quad, base, atlas, qx, qy, tile, tileWidth, tileHeight));
            }
        }
        return result;
    }

    // 该象限对应的图集格 {@code {col, row}}；{@code null} 表示沿用基础贴图的对应象限
    @Nullable
    private static int[] cell(int qx, int qy, boolean horizontal, boolean vertical, boolean diagonal) {
        if (!horizontal && !vertical) {
            return null;
        }
        if (horizontal && vertical) {
            return diagonal ? new int[] {qx, qy} : new int[] {qx + 2, qy + 2};
        }
        return horizontal ? new int[] {qx, qy + 2} : new int[] {qx + 2, qy};
    }

    // 原面四角按 (s, t) 归一化位置索引，便于按象限切片
    private record Corners(float[][] pos, boolean ccw) {

        static Corners of(BakedQuad quad, TextureAtlasSprite base) {
            int[] src = quad.getVertices();
            float width = base.getU1() - base.getU0();
            float height = base.getV1() - base.getV0();
            float[][] pos = new float[4][3];
            float[] stS = new float[4];
            float[] stT = new float[4];
            for (int i = 0; i < 4; i++) {
                int offset = i * STRIDE;
                float u = Float.intBitsToFloat(src[offset + UV_OFFSET]);
                float v = Float.intBitsToFloat(src[offset + UV_OFFSET + 1]);
                float s = width == 0.0F ? 0.0F : (u - base.getU0()) / width;
                float t = height == 0.0F ? 0.0F : (v - base.getV0()) / height;
                stS[i] = s;
                stT[i] = t;
                int index = (s > HALF ? 1 : 0) + (t > HALF ? 2 : 0);
                pos[index][0] = Float.intBitsToFloat(src[offset]);
                pos[index][1] = Float.intBitsToFloat(src[offset + 1]);
                pos[index][2] = Float.intBitsToFloat(src[offset + 2]);
            }
            float area = 0.0F;
            for (int i = 0; i < 4; i++) {
                int next = (i + 1) % 4;
                area += stS[i] * stT[next] - stS[next] * stT[i];
            }
            return new Corners(pos, area >= 0.0F);
        }

        // 按 (s, t) 双线性插值取位置分量
        float posAt(int component, float s, float t) {
            float near = pos[0][component] * (1.0F - s) + pos[1][component] * s;
            float far = pos[2][component] * (1.0F - s) + pos[3][component] * s;
            return near * (1.0F - t) + far * t;
        }

        // 切出指定象限，并把 UV 重映射到目标格或基础贴图的对应象限
        BakedQuad subQuad(
                BakedQuad quad,
                TextureAtlasSprite base,
                TextureAtlasSprite atlas,
                int qx,
                int qy,
                @Nullable int[] cell,
                float tileWidth,
                float tileHeight) {
            QuadrantTile tile = cell == null ? null : new QuadrantTile(cell[0], cell[1]);
            return subQuad(quad, base, atlas, qx, qy, tile, tileWidth, tileHeight);
        }

        BakedQuad subQuad(
                BakedQuad quad,
                TextureAtlasSprite base,
                TextureAtlasSprite atlas,
                int qx,
                int qy,
                @Nullable QuadrantTile tile,
                float tileWidth,
                float tileHeight) {
            int[] src = quad.getVertices();
            int[] out = src.clone();

            float s0 = qx * HALF;
            float s1 = s0 + HALF;
            float t0 = qy * HALF;
            float t1 = t0 + HALF;

            // 与原面同向的两个环绕顺序
            float[][] forward = {{s0, t0}, {s1, t0}, {s1, t1}, {s0, t1}};
            float[][] reverse = {{s0, t0}, {s0, t1}, {s1, t1}, {s1, t0}};
            float[][] order = ccw ? forward : reverse;

            float baseWidth = base.getU1() - base.getU0();
            float baseHeight = base.getV1() - base.getV0();
            // 未连接时取基础贴图里对应的那一个象限，而不是整张底图
            float cellU0 = tile == null ? base.getU0() + qx * baseWidth * HALF : atlas.getU0() + tile.col() * tileWidth;
            float cellV0 =
                    tile == null ? base.getV0() + qy * baseHeight * HALF : atlas.getV0() + tile.row() * tileHeight;
            float spanU = tile == null ? baseWidth * HALF : tileWidth;
            float spanV = tile == null ? baseHeight * HALF : tileHeight;

            for (int i = 0; i < 4; i++) {
                float s = order[i][0];
                float t = order[i][1];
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
                out[offset] = Float.floatToRawIntBits(posAt(0, s, t));
                out[offset + 1] = Float.floatToRawIntBits(posAt(1, s, t));
                out[offset + 2] = Float.floatToRawIntBits(posAt(2, s, t));
                out[offset + UV_OFFSET] = Float.floatToRawIntBits(cellU0 + localU * spanU);
                out[offset + UV_OFFSET + 1] = Float.floatToRawIntBits(cellV0 + localV * spanV);
            }
            return new BakedQuad(
                    out, quad.getTintIndex(), quad.getDirection(), tile == null ? base : atlas, quad.isShade());
        }
    }
}
