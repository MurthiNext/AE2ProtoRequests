package com.murthinext.ae2pr.machine.applied_energy_battery_station;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockControllerBlock;
import com.murthinext.ae2pr.api.util.MathUtils;
import com.murthinext.ae2pr.block.fluid.AEEnergyFluid;
import com.murthinext.ae2pr.client.render.TexturedBoxRenderer;
import com.murthinext.ae2pr.client.render.scene.FormedPreviewRenderer;
import com.murthinext.ae2pr.device.energy_cell.AECellBlock;
import com.murthinext.ae2pr.device.energy_cell.AECellTier;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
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
        float ease = MathUtils.smoothstep(vanishProgress);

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

        TexturedBoxRenderer.HorizontalBounds bounds = TexturedBoxRenderer.horizontalBounds(floor);
        float x0 = bounds.minX() - origin.getX() + INSET;
        float x1 = bounds.maxX() + 1 - origin.getX() - INSET;
        float z0 = bounds.minZ() - origin.getZ() + INSET;
        float z1 = bounds.maxZ() + 1 - origin.getZ() - INSET;
        float y0 = bounds.y() - origin.getY() + INSET;
        float maxHeight = layers - INSET * 2.0F;
        float y1 = y0 + maxHeight * Mth.clamp(effectiveFill, 0.0F, 1.0F);
        if (y1 <= y0 + 0.001F) {
            return;
        }

        TextureAtlasSprite sprite = TexturedBoxRenderer.blockSprite(AEEnergyFluid.TEXTURE);
        VertexConsumer consumer = buffers.getBuffer(RenderType.translucent());
        Matrix4f matrix = pose.last().pose();
        TexturedBoxRenderer.emitTiledBox(consumer, matrix, sprite, x0, y0, z0, x1, y1, z1, 255, 255, 255, FLUID_ALPHA);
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
            float ease = MathUtils.smoothstep(local);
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
                TexturedBoxRenderer.emitBox(
                        consumer,
                        matrix,
                        TexturedBoxRenderer.blockSprite(tier.baseTexture()),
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
                        TexturedBoxRenderer.emitBox(
                                consumer,
                                matrix,
                                TexturedBoxRenderer.blockSprite(overlayLoc),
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
}
