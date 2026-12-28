package com.murthinext.ae2pr.machine.applied_energy_battery_station;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockControllerBlock;
import com.murthinext.ae2pr.block.fluid.AEEnergyFluid;
import com.murthinext.ae2pr.client.render.scene.FormedPreviewRenderer;
import com.murthinext.ae2pr.device.energy_cell.AECellBlock;
import com.murthinext.ae2pr.device.energy_cell.AECellTier;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4f;

final class Renderer implements BlockEntityRenderer<Controller> {

    private static final float INSET = 0.006F;
    private static final float OVERLAY_OFFSET = 0.0015F;
    private static final int FLUID_ALPHA = 235;
    private static final float PREVIEW_FILL_RATIO = 0.7F;

    Renderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public boolean shouldRenderOffScreen(Controller controller) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 128;
    }

    @Override
    public void render(
            Controller controller,
            float partialTick,
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            int overlay) {
        if (!controller.isFormed()) {
            return;
        }
        int layers = controller.getLayers();
        if (layers <= 0) {
            return;
        }
        BlockPos origin = controller.getBlockPos();
        Direction facing = controller.getBlockState().getValue(MultiblockControllerBlock.FACING);
        List<BlockPos> floor =
                Structure.cavityFloor(origin, facing, controller.isMirrorSide(), controller.isMirrorFront());
        if (floor.isEmpty()) {
            return;
        }

        float vanishProgress = controller.vanishProgress(partialTick);
        float ease = smoothstep(vanishProgress);

        if (vanishProgress < 1.0F) {
            renderVanishCells(controller.getLevel(), pose, buffers, origin, floor, layers, vanishProgress);
        }

        float targetFill = (float) controller.getFillRatio();
        float smoothed = controller.smoothFillRatio(targetFill);
        float effectiveFill = vanishProgress < 1.0F ? smoothed * ease : smoothed;
        renderFluid(pose, buffers, origin, floor, layers, effectiveFill);
    }

    static FormedPreviewRenderer previewRenderer() {
        return new FormedPreviewRenderer() {
            @Override
            public void render(Context context, PoseStack pose, MultiBufferSource buffers) {
                int layers = Math.max(AppliedEnergyBatteryStation.MIN_REPEAT_SLICES, context.repeatSlices());
                List<BlockPos> floor = Structure.cavityFloor(context.origin(), context.facing(), false, false);
                if (!floor.isEmpty()) {
                    renderFluid(pose, buffers, context.origin(), floor, layers, PREVIEW_FILL_RATIO);
                }
            }

            @Override
            public boolean hidesEnergyCells() {
                return true;
            }
        };
    }

    private static void renderFluid(
            PoseStack pose,
            MultiBufferSource buffers,
            BlockPos origin,
            List<BlockPos> floor,
            int layers,
            float effectiveFill) {
        if (effectiveFill <= 0.0005F) {
            return;
        }

        int minX = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;
        int baseY = floor.get(0).getY();
        for (BlockPos cell : floor) {
            minX = Math.min(minX, cell.getX());
            minZ = Math.min(minZ, cell.getZ());
            maxX = Math.max(maxX, cell.getX());
            maxZ = Math.max(maxZ, cell.getZ());
        }

        float x0 = minX - origin.getX() + INSET;
        float x1 = maxX + 1 - origin.getX() - INSET;
        float z0 = minZ - origin.getZ() + INSET;
        float z1 = maxZ + 1 - origin.getZ() - INSET;
        float y0 = baseY - origin.getY() + INSET;
        float maxHeight = layers - INSET * 2.0F;
        float y1 = y0 + maxHeight * Mth.clamp(effectiveFill, 0.0F, 1.0F);
        if (y1 <= y0 + 0.001F) {
            return;
        }

        TextureAtlasSprite sprite = sprite(AEEnergyFluid.TEXTURE);
        VertexConsumer consumer = buffers.getBuffer(RenderType.translucent());
        Matrix4f matrix = pose.last().pose();
        renderTiledFluidBox(consumer, matrix, sprite, x0, y0, z0, x1, y1, z1, 255, 255, 255, FLUID_ALPHA);
    }

    private static void renderVanishCells(
            Level level,
            PoseStack pose,
            MultiBufferSource buffers,
            BlockPos origin,
            List<BlockPos> floor,
            int layers,
            float progress) {
        VertexConsumer consumer = buffers.getBuffer(RenderType.translucent());
        Matrix4f matrix = pose.last().pose();
        BlockPos.MutableBlockPos cellPos = new BlockPos.MutableBlockPos();

        for (int layer = 0; layer < layers; layer++) {
            float delay = layers > 1 ? 0.2F * layer / (layers - 1) : 0.0F;
            float local = Mth.clamp((progress - delay) / (1.0F - delay), 0.0F, 1.0F);
            if (local >= 1.0F) {
                continue;
            }
            float ease = smoothstep(local);
            float half = 0.5F * (1.0F - ease);
            if (half <= 0.01F) {
                continue;
            }
            float overlayHalf = half + OVERLAY_OFFSET;
            int alpha = (int) (255.0F * (1.0F - ease));
            // 消散过程中向青蓝发光色过渡
            int r = (int) Mth.lerp(ease, 255.0F, 110.0F);
            int g = (int) Mth.lerp(ease, 255.0F, 238.0F);
            int b = 255;
            for (BlockPos base : floor) {
                cellPos.set(base.getX(), base.getY() + layer, base.getZ());
                BlockState cellState = level != null ? level.getBlockState(cellPos) : null;
                AECellTier tier = cellState != null && cellState.getBlock() instanceof AECellBlock cellBlock
                        ? cellBlock.tier()
                        : AECellTier.STABLE;
                float cx = base.getX() - origin.getX() + 0.5F;
                float cy = base.getY() + layer - origin.getY() + 0.5F;
                float cz = base.getZ() - origin.getZ() + 0.5F;
                renderUnitCube(
                        consumer,
                        matrix,
                        sprite(tier.baseTexture()),
                        cx - half,
                        cy - half,
                        cz - half,
                        cx + half,
                        cy + half,
                        cz + half,
                        r,
                        g,
                        b,
                        alpha);
                if (cellState != null && cellState.hasProperty(AECellBlock.ENERGY_STORAGE)) {
                    int fillLevel = cellState.getValue(AECellBlock.ENERGY_STORAGE);
                    ResourceLocation overlayLoc = tier.overlayTexture(fillLevel);
                    if (overlayLoc != null) {
                        renderUnitCube(
                                consumer,
                                matrix,
                                sprite(overlayLoc),
                                cx - overlayHalf,
                                cy - overlayHalf,
                                cz - overlayHalf,
                                cx + overlayHalf,
                                cy + overlayHalf,
                                cz + overlayHalf,
                                255,
                                255,
                                255,
                                alpha);
                    }
                }
            }
        }
    }

    private static void renderTiledFluidBox(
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

        // 顶面与底面按单格分块平铺，避免 3×3 拉伸
        for (float bx = x0; bx < x1 - 1e-4F; ) {
            float nx = Math.min(x1, (float) Math.floor(bx + 1.0F));
            if (nx <= bx + 1e-4F) {
                nx = x1;
            }
            float du = Math.min(1.0F, nx - bx);
            float su1 = Mth.lerp(du, u0, u1);
            for (float bz = z0; bz < z1 - 1e-4F; ) {
                float nz = Math.min(z1, (float) Math.floor(bz + 1.0F));
                if (nz <= bz + 1e-4F) {
                    nz = z1;
                }
                float dv = Math.min(1.0F, nz - bz);
                float sv1 = Mth.lerp(dv, v0, v1);
                // 顶面
                quad(
                        consumer, matrix, bx, y1, bz, bx, y1, nz, nx, y1, nz, nx, y1, bz, u0, v0, su1, sv1, 0, 1, 0, r,
                        g, b, a);
                // 底面
                quad(
                        consumer, matrix, bx, y0, nz, bx, y0, bz, nx, y0, bz, nx, y0, nz, u0, v0, su1, sv1, 0, -1, 0, r,
                        g, b, a);
                bz = nz;
            }
            bx = nx;
        }

        // 北面 (-Z) 与 南面 (+Z)
        for (float by = y0; by < y1 - 1e-4F; ) {
            float ny = Math.min(y1, (float) Math.floor(by + 1.0F));
            if (ny <= by + 1e-4F) {
                ny = y1;
            }
            float dv = Math.min(1.0F, ny - by);
            float sv0 = Mth.lerp(1.0F - dv, v0, v1);
            for (float bx = x0; bx < x1 - 1e-4F; ) {
                float nx = Math.min(x1, (float) Math.floor(bx + 1.0F));
                if (nx <= bx + 1e-4F) {
                    nx = x1;
                }
                float du = Math.min(1.0F, nx - bx);
                float su1 = Mth.lerp(du, u0, u1);
                quad(
                        consumer, matrix, bx, ny, z0, nx, ny, z0, nx, by, z0, bx, by, z0, u0, sv0, su1, v1, 0, 0, -1, r,
                        g, b, a);
                quad(
                        consumer, matrix, nx, ny, z1, bx, ny, z1, bx, by, z1, nx, by, z1, u0, sv0, su1, v1, 0, 0, 1, r,
                        g, b, a);
                bx = nx;
            }
            // 东面 (+X) 与 西面 (-X)
            for (float bz = z0; bz < z1 - 1e-4F; ) {
                float nz = Math.min(z1, (float) Math.floor(bz + 1.0F));
                if (nz <= bz + 1e-4F) {
                    nz = z1;
                }
                float du = Math.min(1.0F, nz - bz);
                float su1 = Mth.lerp(du, u0, u1);
                quad(
                        consumer, matrix, x1, ny, bz, x1, ny, nz, x1, by, nz, x1, by, bz, u0, sv0, su1, v1, 1, 0, 0, r,
                        g, b, a);
                quad(
                        consumer, matrix, x0, ny, nz, x0, ny, bz, x0, by, bz, x0, by, nz, u0, sv0, su1, v1, -1, 0, 0, r,
                        g, b, a);
                bz = nz;
            }
            by = ny;
        }
    }

    private static void renderUnitCube(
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
        quad(consumer, matrix, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, u0, v0, u1, v1, 0, 1, 0, r, g, b, a);
        quad(consumer, matrix, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, u0, v0, u1, v1, 0, -1, 0, r, g, b, a);
        quad(consumer, matrix, x0, y1, z0, x1, y1, z0, x1, y0, z0, x0, y0, z0, u0, v0, u1, v1, 0, 0, -1, r, g, b, a);
        quad(consumer, matrix, x1, y1, z1, x0, y1, z1, x0, y0, z1, x1, y0, z1, u0, v0, u1, v1, 0, 0, 1, r, g, b, a);
        quad(consumer, matrix, x1, y1, z0, x1, y1, z1, x1, y0, z1, x1, y0, z0, u0, v0, u1, v1, 1, 0, 0, r, g, b, a);
        quad(consumer, matrix, x0, y1, z1, x0, y1, z0, x0, y0, z0, x0, y0, z1, u0, v0, u1, v1, -1, 0, 0, r, g, b, a);
    }

    private static float smoothstep(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        return x * x * (3.0F - 2.0F * x);
    }

    private static TextureAtlasSprite sprite(ResourceLocation location) {
        return Minecraft.getInstance()
                .getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(location);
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
