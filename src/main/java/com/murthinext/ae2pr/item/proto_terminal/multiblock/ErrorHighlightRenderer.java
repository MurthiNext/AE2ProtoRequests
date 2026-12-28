package com.murthinext.ae2pr.item.proto_terminal.multiblock;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.murthinext.ae2pr.api.multiblock.StructureDiagnostic;
import com.murthinext.ae2pr.client.render.EnergyGeometryRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;

@OnlyIn(Dist.CLIENT)
final class ErrorHighlightRenderer extends RenderStateShard {

    private static final float BOX_HALF = 0.504F;
    private static final float FACE_HALF = 0.502F;
    private static final float EDGE_RADIUS = 0.011F;
    private static final float XRAY_EDGE_RADIUS = 0.008F;
    private static final float CORNER_SIZE = 0.022F;
    private static final float BOUNDS_BRACKET_RADIUS = 0.015F;

    private static final float[] COLOR_ERROR = {1.0F, 0.34F, 0.42F};
    private static final float[] COLOR_ORIENTATION = {1.0F, 0.72F, 0.28F};
    private static final float[] COLOR_FORMED = {0.24F, 0.89F, 0.64F};
    private static final float[] COLOR_BOUNDS = {0.37F, 0.76F, 0.95F};

    private static final RenderType DEPTH_QUADS = RenderType.create(
            "ae2pr_inspector_highlight_depth",
            DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS,
            RenderType.TRANSIENT_BUFFER_SIZE,
            false,
            false,
            RenderType.CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(CULL)
                    .setDepthTestState(LEQUAL_DEPTH_TEST)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false));

    private static final RenderType XRAY_QUADS = RenderType.create(
            "ae2pr_inspector_highlight_xray",
            DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS,
            RenderType.TRANSIENT_BUFFER_SIZE,
            false,
            false,
            RenderType.CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(CULL)
                    .setDepthTestState(GREATER_DEPTH_TEST)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false));

    private ErrorHighlightRenderer() {
        super("ae2pr_inspector_highlight", () -> {}, () -> {});
    }

    static void renderDepthTested(
            PoseStack poseStack,
            MultiBufferSource.BufferSource buffers,
            BlockPos anchor,
            StructureDiagnostic diagnostic,
            boolean effectiveFormed,
            AABB bounds,
            float visibility,
            float seconds,
            float formedFlash) {
        if (visibility <= 0.004F) {
            return;
        }
        VertexConsumer consumer = buffers.getBuffer(DEPTH_QUADS);
        Matrix4f base = poseStack.last().pose();
        float pulse = 0.72F + 0.28F * Mth.sin(seconds * 4.2F);

        renderCornerBrackets(base, consumer, anchor, bounds, effectiveFormed, visibility, formedFlash, pulse);

        if (!effectiveFormed) {
            int anchorX = anchor.getX();
            int anchorY = anchor.getY();
            int anchorZ = anchor.getZ();
            for (StructureDiagnostic.CellDiagnostic cell : diagnostic.cells()) {
                if (!cell.status().isErrorOnExistingBlock()) {
                    continue;
                }
                float[] rgb = cell.status().isOrientationOrConnectionError() ? COLOR_ORIENTATION : COLOR_ERROR;
                BlockPos pos = cell.pos();
                poseStack.pushPose();
                poseStack.translate(pos.getX() - anchorX + 0.5, pos.getY() - anchorY + 0.5, pos.getZ() - anchorZ + 0.5);
                Matrix4f matrix = poseStack.last().pose();
                // 轻柔面罩 + 清晰棱线 + 角点高亮，不遮挡原方块细节
                EnergyGeometryRenderer.emitBox(
                        matrix,
                        consumer,
                        0.0F,
                        0.0F,
                        0.0F,
                        FACE_HALF,
                        FACE_HALF,
                        FACE_HALF,
                        rgb[0],
                        rgb[1],
                        rgb[2],
                        0.13F * pulse * visibility);
                EnergyGeometryRenderer.emitCubeWireframe(
                        matrix, consumer, BOX_HALF, EDGE_RADIUS, rgb[0], rgb[1], rgb[2], 0.88F * pulse * visibility);
                EnergyGeometryRenderer.emitCornerNodes(
                        matrix,
                        consumer,
                        BOX_HALF,
                        CORNER_SIZE,
                        Mth.lerp(0.35F, rgb[0], 1.0F),
                        Mth.lerp(0.35F, rgb[1], 1.0F),
                        Mth.lerp(0.35F, rgb[2], 1.0F),
                        0.92F * visibility);
                poseStack.popPose();
            }
        }
        buffers.endBatch(DEPTH_QUADS);
    }

    static void renderXrayErrors(
            PoseStack poseStack,
            MultiBufferSource.BufferSource buffers,
            BlockPos anchor,
            StructureDiagnostic diagnostic,
            boolean effectiveFormed,
            float visibility,
            float seconds) {
        if (visibility <= 0.004F || effectiveFormed) {
            return;
        }
        VertexConsumer consumer = buffers.getBuffer(XRAY_QUADS);
        float pulse = 0.72F + 0.28F * Mth.sin(seconds * 4.2F);
        int anchorX = anchor.getX();
        int anchorY = anchor.getY();
        int anchorZ = anchor.getZ();
        boolean any = false;
        for (StructureDiagnostic.CellDiagnostic cell : diagnostic.cells()) {
            if (!cell.status().isErrorOnExistingBlock()) {
                continue;
            }
            any = true;
            float[] rgb = cell.status().isOrientationOrConnectionError() ? COLOR_ORIENTATION : COLOR_ERROR;
            BlockPos pos = cell.pos();
            poseStack.pushPose();
            poseStack.translate(pos.getX() - anchorX + 0.5, pos.getY() - anchorY + 0.5, pos.getZ() - anchorZ + 0.5);
            EnergyGeometryRenderer.emitCubeWireframe(
                    poseStack.last().pose(),
                    consumer,
                    BOX_HALF,
                    XRAY_EDGE_RADIUS,
                    rgb[0],
                    rgb[1],
                    rgb[2],
                    0.24F * pulse * visibility);
            poseStack.popPose();
        }
        if (any) {
            buffers.endBatch(XRAY_QUADS);
        }
    }

    private static void renderCornerBrackets(
            Matrix4f matrix,
            VertexConsumer consumer,
            BlockPos anchor,
            AABB bounds,
            boolean formed,
            float visibility,
            float formedFlash,
            float pulse) {
        float minX = (float) (bounds.minX - anchor.getX()) - 0.015F;
        float minY = (float) (bounds.minY - anchor.getY()) - 0.015F;
        float minZ = (float) (bounds.minZ - anchor.getZ()) - 0.015F;
        float maxX = (float) (bounds.maxX - anchor.getX()) + 0.015F;
        float maxY = (float) (bounds.maxY - anchor.getY()) + 0.015F;
        float maxZ = (float) (bounds.maxZ - anchor.getZ()) + 0.015F;

        float spanX = maxX - minX;
        float spanY = maxY - minY;
        float spanZ = maxZ - minZ;
        float shortest = Math.min(spanX, Math.min(spanY, spanZ));
        float arm = Mth.clamp(shortest * 0.26F, 0.25F, 0.72F);
        float radius = BOUNDS_BRACKET_RADIUS;

        float[] rgb = formed ? COLOR_FORMED : COLOR_BOUNDS;
        float baseAlpha = formed ? (0.48F + 0.42F * formedFlash) : 0.34F;
        float alpha = baseAlpha * (0.85F + 0.15F * pulse) * visibility;
        if (alpha <= 0.004F) {
            return;
        }

        float[] xs = {minX, maxX};
        float[] ys = {minY, maxY};
        float[] zs = {minZ, maxZ};
        for (int ix = 0; ix < 2; ix++) {
            float sx = ix == 0 ? 1.0F : -1.0F;
            for (int iy = 0; iy < 2; iy++) {
                float sy = iy == 0 ? 1.0F : -1.0F;
                for (int iz = 0; iz < 2; iz++) {
                    float sz = iz == 0 ? 1.0F : -1.0F;
                    float x = xs[ix];
                    float y = ys[iy];
                    float z = zs[iz];
                    EnergyGeometryRenderer.emitBox(
                            matrix,
                            consumer,
                            x + sx * (arm * 0.5F),
                            y,
                            z,
                            arm * 0.5F + radius,
                            radius,
                            radius,
                            rgb[0],
                            rgb[1],
                            rgb[2],
                            alpha);
                    EnergyGeometryRenderer.emitBox(
                            matrix,
                            consumer,
                            x,
                            y + sy * (arm * 0.5F),
                            z,
                            radius,
                            arm * 0.5F,
                            radius,
                            rgb[0],
                            rgb[1],
                            rgb[2],
                            alpha);
                    EnergyGeometryRenderer.emitBox(
                            matrix,
                            consumer,
                            x,
                            y,
                            z + sz * (arm * 0.5F),
                            radius,
                            radius,
                            arm * 0.5F,
                            rgb[0],
                            rgb[1],
                            rgb[2],
                            alpha);
                }
            }
        }
    }
}
