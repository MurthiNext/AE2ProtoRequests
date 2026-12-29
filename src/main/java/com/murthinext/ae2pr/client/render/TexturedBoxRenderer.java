package com.murthinext.ae2pr.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;

@OnlyIn(Dist.CLIENT)
public final class TexturedBoxRenderer {

    private static final float DEFAULT_CUBE_HALF = 0.5F;
    private static final float DEFAULT_CUBE_OUTSET = 0.002F;

    public record HorizontalBounds(int minX, int maxX, int minZ, int maxZ, int y) {}

    private TexturedBoxRenderer() {}

    public static TextureAtlasSprite blockSprite(ResourceLocation location) {
        return Minecraft.getInstance()
                .getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(location);
    }

    public static HorizontalBounds horizontalBounds(List<BlockPos> cells) {
        int minX = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;
        int y = cells.get(0).getY();
        for (BlockPos cell : cells) {
            minX = Math.min(minX, cell.getX());
            minZ = Math.min(minZ, cell.getZ());
            maxX = Math.max(maxX, cell.getX());
            maxZ = Math.max(maxZ, cell.getZ());
        }
        return new HorizontalBounds(minX, maxX, minZ, maxZ, y);
    }

    public static void emitBox(
            VertexConsumer consumer,
            Matrix4f matrix,
            TextureAtlasSprite sprite,
            float x0,
            float y0,
            float z0,
            float x1,
            float y1,
            float z1,
            int r,
            int g,
            int b,
            int a) {
        float u0 = sprite.getU0();
        float u1 = sprite.getU1();
        float v0 = sprite.getV0();
        float v1 = sprite.getV1();
        emitFaceQuad(
                consumer, matrix, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, u0, v0, u1, v1, 0, 1, 0, r, g, b, a);
        emitFaceQuad(
                consumer, matrix, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, u0, v0, u1, v1, 0, -1, 0, r, g, b, a);
        emitFaceQuad(
                consumer, matrix, x0, y1, z0, x1, y1, z0, x1, y0, z0, x0, y0, z0, u0, v0, u1, v1, 0, 0, -1, r, g, b, a);
        emitFaceQuad(
                consumer, matrix, x1, y1, z1, x0, y1, z1, x0, y0, z1, x1, y0, z1, u0, v0, u1, v1, 0, 0, 1, r, g, b, a);
        emitFaceQuad(
                consumer, matrix, x1, y1, z0, x1, y1, z1, x1, y0, z1, x1, y0, z0, u0, v0, u1, v1, 1, 0, 0, r, g, b, a);
        emitFaceQuad(
                consumer, matrix, x0, y1, z1, x0, y1, z0, x0, y0, z0, x0, y0, z1, u0, v0, u1, v1, -1, 0, 0, r, g, b, a);
    }

    // 按单格边界平铺 UV，避免跨多格流体盒拉伸贴图
    public static void emitTiledBox(
            VertexConsumer consumer,
            Matrix4f matrix,
            TextureAtlasSprite sprite,
            float x0,
            float y0,
            float z0,
            float x1,
            float y1,
            float z1,
            int r,
            int g,
            int b,
            int a) {
        float u0 = sprite.getU0();
        float u1 = sprite.getU1();
        float v0 = sprite.getV0();
        float v1 = sprite.getV1();

        for (float bx = x0; bx < x1 - 1e-4F; ) {
            float nx = nextTileEdge(bx, x1);
            float su1 = Mth.lerp(Math.min(1.0F, nx - bx), u0, u1);
            for (float bz = z0; bz < z1 - 1e-4F; ) {
                float nz = nextTileEdge(bz, z1);
                float sv1 = Mth.lerp(Math.min(1.0F, nz - bz), v0, v1);
                emitFaceQuad(
                        consumer, matrix, bx, y1, bz, bx, y1, nz, nx, y1, nz, nx, y1, bz, u0, v0, su1, sv1, 0, 1, 0, r,
                        g, b, a);
                emitFaceQuad(
                        consumer, matrix, bx, y0, nz, bx, y0, bz, nx, y0, bz, nx, y0, nz, u0, v0, su1, sv1, 0, -1, 0, r,
                        g, b, a);
                bz = nz;
            }
            bx = nx;
        }

        for (float by = y0; by < y1 - 1e-4F; ) {
            float ny = nextTileEdge(by, y1);
            float sv0 = Mth.lerp(1.0F - Math.min(1.0F, ny - by), v0, v1);
            for (float bx = x0; bx < x1 - 1e-4F; ) {
                float nx = nextTileEdge(bx, x1);
                float su1 = Mth.lerp(Math.min(1.0F, nx - bx), u0, u1);
                emitFaceQuad(
                        consumer, matrix, bx, ny, z0, nx, ny, z0, nx, by, z0, bx, by, z0, u0, sv0, su1, v1, 0, 0, -1, r,
                        g, b, a);
                emitFaceQuad(
                        consumer, matrix, nx, ny, z1, bx, ny, z1, bx, by, z1, nx, by, z1, u0, sv0, su1, v1, 0, 0, 1, r,
                        g, b, a);
                bx = nx;
            }
            for (float bz = z0; bz < z1 - 1e-4F; ) {
                float nz = nextTileEdge(bz, z1);
                float su1 = Mth.lerp(Math.min(1.0F, nz - bz), u0, u1);
                emitFaceQuad(
                        consumer, matrix, x1, ny, bz, x1, ny, nz, x1, by, nz, x1, by, bz, u0, sv0, su1, v1, 1, 0, 0, r,
                        g, b, a);
                emitFaceQuad(
                        consumer, matrix, x0, ny, nz, x0, ny, bz, x0, by, bz, x0, by, nz, u0, sv0, su1, v1, -1, 0, 0, r,
                        g, b, a);
                bz = nz;
            }
            by = ny;
        }
    }

    public static void emitFaceQuad(
            VertexConsumer consumer,
            Matrix4f matrix,
            float ax,
            float ay,
            float az,
            float bx,
            float by,
            float bz,
            float cx,
            float cy,
            float cz,
            float dx,
            float dy,
            float dz,
            float u0,
            float v0,
            float u1,
            float v1,
            float nx,
            float ny,
            float nz,
            int r,
            int g,
            int b,
            int a) {
        blockVertex(consumer, matrix, ax, ay, az, u0, v0, nx, ny, nz, r, g, b, a);
        blockVertex(consumer, matrix, bx, by, bz, u1, v0, nx, ny, nz, r, g, b, a);
        blockVertex(consumer, matrix, cx, cy, cz, u1, v1, nx, ny, nz, r, g, b, a);
        blockVertex(consumer, matrix, dx, dy, dz, u0, v1, nx, ny, nz, r, g, b, a);
    }

    public static void emitEmissiveCube(PoseStack pose, VertexConsumer consumer, float alpha) {
        emitEmissiveCube(pose, consumer, DEFAULT_CUBE_HALF, DEFAULT_CUBE_OUTSET, 1.0F, 1.0F, 1.0F, alpha);
    }

    public static void emitEmissiveCube(
            PoseStack pose, VertexConsumer consumer, float half, float outset, float r, float g, float b, float a) {
        PoseStack.Pose last = pose.last();
        float f = half + outset;
        float h = half;

        // 顶面 (+Y)
        emissiveQuad(last, consumer, -h, f, -h, -h, f, h, h, f, h, h, f, -h, 0, 1, 0, r, g, b, a);
        // 底面 (-Y)
        emissiveQuad(last, consumer, -h, -f, h, -h, -f, -h, h, -f, -h, h, -f, h, 0, -1, 0, r, g, b, a);
        // 北面 (-Z)
        emissiveQuad(last, consumer, h, h, -f, h, -h, -f, -h, -h, -f, -h, h, -f, 0, 0, -1, r, g, b, a);
        // 南面 (+Z)
        emissiveQuad(last, consumer, -h, h, f, -h, -h, f, h, -h, f, h, h, f, 0, 0, 1, r, g, b, a);
        // 东面 (+X)
        emissiveQuad(last, consumer, f, h, h, f, -h, h, f, -h, -h, f, h, -h, 1, 0, 0, r, g, b, a);
        // 西面 (-X)
        emissiveQuad(last, consumer, -f, h, -h, -f, -h, -h, -f, -h, h, -f, h, h, -1, 0, 0, r, g, b, a);
    }

    private static float nextTileEdge(float current, float limit) {
        float next = Math.min(limit, (float) Math.floor(current + 1.0F));
        return next <= current + 1e-4F ? limit : next;
    }

    private static void blockVertex(
            VertexConsumer consumer,
            Matrix4f matrix,
            float x,
            float y,
            float z,
            float u,
            float v,
            float nx,
            float ny,
            float nz,
            int r,
            int g,
            int b,
            int a) {
        consumer.vertex(matrix, x, y, z)
                .color(r, g, b, a)
                .uv(u, v)
                .uv2(LightTexture.FULL_BRIGHT)
                .normal(nx, ny, nz)
                .endVertex();
    }

    private static void emissiveQuad(
            PoseStack.Pose pose,
            VertexConsumer consumer,
            float ax,
            float ay,
            float az,
            float bx,
            float by,
            float bz,
            float cx,
            float cy,
            float cz,
            float dx,
            float dy,
            float dz,
            float nx,
            float ny,
            float nz,
            float r,
            float g,
            float b,
            float a) {
        emissiveVertex(consumer, pose, ax, ay, az, 0.0F, 0.0F, nx, ny, nz, r, g, b, a);
        emissiveVertex(consumer, pose, bx, by, bz, 0.0F, 1.0F, nx, ny, nz, r, g, b, a);
        emissiveVertex(consumer, pose, cx, cy, cz, 1.0F, 1.0F, nx, ny, nz, r, g, b, a);
        emissiveVertex(consumer, pose, dx, dy, dz, 1.0F, 0.0F, nx, ny, nz, r, g, b, a);
    }

    private static void emissiveVertex(
            VertexConsumer consumer,
            PoseStack.Pose pose,
            float x,
            float y,
            float z,
            float u,
            float v,
            float nx,
            float ny,
            float nz,
            float r,
            float g,
            float b,
            float a) {
        consumer.vertex(pose.pose(), x, y, z)
                .color(r, g, b, a)
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT)
                .normal(pose.normal(), nx, ny, nz)
                .endVertex();
    }
}
