package com.murthinext.ae2pr.device.energy_cell;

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
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.Level;
import org.joml.Matrix4f;

public final class AECellRenderer implements BlockEntityRenderer<AECellBlockEntity> {

    private static final float INSET = 0.006F;
    private static final float FILL_EPS = 0.0005F;
    private static final int MAX_COLUMN_SCAN = 32;

    public AECellRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(
            AECellBlockEntity cell,
            float partialTick,
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            int overlay) {
        if (!cell.isMetastable()) {
            return;
        }
        Level level = cell.getLevel();
        if (level == null) {
            return;
        }
        BlockPos pos = cell.getBlockPos();
        float localFill = localFillAt(level, pos);
        if (localFill <= FILL_EPS) {
            return;
        }

        float upFill = localFillAt(level, pos.above());
        float downFill = localFillAt(level, pos.below());
        float northFill = localFillAt(level, pos.north());
        float southFill = localFillAt(level, pos.south());
        float eastFill = localFillAt(level, pos.east());
        float westFill = localFillAt(level, pos.west());

        boolean fluidBelow = downFill >= 1.0F - FILL_EPS;
        boolean fluidAbove = upFill > FILL_EPS && localFill >= 1.0F - FILL_EPS;

        float x0 = westFill > FILL_EPS ? 0.0F : INSET;
        float x1 = eastFill > FILL_EPS ? 1.0F : 1.0F - INSET;
        float z0 = northFill > FILL_EPS ? 0.0F : INSET;
        float z1 = southFill > FILL_EPS ? 1.0F : 1.0F - INSET;
        float y0 = fluidBelow ? 0.0F : INSET;
        float y1 = fluidAbove ? 1.0F : Math.min(1.0F - INSET, Math.max(y0 + 0.001F, localFill));
        if (y1 <= y0 + 0.0005F) {
            return;
        }

        float time = level.getGameTime() + partialTick;
        float pulse = 0.5F + 0.5F * Mth.sin(time * 0.45F);
        int r = (int) Mth.lerp(pulse, 210.0F, 255.0F);
        int g = (int) Mth.lerp(pulse, 255.0F, 200.0F);
        int b = (int) Mth.lerp(pulse, 255.0F, 205.0F);
        int a = (int) Mth.lerp(pulse, 215.0F, 245.0F);

        TextureAtlasSprite sprite = Minecraft.getInstance()
                .getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(AEEnergyFluid.TEXTURE);
        VertexConsumer consumer = buffers.getBuffer(RenderType.translucent());
        Matrix4f matrix = pose.last().pose();

        float u0 = sprite.getU0();
        float u1 = sprite.getU1();
        float v0 = sprite.getV0();
        float v1 = sprite.getV1();

        if (!fluidAbove) {
            quad(consumer, matrix, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, u0, v0, u1, v1, 0, 1, 0, r, g, b, a);
        }
        if (!fluidBelow) {
            quad(
                    consumer, matrix, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, u0, v0, u1, v1, 0, -1, 0, r, g, b,
                    a);
        }
        if (northFill < localFill - FILL_EPS) {
            float sy0 = Math.max(y0, northFill);
            float sideV0 = Mth.lerp(1.0F - Mth.clamp(y1 - sy0, 0.0F, 1.0F), v0, v1);
            quad(
                    consumer, matrix, x0, y1, z0, x1, y1, z0, x1, sy0, z0, x0, sy0, z0, u0, sideV0, u1, v1, 0, 0, -1, r,
                    g, b, a);
        }
        if (southFill < localFill - FILL_EPS) {
            float sy0 = Math.max(y0, southFill);
            float sideV0 = Mth.lerp(1.0F - Mth.clamp(y1 - sy0, 0.0F, 1.0F), v0, v1);
            quad(
                    consumer, matrix, x1, y1, z1, x0, y1, z1, x0, sy0, z1, x1, sy0, z1, u0, sideV0, u1, v1, 0, 0, 1, r,
                    g, b, a);
        }
        if (eastFill < localFill - FILL_EPS) {
            float sy0 = Math.max(y0, eastFill);
            float sideV0 = Mth.lerp(1.0F - Mth.clamp(y1 - sy0, 0.0F, 1.0F), v0, v1);
            quad(
                    consumer, matrix, x1, y1, z0, x1, y1, z1, x1, sy0, z1, x1, sy0, z0, u0, sideV0, u1, v1, 1, 0, 0, r,
                    g, b, a);
        }
        if (westFill < localFill - FILL_EPS) {
            float sy0 = Math.max(y0, westFill);
            float sideV0 = Mth.lerp(1.0F - Mth.clamp(y1 - sy0, 0.0F, 1.0F), v0, v1);
            quad(
                    consumer, matrix, x0, y1, z1, x0, y1, z0, x0, sy0, z0, x0, sy0, z1, u0, sideV0, u1, v1, -1, 0, 0, r,
                    g, b, a);
        }
    }

    // 汇总同一垂直连续亚稳态列的总电量，自底向上换算当前格应显示的局部液面高度（0..1）
    private static float localFillAt(Level level, BlockPos pos) {
        if (!isMetastableCell(level, pos)) {
            return 0.0F;
        }
        int x = pos.getX();
        int z = pos.getZ();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(x, pos.getY(), z);
        int bottomY = pos.getY();
        while (pos.getY() - bottomY < MAX_COLUMN_SCAN) {
            cursor.setY(bottomY - 1);
            if (!isMetastableCell(level, cursor)) {
                break;
            }
            bottomY--;
        }
        int topY = pos.getY();
        while (topY - pos.getY() < MAX_COLUMN_SCAN) {
            cursor.setY(topY + 1);
            if (!isMetastableCell(level, cursor)) {
                break;
            }
            topY++;
        }
        int count = topY - bottomY + 1;
        double totalStored = 0.0;
        double totalCapacity = 0.0;
        for (int y = bottomY; y <= topY; y++) {
            cursor.setY(y);
            if (level.getBlockEntity(cursor) instanceof AECellBlockEntity columnCell) {
                totalStored += columnCell.getAECurrentPower();
                totalCapacity += columnCell.stationCapacity();
            }
        }
        if (totalCapacity <= 0.0 || totalStored <= 0.0) {
            return 0.0F;
        }
        float columnFluidHeight = (float) Math.min(count, Math.max(0.0, (totalStored / totalCapacity) * count));
        return Mth.clamp(columnFluidHeight - (pos.getY() - bottomY), 0.0F, 1.0F);
    }

    private static boolean isMetastableCell(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof AECellBlockEntity cell && cell.isMetastable();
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
