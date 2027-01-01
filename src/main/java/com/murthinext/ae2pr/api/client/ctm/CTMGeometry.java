package com.murthinext.ae2pr.api.client.ctm;

import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

/**
 * 连接纹理的底层几何与掩码工具：顶点布局、面内 UV 归一化与重映射、图集分段计数，
 * 以及由世界连接掩码推导单面的四边与四角连接状态。
 */
@OnlyIn(Dist.CLIENT)
final class CTMGeometry {

    /** 单顶点在 {@code BakedQuad#getVertices()} 中的 int 跨度（position 3 + color 1 + uv 2 + uv2 1 + normal 1）。 */
    static final int STRIDE = 8;

    /** 顶点数据中 UV 的起始下标。 */
    static final int UV_OFFSET = 4;

    private static final float EPS = 1.0E-4F;

    private CTMGeometry() {}

    static float relativeU(TextureAtlasSprite sprite, float u, float fallback) {
        float width = sprite.getU1() - sprite.getU0();
        return width == 0.0F ? fallback : (u - sprite.getU0()) / width;
    }

    static float relativeV(TextureAtlasSprite sprite, float v, float fallback) {
        float height = sprite.getV1() - sprite.getV0();
        return height == 0.0F ? fallback : (v - sprite.getV0()) / height;
    }

    /**
     * 把面片四边形的 UV 从原图集的 0..1 相对坐标重映射到目标矩形内，位置分量保持不变。
     *
     * @param out 输出顶点数组，长度与 {@code src} 相同
     * @param src 输入顶点数组
     * @param source 原贴图，用于计算每个顶点的相对 UV
     * @param targetU0 目标区域最小 U
     * @param targetV0 目标区域最小 V
     * @param targetWidth 目标区域 U 跨度
     * @param targetHeight 目标区域 V 跨度
     */
    static void remapQuadUv(
            int[] out,
            int[] src,
            TextureAtlasSprite source,
            float targetU0,
            float targetV0,
            float targetWidth,
            float targetHeight) {
        for (int i = 0; i < 4; i++) {
            int offset = i * STRIDE + UV_OFFSET;
            float u = Float.intBitsToFloat(src[offset]);
            float v = Float.intBitsToFloat(src[offset + 1]);
            float localU = relativeU(source, u, 0.5F);
            float localV = relativeV(source, v, 0.5F);
            out[offset] = Float.floatToRawIntBits(targetU0 + localU * targetWidth);
            out[offset + 1] = Float.floatToRawIntBits(targetV0 + localV * targetHeight);
        }
    }

    /**
     * 统计图集沿 V 轴叠放的方形分段数量。
     */
    static int sectionCount(TextureAtlasSprite atlas) {
        int width = atlas.contents().width();
        int height = atlas.contents().height();
        return width > 0 && height % width == 0 ? height / width : 1;
    }

    /**
     * 由世界连接掩码计算单面的边连接位掩码。
     * <ul>
     *     <li>bit0：最小 U 侧，即 {@code uAxis.getOpposite()}</li>
     *     <li>bit1：最大 U 侧，即 {@code uAxis}</li>
     *     <li>bit2：最小 V 侧，即 {@code vAxis.getOpposite()}</li>
     *     <li>bit3：最大 V 侧，即 {@code vAxis}</li>
     * </ul>
     * {@code uAxis} 或 {@code vAxis} 为 {@code null} 时对应两位恒为 0。
     */
    static int edgeMask(@Nullable Direction uAxis, @Nullable Direction vAxis, int worldMask) {
        int mask = 0;
        if (uAxis != null) {
            if (CTMMask.connected(worldMask, uAxis.getOpposite())) {
                mask |= 1;
            }
            if (CTMMask.connected(worldMask, uAxis)) {
                mask |= 2;
            }
        }
        if (vAxis != null) {
            if (CTMMask.connected(worldMask, vAxis.getOpposite())) {
                mask |= 4;
            }
            if (CTMMask.connected(worldMask, vAxis)) {
                mask |= 8;
            }
        }
        return mask;
    }

    /**
     * 判断指定角位的对角邻居是否连通；除棱方向连接外，还要求组成该角的两条邻边均已连接。
     */
    static boolean diagonalConnected(
            int cornerBit, int edgeMask, int worldMask, @Nullable Direction uAxis, @Nullable Direction vAxis) {
        if (uAxis == null || vAxis == null) {
            return false;
        }
        Direction minU = uAxis.getOpposite();
        Direction minV = vAxis.getOpposite();
        return switch (cornerBit) {
            case 1 -> (edgeMask & 0b0101) == 0b0101 && CTMMask.connected(worldMask, minU, minV);
            case 2 -> (edgeMask & 0b0110) == 0b0110 && CTMMask.connected(worldMask, uAxis, minV);
            case 4 -> (edgeMask & 0b1001) == 0b1001 && CTMMask.connected(worldMask, minU, vAxis);
            default -> (edgeMask & 0b1010) == 0b1010 && CTMMask.connected(worldMask, uAxis, vAxis);
        };
    }

    /**
     * 估算面片 U 轴在世界空间中的主方向；UV 在 U 上无变化时返回 {@code null}。
     */
    @Nullable
    static Direction uAxis(BakedQuad quad) {
        return axisFromUvs(quad.getVertices(), true);
    }

    /**
     * 估算面片 V 轴在世界空间中的主方向；UV 在 V 上无变化时返回 {@code null}。
     */
    @Nullable
    static Direction vAxis(BakedQuad quad) {
        return axisFromUvs(quad.getVertices(), false);
    }

    // 取 UV 最小/最大两组顶点的平均位置差，按最大分量方向作为该 UV 轴的世界方向
    @Nullable
    private static Direction axisFromUvs(int[] vertices, boolean forU) {
        int component = forU ? 0 : 1;
        float min = Float.MAX_VALUE;
        float max = -Float.MAX_VALUE;
        for (int i = 0; i < 4; i++) {
            float uv = Float.intBitsToFloat(vertices[i * STRIDE + UV_OFFSET + component]);
            min = Math.min(min, uv);
            max = Math.max(max, uv);
        }
        if (max - min < EPS) {
            return null;
        }

        float[] minPos = new float[3];
        float[] maxPos = new float[3];
        int minCount = 0;
        int maxCount = 0;
        for (int i = 0; i < 4; i++) {
            float uv = Float.intBitsToFloat(vertices[i * STRIDE + UV_OFFSET + component]);
            float[] target = null;
            if (Math.abs(uv - min) < EPS) {
                target = minPos;
                minCount++;
            } else if (Math.abs(uv - max) < EPS) {
                target = maxPos;
                maxCount++;
            }
            if (target != null) {
                target[0] += Float.intBitsToFloat(vertices[i * STRIDE]);
                target[1] += Float.intBitsToFloat(vertices[i * STRIDE + 1]);
                target[2] += Float.intBitsToFloat(vertices[i * STRIDE + 2]);
            }
        }
        if (minCount == 0 || maxCount == 0) {
            return null;
        }
        for (int i = 0; i < 3; i++) {
            minPos[i] /= minCount;
            maxPos[i] /= maxCount;
        }
        return dominantDirection(maxPos[0] - minPos[0], maxPos[1] - minPos[1], maxPos[2] - minPos[2]);
    }

    private static Direction dominantDirection(float dx, float dy, float dz) {
        float ax = Math.abs(dx);
        float ay = Math.abs(dy);
        float az = Math.abs(dz);
        if (ax >= ay && ax >= az) {
            return dx >= 0.0F ? Direction.EAST : Direction.WEST;
        }
        if (ay >= az) {
            return dy >= 0.0F ? Direction.UP : Direction.DOWN;
        }
        return dz >= 0.0F ? Direction.SOUTH : Direction.NORTH;
    }
}
