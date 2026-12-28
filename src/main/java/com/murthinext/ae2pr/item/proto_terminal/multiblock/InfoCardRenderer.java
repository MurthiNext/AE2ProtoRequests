package com.murthinext.ae2pr.item.proto_terminal.multiblock;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockControllerBlock;
import com.murthinext.ae2pr.api.multiblock.StructureDiagnostic;
import com.murthinext.ae2pr.client.render.EnergyGeometryRenderer;
import com.murthinext.nextui.client.GuiTheme;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;

// 浮空信息卡 3D 牵引线、外框与文字渲染器
@OnlyIn(Dist.CLIENT)
final class InfoCardRenderer extends RenderStateShard {

    private static final float CARD_SCALE_MULTIPLIER = 2.0F;
    private static final float TITLE_BAR_ACCENT_WIDTH = 14.0F;

    private static final int BG_TOP = 0xD60F1726;
    private static final int BG_BOTTOM = 0xDF080D18;
    private static final int BORDER_BASE = 0x8A557396;
    private static final int TITLE_SEPARATOR = 0xFF2C3A46;
    private static final int DIVIDER_COLOR = 0x425C7A9E;
    private static final int TRACK_BG = 0xB8182233;

    private static final RenderType CARD_QUADS = RenderType.create(
            "ae2pr_inspector_card_quads",
            DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS,
            RenderType.TRANSIENT_BUFFER_SIZE,
            false,
            false,
            RenderType.CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setDepthTestState(NO_DEPTH_TEST)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false));

    private static final RenderType TETHER_VISIBLE = RenderType.create(
            "ae2pr_inspector_tether_visible",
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

    private static final RenderType TETHER_OCCLUDED = RenderType.create(
            "ae2pr_inspector_tether_occluded",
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

    private InfoCardRenderer() {
        super("ae2pr_inspector_card", () -> {}, () -> {});
    }

    static void render(
            PoseStack poseStack,
            MultiBufferSource.BufferSource buffers,
            Camera camera,
            ClientLevel level,
            BlockPos controllerPos,
            MultiblockControllerBlock<?> machine,
            Direction facing,
            StructureDiagnostic diagnostic,
            boolean effectiveFormed,
            float visibility,
            float openProgress,
            float smoothedCompletion,
            float seconds,
            float formedFlash) {
        if (visibility <= 0.004F) {
            return;
        }
        int accent = InfoCardContent.accentColor(diagnostic, effectiveFormed);
        Direction outward = diagnostic.mirror().front() ? facing.getOpposite() : facing;
        Vec3 camPos = camera.getPosition();
        Vec3 controllerCenter = Vec3.atCenterOf(controllerPos);
        Vec3 outwardVec = new Vec3(outward.getStepX(), outward.getStepY(), outward.getStepZ());

        float bob = Mth.sin(seconds * 1.9F) * 0.015F;
        float enterLift = (1.0F - openProgress) * -0.07F;
        Vec3 anchorStart = controllerCenter.add(outwardVec.scale(0.515)).add(0.0, 0.14, 0.0);
        Vec3 elbow = controllerCenter.add(outwardVec.scale(0.76)).add(0.0, 0.42, 0.0);
        Vec3 cardBase = controllerCenter.add(outwardVec.scale(0.76)).add(0.0, 0.80 + bob + enterLift, 0.0);

        renderTether(poseStack, buffers, camPos, anchorStart, elbow, cardBase, accent, visibility, openProgress);

        double dist = camPos.distanceTo(cardBase);
        if (dist < 0.25) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        InfoCardContent.Layout layout =
                InfoCardContent.build(font, level, controllerPos, machine, diagnostic, effectiveFormed);

        float baseScale = (dist < 2.6
                        ? (float) Mth.clamp(dist * 0.0031, 0.0020, 0.0081)
                        : (float) Mth.clamp(0.0081 + (dist - 2.6) * 0.00065, 0.0081, 0.0152))
                * CARD_SCALE_MULTIPLIER;
        float scale = baseScale * (0.90F + 0.10F * openProgress);

        poseStack.pushPose();
        poseStack.translate(cardBase.x - camPos.x, cardBase.y - camPos.y, cardBase.z - camPos.z);
        poseStack.mulPose(camera.rotation());
        poseStack.scale(-scale, -scale, scale);
        // 底部居中锚定在 cardBase，卡片向上展开
        poseStack.translate(-layout.cardWidth() * 0.5F, -layout.cardHeight(), 0.0F);

        Matrix4f matrix = poseStack.last().pose();
        VertexConsumer quads = buffers.getBuffer(CARD_QUADS);
        renderCardChrome(
                matrix,
                quads,
                layout,
                font.width(layout.badge()),
                effectiveFormed,
                smoothedCompletion,
                visibility,
                formedFlash);
        buffers.endBatch(CARD_QUADS);

        if (Math.round(visibility * 255.0F) >= 5) {
            renderCardText(poseStack, buffers, font, layout, effectiveFormed, visibility);
            buffers.endBatch();
        }
        poseStack.popPose();
    }

    private static void renderTether(
            PoseStack poseStack,
            MultiBufferSource.BufferSource buffers,
            Vec3 camPos,
            Vec3 start,
            Vec3 elbow,
            Vec3 end,
            int accentRgb,
            float visibility,
            float openProgress) {
        if (openProgress <= 0.02F) {
            return;
        }
        float r = ((accentRgb >> 16) & 0xFF) / 255.0F;
        float g = ((accentRgb >> 8) & 0xFF) / 255.0F;
        float b = (accentRgb & 0xFF) / 255.0F;

        poseStack.pushPose();
        poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
        Matrix4f matrix = poseStack.last().pose();

        emitTetherGeometry(
                matrix, buffers.getBuffer(TETHER_VISIBLE), start, elbow, end, r, g, b, visibility, openProgress, 1.0F);
        buffers.endBatch(TETHER_VISIBLE);

        emitTetherGeometry(
                matrix,
                buffers.getBuffer(TETHER_OCCLUDED),
                start,
                elbow,
                end,
                r,
                g,
                b,
                visibility,
                openProgress,
                0.36F);
        buffers.endBatch(TETHER_OCCLUDED);
        poseStack.popPose();
    }

    private static void emitTetherGeometry(
            Matrix4f matrix,
            VertexConsumer consumer,
            Vec3 start,
            Vec3 elbow,
            Vec3 end,
            float r,
            float g,
            float b,
            float visibility,
            float openProgress,
            float opacityScale) {
        float alpha = 0.78F * visibility * opacityScale;
        EnergyGeometryRenderer.emitBox(
                matrix,
                consumer,
                (float) start.x,
                (float) start.y,
                (float) start.z,
                0.022F,
                0.022F,
                0.022F,
                r,
                g,
                b,
                0.92F * visibility * opacityScale);

        float seg1 = Mth.clamp(openProgress * 2.0F, 0.0F, 1.0F);
        Vec3 seg1End = start.lerp(elbow, seg1);
        EnergyGeometryRenderer.emitBeamBar(
                matrix,
                consumer,
                (float) start.x,
                (float) start.y,
                (float) start.z,
                (float) seg1End.x,
                (float) seg1End.y,
                (float) seg1End.z,
                0.0085F,
                r,
                g,
                b,
                alpha);

        if (openProgress > 0.45F) {
            float seg2 = Mth.clamp((openProgress - 0.45F) / 0.55F, 0.0F, 1.0F);
            Vec3 seg2End = elbow.lerp(end, seg2);
            EnergyGeometryRenderer.emitBeamBar(
                    matrix,
                    consumer,
                    (float) elbow.x,
                    (float) elbow.y,
                    (float) elbow.z,
                    (float) seg2End.x,
                    (float) seg2End.y,
                    (float) seg2End.z,
                    0.0085F,
                    r,
                    g,
                    b,
                    alpha);
            if (seg2 >= 0.95F) {
                EnergyGeometryRenderer.emitBox(
                        matrix,
                        consumer,
                        (float) end.x,
                        (float) end.y,
                        (float) end.z,
                        0.017F,
                        0.017F,
                        0.017F,
                        r,
                        g,
                        b,
                        0.85F * visibility * opacityScale);
            }
        }
    }

    private static void renderCardChrome(
            Matrix4f matrix,
            VertexConsumer quads,
            InfoCardContent.Layout layout,
            int badgeTextWidth,
            boolean formed,
            float smoothedCompletion,
            float visibility,
            float formedFlash) {
        int width = layout.cardWidth();
        int height = layout.cardHeight();
        int accentRgb = layout.accentRgb();
        GuiTheme theme = layout.theme();

        fillGradient(
                matrix,
                quads,
                0,
                0,
                width,
                height,
                0.0F,
                scaleAlpha(BG_TOP, visibility),
                scaleAlpha(BG_BOTTOM, visibility));

        int accentStrip = withAlpha(accentRgb, (0.92F + 0.08F * formedFlash) * visibility);
        fill(matrix, quads, 0, 0, width, 1.6F, 0.0F, accentStrip);
        if (formedFlash > 0.01F) {
            fillGradient(
                    matrix,
                    quads,
                    1,
                    1.6F,
                    width - 1,
                    18.0F,
                    0.0F,
                    withAlpha(InfoCardContent.ACCENT_FORMED, 0.24F * formedFlash * visibility),
                    withAlpha(InfoCardContent.ACCENT_FORMED, 0.0F));
        }

        int borderColor = scaleAlpha(BORDER_BASE, visibility);
        float border = 0.85F;
        fill(matrix, quads, 0, height - border, width, height, 0.0F, borderColor);
        fill(matrix, quads, 0, 1.6F, border, height - border, 0.0F, borderColor);
        fill(matrix, quads, width - border, 1.6F, width, height - border, 0.0F, borderColor);

        int cornerColor = withAlpha(accentRgb, 0.92F * visibility);
        float arm = 5.0F;
        float thick = 1.2F;
        fill(matrix, quads, 0, 0, arm, thick, 0.0F, cornerColor);
        fill(matrix, quads, 0, 0, thick, arm, 0.0F, cornerColor);
        fill(matrix, quads, width - arm, 0, width, thick, 0.0F, cornerColor);
        fill(matrix, quads, width - thick, 0, width, arm, 0.0F, cornerColor);
        fill(matrix, quads, 0, height - thick, arm, height, 0.0F, cornerColor);
        fill(matrix, quads, 0, height - arm, thick, height, 0.0F, cornerColor);
        fill(matrix, quads, width - arm, height - thick, width, height, 0.0F, cornerColor);
        fill(matrix, quads, width - thick, height - arm, width, height, 0.0F, cornerColor);

        float badgeW = badgeTextWidth + 14.0F;
        float badgeX = width - InfoCardContent.PAD_X - badgeW;
        float badgeY = InfoCardContent.PAD_Y - 1.5F;
        float badgeH = 11.0F;
        fill(
                matrix,
                quads,
                badgeX,
                badgeY,
                badgeX + badgeW,
                badgeY + badgeH,
                0.0F,
                withAlpha(accentRgb, 0.16F * visibility));
        fill(
                matrix,
                quads,
                badgeX,
                badgeY,
                badgeX + 1.5F,
                badgeY + badgeH,
                0.0F,
                withAlpha(accentRgb, 0.88F * visibility));
        fill(matrix, quads, badgeX + 4.2F, badgeY + 4.1F, badgeX + 7.0F, badgeY + 6.9F, 0.0F, cornerColor);

        float sepLeft = InfoCardContent.PAD_X;
        float sepRight = width - InfoCardContent.PAD_X;
        float accentEnd = Math.min(sepRight, sepLeft + TITLE_BAR_ACCENT_WIDTH);
        int titleSepY = layout.titleSepY();
        fill(
                matrix,
                quads,
                sepLeft,
                titleSepY,
                sepRight,
                titleSepY + 1.0F,
                0.0F,
                scaleAlpha(TITLE_SEPARATOR, visibility));
        fill(
                matrix,
                quads,
                sepLeft,
                titleSepY,
                accentEnd,
                titleSepY + 1.0F,
                0.0F,
                scaleAlpha(theme.accent(), visibility));
        fill(
                matrix,
                quads,
                sepLeft,
                titleSepY + 1.0F,
                accentEnd,
                titleSepY + 2.0F,
                0.0F,
                scaleAlpha(theme.accentShade(), visibility));

        if (!formed) {
            float barX = InfoCardContent.PAD_X;
            float barW = width - InfoCardContent.PAD_X * 2.0F;
            float barH = 3.2F;
            int progressBarY = layout.progressBarY();
            fill(
                    matrix,
                    quads,
                    barX,
                    progressBarY,
                    barX + barW,
                    progressBarY + barH,
                    0.0F,
                    scaleAlpha(TRACK_BG, visibility));
            float fillW = barW * Mth.clamp(smoothedCompletion, 0.0F, 1.0F);
            if (fillW > 0.4F) {
                fill(
                        matrix,
                        quads,
                        barX,
                        progressBarY,
                        barX + fillW,
                        progressBarY + barH,
                        0.0F,
                        withAlpha(accentRgb, 0.86F * visibility));
                float tipW = Math.min(2.2F, fillW);
                fill(
                        matrix,
                        quads,
                        barX + fillW - tipW,
                        progressBarY,
                        barX + fillW,
                        progressBarY + barH,
                        0.0F,
                        withAlpha(0xFFFFFF, 0.55F * visibility));
            }
            if (!layout.body().isEmpty()) {
                int bodyDividerY = layout.bodyDividerY();
                fill(
                        matrix,
                        quads,
                        InfoCardContent.PAD_X,
                        bodyDividerY,
                        width - InfoCardContent.PAD_X,
                        bodyDividerY + 0.75F,
                        0.0F,
                        scaleAlpha(DIVIDER_COLOR, visibility));
            }
        }

        if (!layout.body().isEmpty()) {
            int rowY = layout.bodyStartY();
            for (InfoCardContent.WrappedEntry entry : layout.body()) {
                if (entry.firstLine() && !entry.indent() && entry.bulletRgb() != 0) {
                    fill(
                            matrix,
                            quads,
                            InfoCardContent.PAD_X + 0.5F,
                            rowY + 2.6F,
                            InfoCardContent.PAD_X + 3.3F,
                            rowY + 5.4F,
                            0.0F,
                            withAlpha(entry.bulletRgb(), 0.94F * visibility));
                }
                rowY += entry.indent() ? InfoCardContent.SUB_LINE_HEIGHT : InfoCardContent.LINE_HEIGHT;
            }
        }
    }

    private static void renderCardText(
            PoseStack poseStack,
            MultiBufferSource.BufferSource buffers,
            Font font,
            InfoCardContent.Layout layout,
            boolean formed,
            float visibility) {
        Matrix4f textMatrix = poseStack.last().pose();

        int titleColor = withAlpha(layout.theme().titleColor(), visibility);
        int badgeColor = withAlpha(InfoCardContent.blendLight(layout.accentRgb(), 0.35F), visibility);
        font.drawInBatch(
                layout.title(),
                InfoCardContent.PAD_X,
                InfoCardContent.PAD_Y,
                titleColor,
                false,
                textMatrix,
                buffers,
                Font.DisplayMode.SEE_THROUGH,
                0,
                LightTexture.FULL_BRIGHT);

        float badgeTextX = layout.cardWidth() - InfoCardContent.PAD_X - font.width(layout.badge()) - 4.0F;
        font.drawInBatch(
                layout.badge(),
                badgeTextX,
                InfoCardContent.PAD_Y,
                badgeColor,
                false,
                textMatrix,
                buffers,
                Font.DisplayMode.SEE_THROUGH,
                0,
                LightTexture.FULL_BRIGHT);

        if (!formed) {
            font.drawInBatch(
                    layout.progressLine(),
                    InfoCardContent.PAD_X,
                    layout.progressStartY(),
                    withAlpha(InfoCardContent.TEXT_SECONDARY, visibility),
                    false,
                    textMatrix,
                    buffers,
                    Font.DisplayMode.SEE_THROUGH,
                    0,
                    LightTexture.FULL_BRIGHT);
        }

        int y = layout.bodyStartY();
        for (InfoCardContent.WrappedEntry entry : layout.body()) {
            int x = InfoCardContent.PAD_X + (entry.indent() ? 8 : 7);
            font.drawInBatch(
                    entry.text(),
                    x,
                    y,
                    withAlpha(entry.rgb(), visibility),
                    false,
                    textMatrix,
                    buffers,
                    Font.DisplayMode.SEE_THROUGH,
                    0,
                    LightTexture.FULL_BRIGHT);
            y += entry.indent() ? InfoCardContent.SUB_LINE_HEIGHT : InfoCardContent.LINE_HEIGHT;
        }
    }

    private static int withAlpha(int rgb, float alpha) {
        return (Mth.clamp(Math.round(alpha * 255.0F), 0, 255) << 24) | (rgb & 0xFFFFFF);
    }

    private static int scaleAlpha(int argb, float factor) {
        int baseAlpha = (argb >>> 24) & 0xFF;
        int scaled = Mth.clamp(Math.round(baseAlpha * factor), 0, 255);
        return (scaled << 24) | (argb & 0xFFFFFF);
    }

    private static void fill(
            Matrix4f matrix, VertexConsumer consumer, float x0, float y0, float x1, float y1, float z, int argb) {
        fillGradient(matrix, consumer, x0, y0, x1, y1, z, argb, argb);
    }

    private static void fillGradient(
            Matrix4f matrix,
            VertexConsumer consumer,
            float x0,
            float y0,
            float x1,
            float y1,
            float z,
            int topArgb,
            int bottomArgb) {
        int ta = (topArgb >>> 24) & 0xFF;
        int tr = (topArgb >> 16) & 0xFF;
        int tg = (topArgb >> 8) & 0xFF;
        int tb = topArgb & 0xFF;
        int ba = (bottomArgb >>> 24) & 0xFF;
        int br = (bottomArgb >> 16) & 0xFF;
        int bg = (bottomArgb >> 8) & 0xFF;
        int bb = bottomArgb & 0xFF;
        if (ta == 0 && ba == 0) {
            return;
        }
        consumer.vertex(matrix, x0, y1, z).color(br, bg, bb, ba).endVertex();
        consumer.vertex(matrix, x1, y1, z).color(br, bg, bb, ba).endVertex();
        consumer.vertex(matrix, x1, y0, z).color(tr, tg, tb, ta).endVertex();
        consumer.vertex(matrix, x0, y0, z).color(tr, tg, tb, ta).endVertex();
    }
}
