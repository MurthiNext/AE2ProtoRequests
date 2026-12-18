package com.murthinext.ae2pr.block.energy_cell;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.murthinext.ae2pr.block.fluid.AEEnergyFluid;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import org.joml.Matrix4f;

// 亚稳态稳态应能元件渲染器：脱离多方块结构后仍保持 AE 流体模拟态，随电量快速流失而下降并闪烁警示
public final class StableAppliedEnergyCellRenderer implements BlockEntityRenderer<StableAppliedEnergyCellBlockEntity> {

    private static final float INSET = 0.006F;

    public StableAppliedEnergyCellRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(
            StableAppliedEnergyCellBlockEntity cell,
            float partialTick,
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            int overlay) {
        if (!cell.isMetastable()) {
            return;
        }
        float ratio = (float) cell.getFluidFillRatio();
        if (ratio <= 0.0005F) {
            return;
        }
        float time = cell.getLevel() != null ? cell.getLevel().getGameTime() + partialTick : 0.0F;
        float pulse = 0.5F + 0.5F * Mth.sin(time * 0.45F);
        // 亚稳态脉冲警示色调：青蓝与淡警示橙红之间轻微呼吸闪烁
        int r = (int) Mth.lerp(pulse, 210.0F, 255.0F);
        int g = (int) Mth.lerp(pulse, 255.0F, 200.0F);
        int b = (int) Mth.lerp(pulse, 255.0F, 205.0F);
        int a = (int) Mth.lerp(pulse, 215.0F, 245.0F);

        float x0 = INSET;
        float x1 = 1.0F - INSET;
        float z0 = INSET;
        float z1 = 1.0F - INSET;
        float y0 = INSET;
        float y1 = y0 + (1.0F - INSET * 2.0F) * Mth.clamp(ratio, 0.0F, 1.0F);

        TextureAtlasSprite sprite = Minecraft.getInstance()
                .getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(AEEnergyFluid.TEXTURE);
        VertexConsumer consumer = buffers.getBuffer(RenderType.translucent());
        Matrix4f matrix = pose.last().pose();

        float u0 = sprite.getU0();
        float u1 = sprite.getU1();
        float v0 = sprite.getV0();
        float v1 = sprite.getV1();
        float sideV0 = Mth.lerp(1.0F - Mth.clamp(ratio, 0.0F, 1.0F), v0, v1);

        quad(consumer, matrix, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, u0, v0, u1, v1, 0, 1, 0, r, g, b, a);
        quad(consumer, matrix, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, u0, v0, u1, v1, 0, -1, 0, r, g, b, a);
        quad(consumer, matrix, x0, y1, z0, x1, y1, z0, x1, y0, z0, x0, y0, z0, u0, sideV0, u1, v1, 0, 0, -1, r, g, b, a);
        quad(consumer, matrix, x1, y1, z1, x0, y1, z1, x0, y0, z1, x1, y0, z1, u0, sideV0, u1, v1, 0, 0, 1, r, g, b, a);
        quad(consumer, matrix, x1, y1, z0, x1, y1, z1, x1, y0, z1, x1, y0, z0, u0, sideV0, u1, v1, 1, 0, 0, r, g, b, a);
        quad(consumer, matrix, x0, y1, z1, x0, y1, z0, x0, y0, z0, x0, y0, z1, u0, sideV0, u1, v1, -1, 0, 0, r, g, b, a);
    }

    private static void quad(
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
        vertex(consumer, matrix, ax, ay, az, u0, v0, nx, ny, nz, r, g, b, a);
        vertex(consumer, matrix, bx, by, bz, u1, v0, nx, ny, nz, r, g, b, a);
        vertex(consumer, matrix, cx, cy, cz, u1, v1, nx, ny, nz, r, g, b, a);
        vertex(consumer, matrix, dx, dy, dz, u0, v1, nx, ny, nz, r, g, b, a);
    }

    private static void vertex(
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
}
