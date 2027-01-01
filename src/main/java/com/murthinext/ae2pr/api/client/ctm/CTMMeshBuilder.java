package com.murthinext.ae2pr.api.client.ctm;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

/**
 * 连接纹理网格重写的统一入口：按基础贴图登记的图集布局分派到对应的连接方式，
 * 并提供全局面片操作（整组换贴图、按贴图相对位置重映射 UV、估算面内 UV 轴方向）。
 *
 * <p>两类连接方式彼此独立：
 * <ul>
 *     <li>{@link Tile47CTMMeshBuilder}：8×8 47-tile 图集，按四边与四角状态选单块图块</li>
 *     <li>{@link QuadrantCTMMeshBuilder}：4×4 象限图集，把面拆成四象限分别取块</li>
 * </ul>
 */
@OnlyIn(Dist.CLIENT)
public final class CTMMeshBuilder {

    private CTMMeshBuilder() {}

    /**
     * 按每张基础贴图登记的连接布局重写整组面；未登记连接图集或仅登记底图的面原样保留。
     *
     * @param quads 原模型面片
     * @param worldMask 世界空间连接掩码，位定义见 {@link CTMMask}
     * @param pos 方块位置，供 47-tile 挑选斑点变体
     * @return 重写后的面片列表
     */
    public static List<BakedQuad> rewrite(List<BakedQuad> quads, int worldMask, BlockPos pos) {
        List<BakedQuad> result = new ArrayList<>(quads.size());
        for (BakedQuad quad : quads) {
            TextureAtlasSprite base = quad.getSprite();
            CTMLayout layout = CTMTextures.layoutFor(base);
            TextureAtlasSprite atlas = CTMTextures.atlasFor(base);
            if (layout == null || atlas == null) {
                result.add(quad);
                continue;
            }
            switch (layout) {
                case QUADRANT -> result.addAll(QuadrantCTMMeshBuilder.build(quad, base, atlas, worldMask));
                case TILE_47 -> result.add(Tile47CTMMeshBuilder.build(quad, base, atlas, worldMask, pos));
                case SPRITE_ONLY -> result.add(quad);
            }
        }
        return result;
    }

    public static BakedQuad retarget(BakedQuad quad, TextureAtlasSprite from, TextureAtlasSprite to) {
        int[] src = quad.getVertices();
        int[] out = src.clone();
        float toWidth = to.getU1() - to.getU0();
        float toHeight = to.getV1() - to.getV0();
        CTMGeometry.remapQuadUv(out, src, from, to.getU0(), to.getV0(), toWidth, toHeight);
        return new BakedQuad(
                out, quad.getTintIndex(), quad.getDirection(), to, quad.isShade(), quad.hasAmbientOcclusion());
    }

    public static List<BakedQuad> retarget(List<BakedQuad> quads, TextureAtlasSprite from, TextureAtlasSprite to) {
        if (from == null || to == null || from == to) {
            return quads;
        }
        List<BakedQuad> result = new ArrayList<>(quads.size());
        for (BakedQuad quad : quads) {
            result.add(quad.getSprite() == from ? retarget(quad, from, to) : quad);
        }
        return result;
    }

    /**
     * 估算面片 U 轴在世界空间中的主方向；UV 在 U 上无变化时返回 {@code null}。
     */
    @Nullable
    public static Direction uAxis(BakedQuad quad) {
        return CTMGeometry.uAxis(quad);
    }

    /**
     * 估算面片 V 轴在世界空间中的主方向；UV 在 V 上无变化时返回 {@code null}。
     */
    @Nullable
    public static Direction vAxis(BakedQuad quad) {
        return CTMGeometry.vAxis(quad);
    }
}
