package com.murthinext.ae2pr.item.proto_terminal.multiblock;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.murthinext.ae2pr.api.machine.client.MachineStyleHook;
import com.murthinext.ae2pr.api.machine.multiblock.AbstractMultiblockControllerBlockEntity;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockControllerBlock;
import com.murthinext.ae2pr.api.multiblock.Mirror;
import com.murthinext.ae2pr.api.multiblock.MultiblockPattern;
import com.murthinext.ae2pr.api.multiblock.StructureDiagnostic;
import com.murthinext.ae2pr.api.multiblock.module.ModuleDefinition;
import com.murthinext.ae2pr.api.multiblock.module.ModuleInstance;
import com.murthinext.ae2pr.api.multiblock.module.ModuleSnapshot;
import com.murthinext.ae2pr.api.multiblock.module.ModuleType;
import com.murthinext.ae2pr.api.text.AmountText;
import com.murthinext.ae2pr.client.render.EnergyGeometryRenderer;
import com.murthinext.nextui.client.GuiTheme;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

@OnlyIn(Dist.CLIENT)
final class FloatingInfoCardRenderer extends RenderStateShard {

    private static final int MIN_CARD_WIDTH = 176;
    private static final int MAX_CARD_WIDTH = 244;
    private static final int PAD_X = 9;
    private static final int PAD_Y = 7;
    private static final int LINE_HEIGHT = 10;
    private static final int SUB_LINE_HEIGHT = 9;
    private static final int MAX_BODY_LINES = 8;
    private static final float CARD_SCALE_MULTIPLIER = 2.0F;
    private static final float TITLE_BAR_ACCENT_WIDTH = 14.0F;

    private static final int BG_TOP = 0xD60F1726;
    private static final int BG_BOTTOM = 0xDF080D18;
    private static final int BORDER_BASE = 0x8A557396;
    private static final int TITLE_SEPARATOR = 0xFF2C3A46;
    private static final int DIVIDER_COLOR = 0x425C7A9E;
    private static final int TRACK_BG = 0xB8182233;
    private static final int TEXT_SECONDARY = 0xC6D6E8;
    private static final int TEXT_MUTED = 0x879EB8;

    private static final int ACCENT_FORMED = 0x3CE2A4;
    private static final int ACCENT_GUIDING = 0x5EC2F2;
    private static final int ACCENT_WARNING = 0xFFB84D;
    private static final int ACCENT_ERROR = 0xFF6475;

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

    private record Entry(Component text, int rgb, boolean indent, int bulletRgb) {}

    private record WrappedEntry(
            FormattedCharSequence text, int rgb, boolean indent, int bulletRgb, boolean firstLine) {}

    private FloatingInfoCardRenderer() {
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
        int accent = accentColor(diagnostic, effectiveFormed);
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

        Font font = Minecraft.getInstance().font;
        GuiTheme theme = machineTheme(machine);
        Component machineName = machine.definition().block().getName();
        Component title = diagnostic.mirror() != Mirror.NONE
                ? Component.translatable("gui.ae2pr.proto_terminal.inspector.title.mirrored", machineName)
                : machineName;
        Component badge = Component.translatable(
                effectiveFormed
                        ? "gui.ae2pr.proto_terminal.inspector.status.formed"
                        : "gui.ae2pr.proto_terminal.inspector.status.unformed");
        Component progressLine = buildProgressLine(machine, diagnostic, effectiveFormed);

        List<Entry> rawEntries = effectiveFormed
                ? buildFormedEntries(level, controllerPos, machine, diagnostic)
                : buildUnformedEntries(diagnostic);

        int headerMinWidth = font.width(title) + font.width(badge) + 26;
        int contentMaxWidth = Math.max(headerMinWidth, font.width(progressLine) + 8);
        for (Entry entry : rawEntries) {
            int extra = entry.indent() ? 10 : 9;
            contentMaxWidth = Math.max(contentMaxWidth, font.width(entry.text()) + extra);
        }
        int innerWidth = Mth.clamp(contentMaxWidth, MIN_CARD_WIDTH - PAD_X * 2, MAX_CARD_WIDTH - PAD_X * 2);
        int cardWidth = innerWidth + PAD_X * 2;

        List<WrappedEntry> wrapped = wrapEntries(font, rawEntries, innerWidth);
        int bodyHeight = 0;
        for (WrappedEntry line : wrapped) {
            bodyHeight += line.indent() ? SUB_LINE_HEIGHT : LINE_HEIGHT;
        }

        // 卡片高度：标题区 + 标题色条 +（未成型进度条与分割线）+ 详情行
        int titleSepY = PAD_Y + 12;
        int progressStartY = titleSepY + 5;
        int progressBarY = progressStartY + 11;
        int bodyDividerY = progressBarY + 7;
        int bodyStartY = effectiveFormed ? (titleSepY + 6) : (wrapped.isEmpty() ? bodyDividerY : bodyDividerY + 5);
        int cardHeight = bodyStartY + bodyHeight + PAD_Y - 1;

        double dist = camPos.distanceTo(cardBase);
        if (dist < 0.25) {
            return;
        }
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
        poseStack.translate(-cardWidth * 0.5F, -cardHeight, 0.0F);

        Matrix4f matrix = poseStack.last().pose();
        VertexConsumer quads = buffers.getBuffer(CARD_QUADS);
        renderCardChrome(
                matrix,
                quads,
                cardWidth,
                cardHeight,
                font.width(badge),
                theme,
                accent,
                effectiveFormed,
                smoothedCompletion,
                visibility,
                formedFlash,
                titleSepY,
                progressBarY,
                bodyDividerY,
                bodyStartY,
                wrapped);
        buffers.endBatch(CARD_QUADS);

        if (Math.round(visibility * 255.0F) >= 5) {
            renderCardText(
                    poseStack,
                    buffers,
                    font,
                    cardWidth,
                    progressStartY,
                    bodyStartY,
                    title,
                    badge,
                    progressLine,
                    wrapped,
                    theme,
                    accent,
                    effectiveFormed,
                    visibility);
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
            int width,
            int height,
            int badgeTextWidth,
            GuiTheme theme,
            int accentRgb,
            boolean formed,
            float smoothedCompletion,
            float visibility,
            float formedFlash,
            int titleSepY,
            int progressBarY,
            int bodyDividerY,
            int bodyStartY,
            List<WrappedEntry> wrapped) {
        // 卡片主背景（纵向微渐变）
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

        // 顶部状态辉光细条 + 成型瞬间柔光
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
                    withAlpha(ACCENT_FORMED, 0.24F * formedFlash * visibility),
                    withAlpha(ACCENT_FORMED, 0.0F));
        }

        // 细边框
        int borderColor = scaleAlpha(BORDER_BASE, visibility);
        float border = 0.85F;
        fill(matrix, quads, 0, height - border, width, height, 0.0F, borderColor);
        fill(matrix, quads, 0, 1.6F, border, height - border, 0.0F, borderColor);
        fill(matrix, quads, width - border, 1.6F, width, height - border, 0.0F, borderColor);

        // 四角 L 型科技角标
        int cornerColor = withAlpha(accentRgb, 0.92F * visibility);
        float arm = 5.0F;
        float thick = 1.2F;
        // 左上 / 右上
        fill(matrix, quads, 0, 0, arm, thick, 0.0F, cornerColor);
        fill(matrix, quads, 0, 0, thick, arm, 0.0F, cornerColor);
        fill(matrix, quads, width - arm, 0, width, thick, 0.0F, cornerColor);
        fill(matrix, quads, width - thick, 0, width, arm, 0.0F, cornerColor);
        // 左下 / 右下
        fill(matrix, quads, 0, height - thick, arm, height, 0.0F, cornerColor);
        fill(matrix, quads, 0, height - arm, thick, height, 0.0F, cornerColor);
        fill(matrix, quads, width - arm, height - thick, width, height, 0.0F, cornerColor);
        fill(matrix, quads, width - thick, height - arm, width, height, 0.0F, cornerColor);

        // 右上角状态徽章底框
        float badgeW = badgeTextWidth + 14.0F;
        float badgeX = width - PAD_X - badgeW;
        float badgeY = PAD_Y - 1.5F;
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
        // 徽章状态点
        fill(matrix, quads, badgeX + 4.2F, badgeY + 4.1F, badgeX + 7.0F, badgeY + 6.9F, 0.0F, cornerColor);

        // 仿多方块主机 GUI 标题下方的主题色条（暗色底线 + 左侧亮色主条与阴影）
        float sepLeft = PAD_X;
        float sepRight = width - PAD_X;
        float accentEnd = Math.min(sepRight, sepLeft + TITLE_BAR_ACCENT_WIDTH);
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

        // 结构完成度进度条
        if (!formed) {
            float barX = PAD_X;
            float barW = width - PAD_X * 2.0F;
            float barH = 3.2F;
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
            if (!wrapped.isEmpty()) {
                fill(
                        matrix,
                        quads,
                        PAD_X,
                        bodyDividerY,
                        width - PAD_X,
                        bodyDividerY + 0.75F,
                        0.0F,
                        scaleAlpha(DIVIDER_COLOR, visibility));
            }
        }

        if (!wrapped.isEmpty()) {
            int rowY = bodyStartY;
            for (WrappedEntry entry : wrapped) {
                if (entry.firstLine() && !entry.indent() && entry.bulletRgb() != 0) {
                    fill(
                            matrix,
                            quads,
                            PAD_X + 0.5F,
                            rowY + 2.6F,
                            PAD_X + 3.3F,
                            rowY + 5.4F,
                            0.0F,
                            withAlpha(entry.bulletRgb(), 0.94F * visibility));
                }
                rowY += entry.indent() ? SUB_LINE_HEIGHT : LINE_HEIGHT;
            }
        }
    }

    private static void renderCardText(
            PoseStack poseStack,
            MultiBufferSource.BufferSource buffers,
            Font font,
            int cardWidth,
            int progressStartY,
            int bodyStartY,
            Component title,
            Component badge,
            Component progressLine,
            List<WrappedEntry> entries,
            GuiTheme theme,
            int accentRgb,
            boolean formed,
            float visibility) {
        Matrix4f textMatrix = poseStack.last().pose();

        int titleColor = withAlpha(theme.titleColor(), visibility);
        int badgeColor = withAlpha(blendLight(accentRgb, 0.35F), visibility);
        font.drawInBatch(
                title,
                PAD_X,
                PAD_Y,
                titleColor,
                false,
                textMatrix,
                buffers,
                Font.DisplayMode.SEE_THROUGH,
                0,
                LightTexture.FULL_BRIGHT);

        float badgeTextX = cardWidth - PAD_X - font.width(badge) - 4.0F;
        font.drawInBatch(
                badge,
                badgeTextX,
                PAD_Y,
                badgeColor,
                false,
                textMatrix,
                buffers,
                Font.DisplayMode.SEE_THROUGH,
                0,
                LightTexture.FULL_BRIGHT);

        if (!formed) {
            font.drawInBatch(
                    progressLine,
                    PAD_X,
                    progressStartY,
                    withAlpha(TEXT_SECONDARY, visibility),
                    false,
                    textMatrix,
                    buffers,
                    Font.DisplayMode.SEE_THROUGH,
                    0,
                    LightTexture.FULL_BRIGHT);
        }

        int y = bodyStartY;
        for (WrappedEntry entry : entries) {
            int x = PAD_X + (entry.indent() ? 8 : 7);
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
            y += entry.indent() ? SUB_LINE_HEIGHT : LINE_HEIGHT;
        }
    }

    private static GuiTheme machineTheme(MultiblockControllerBlock<?> machine) {
        return MachineStyleHook.isInstalled()
                ? MachineStyleHook.of(machine.definition()).theme()
                : GuiTheme.DEFAULT;
    }

    private static Component buildProgressLine(
            MultiblockControllerBlock<?> machine, StructureDiagnostic diagnostic, boolean formed) {
        if (formed) {
            return Component.empty();
        }
        MutableComponent line = Component.translatable(
                "gui.ae2pr.proto_terminal.inspector.progress",
                AmountText.exact(diagnostic.matchedCells()),
                AmountText.exact(diagnostic.totalCells()),
                AmountText.percent(diagnostic.completionRatio(), 0));
        MultiblockPattern pattern = machine.definition().structure().pattern();
        if (pattern.maxRepeatSlices() > pattern.minRepeatSlices()) {
            line.append(Component.literal(" · "))
                    .append(Component.translatable(
                            "gui.ae2pr.proto_terminal.inspector.slices", AmountText.exact(diagnostic.repeatSlices())));
        }
        return line;
    }

    private static List<Entry> buildFormedEntries(
            ClientLevel level,
            BlockPos controllerPos,
            MultiblockControllerBlock<?> machine,
            StructureDiagnostic diagnostic) {
        List<Entry> entries = new ArrayList<>();
        MultiblockPattern pattern = machine.definition().structure().pattern();
        if (pattern.maxRepeatSlices() > pattern.minRepeatSlices()) {
            entries.add(new Entry(
                    Component.translatable(
                            "gui.ae2pr.proto_terminal.inspector.formed.slices",
                            AmountText.exact(diagnostic.repeatSlices())),
                    TEXT_SECONDARY,
                    false,
                    ACCENT_FORMED));
        }
        if (level.getBlockEntity(controllerPos) instanceof AbstractMultiblockControllerBlockEntity controller) {
            ModuleSnapshot modules =
                    controller.getModules().modules().isEmpty() ? diagnostic.modules() : controller.getModules();
            appendModuleEntries(entries, modules);
            entries.add(buildControllerStateEntry(controller));
        } else {
            appendModuleEntries(entries, diagnostic.modules());
            entries.add(new Entry(
                    Component.translatable("gui.ae2pr.proto_terminal.inspector.formed.ready"),
                    TEXT_SECONDARY,
                    false,
                    ACCENT_FORMED));
        }
        return entries;
    }

    private static Entry buildControllerStateEntry(AbstractMultiblockControllerBlockEntity controller) {
        AbstractMultiblockControllerBlockEntity.Error error = controller.getError();
        if (error != AbstractMultiblockControllerBlockEntity.Error.NONE && error.key() != null) {
            return new Entry(
                    Component.translatable(
                            "gui.ae2pr.proto_terminal.inspector.state.error",
                            Component.translatable("gui.ae2pr.multiblock.error." + error.key())),
                    blendLight(ACCENT_ERROR, 0.22F),
                    false,
                    ACCENT_ERROR);
        }
        if (controller.isWorkPaused()) {
            return new Entry(
                    Component.translatable(
                            "gui.ae2pr.proto_terminal.inspector.state.normal",
                            Component.translatable("gui.ae2pr.multiblock.status.paused")),
                    blendLight(ACCENT_WARNING, 0.25F),
                    false,
                    ACCENT_WARNING);
        }
        if (controller.isRunning()) {
            return new Entry(
                    Component.translatable(
                            "gui.ae2pr.proto_terminal.inspector.state.normal",
                            Component.translatable("gui.ae2pr.multiblock.status.running")),
                    blendLight(ACCENT_FORMED, 0.25F),
                    false,
                    ACCENT_FORMED);
        }
        return new Entry(
                Component.translatable(
                        "gui.ae2pr.proto_terminal.inspector.state.normal",
                        Component.translatable("gui.ae2pr.multiblock.status.idle")),
                TEXT_SECONDARY,
                false,
                ACCENT_FORMED);
    }

    private static void appendModuleEntries(List<Entry> entries, ModuleSnapshot snapshot) {
        List<ModuleInstance> list = snapshot.modules();
        if (list.isEmpty()) {
            return;
        }
        Map<ModuleType, Map<Integer, Integer>> grouped = new LinkedHashMap<>();
        for (ModuleInstance instance : list) {
            ModuleDefinition definition = instance.definition();
            grouped.computeIfAbsent(definition.type(), ignored -> new LinkedHashMap<>())
                    .merge(definition.level(), 1, Integer::sum);
        }
        entries.add(new Entry(
                Component.translatable("gui.ae2pr.proto_terminal.inspector.formed.modules"),
                TEXT_SECONDARY,
                false,
                ACCENT_GUIDING));
        for (Map.Entry<ModuleType, Map<Integer, Integer>> typeEntry : grouped.entrySet()) {
            ModuleType type = typeEntry.getKey();
            List<Map.Entry<Integer, Integer>> levels =
                    new ArrayList<>(typeEntry.getValue().entrySet());
            levels.sort(Comparator.comparingInt(Map.Entry::getKey));
            for (Map.Entry<Integer, Integer> levelEntry : levels) {
                Component moduleLabel = Component.translatable(
                        "gui.ae2pr.proto_terminal.inspector.module.level",
                        Component.translatable(type.translationKey()),
                        AmountText.exact(levelEntry.getKey()));
                Component line = Component.translatable(
                        "gui.ae2pr.proto_terminal.inspector.module.count",
                        moduleLabel,
                        AmountText.exact(levelEntry.getValue()));
                entries.add(new Entry(line, TEXT_MUTED, true, 0));
            }
        }
    }

    private static List<Entry> buildUnformedEntries(StructureDiagnostic diagnostic) {
        List<Entry> entries = new ArrayList<>();

        if (diagnostic.unloadedCount() > 0) {
            entries.add(new Entry(
                    Component.translatable(
                            "gui.ae2pr.proto_terminal.inspector.reason.unloaded",
                            AmountText.exact(diagnostic.unloadedCount())),
                    blendLight(ACCENT_WARNING, 0.25F),
                    false,
                    ACCENT_WARNING));
        }

        int shownModuleConflicts = 0;
        for (StructureDiagnostic.ModuleViolation violation : diagnostic.moduleViolations()) {
            if (shownModuleConflicts++ >= 2) {
                break;
            }
            Component typeName = Component.translatable(violation.type().translationKey());
            if (violation.kind() == ModuleSnapshot.Conflict.Kind.TOO_MANY) {
                entries.add(new Entry(
                        Component.translatable(
                                "gui.ae2pr.proto_terminal.inspector.reason.module_too_many",
                                typeName,
                                AmountText.exact(violation.actual()),
                                AmountText.exact(violation.limit())),
                        blendLight(ACCENT_ERROR, 0.25F),
                        false,
                        ACCENT_ERROR));
            } else {
                entries.add(new Entry(
                        Component.translatable("gui.ae2pr.proto_terminal.inspector.reason.module_mixed", typeName),
                        blendLight(ACCENT_ERROR, 0.25F),
                        false,
                        ACCENT_ERROR));
                if (violation.firstBlock() != null && violation.conflictBlock() != null) {
                    entries.add(new Entry(
                            Component.translatable(
                                    "gui.ae2pr.proto_terminal.inspector.detail.module_mixed",
                                    violation.firstBlock().getName(),
                                    violation.conflictBlock().getName()),
                            TEXT_MUTED,
                            true,
                            0));
                }
            }
        }

        int shownCountViolations = 0;
        for (StructureDiagnostic.CountViolation violation : diagnostic.countViolations()) {
            if (shownCountViolations >= 2) {
                break;
            }
            Component blockName = violation.subjectBlock() != null
                    ? violation.subjectBlock().getName()
                    : Component.translatable("gui.ae2pr.proto_terminal.inspector.unknown_block");
            if (violation.kind() == StructureDiagnostic.CountViolation.Kind.TOO_MANY) {
                shownCountViolations++;
                entries.add(new Entry(
                        Component.translatable(
                                "gui.ae2pr.proto_terminal.inspector.reason.count_too_many",
                                blockName,
                                AmountText.exact(violation.actual()),
                                AmountText.exact(violation.limit())),
                        blendLight(ACCENT_ERROR, 0.25F),
                        false,
                        ACCENT_ERROR));
            } else if (shouldDisplayTooFew(diagnostic, violation)) {
                shownCountViolations++;
                entries.add(new Entry(
                        Component.translatable(
                                "gui.ae2pr.proto_terminal.inspector.reason.count_too_few",
                                blockName,
                                AmountText.exact(violation.actual()),
                                AmountText.exact(violation.limit())),
                        blendLight(ACCENT_WARNING, 0.25F),
                        false,
                        ACCENT_WARNING));
            }
        }

        if (diagnostic.wrongBlockCount() > 0) {
            entries.add(new Entry(
                    Component.translatable(
                            "gui.ae2pr.proto_terminal.inspector.reason.wrong_block",
                            AmountText.exact(diagnostic.wrongBlockCount())),
                    blendLight(ACCENT_ERROR, 0.25F),
                    false,
                    ACCENT_ERROR));
            StructureDiagnostic.CellDiagnostic sample =
                    firstCell(diagnostic, StructureDiagnostic.CellStatus.WRONG_BLOCK);
            if (sample != null) {
                Component expected = sample.expectedBlock() != null
                        ? sample.expectedBlock().getName()
                        : Component.translatable("gui.ae2pr.proto_terminal.inspector.unknown_block");
                entries.add(new Entry(
                        Component.translatable(
                                "gui.ae2pr.proto_terminal.inspector.detail.wrong_block",
                                formatCoords(sample.pos()),
                                sample.actualState().getBlock().getName(),
                                expected),
                        TEXT_MUTED,
                        true,
                        0));
            }
        }

        if (diagnostic.wrongOrientationCount() > 0) {
            entries.add(new Entry(
                    Component.translatable(
                            "gui.ae2pr.proto_terminal.inspector.reason.wrong_orientation",
                            AmountText.exact(diagnostic.wrongOrientationCount())),
                    blendLight(ACCENT_WARNING, 0.25F),
                    false,
                    ACCENT_WARNING));
            StructureDiagnostic.CellDiagnostic sample =
                    firstCell(diagnostic, StructureDiagnostic.CellStatus.WRONG_ORIENTATION);
            if (sample != null) {
                entries.add(new Entry(
                        Component.translatable(
                                "gui.ae2pr.proto_terminal.inspector.detail.position_block",
                                formatCoords(sample.pos()),
                                sample.actualState().getBlock().getName()),
                        TEXT_MUTED,
                        true,
                        0));
            }
        }

        if (diagnostic.pipeDisconnectedCount() > 0) {
            entries.add(new Entry(
                    Component.translatable(
                            "gui.ae2pr.proto_terminal.inspector.reason.pipe_disconnected",
                            AmountText.exact(diagnostic.pipeDisconnectedCount())),
                    blendLight(ACCENT_WARNING, 0.25F),
                    false,
                    ACCENT_WARNING));
            StructureDiagnostic.CellDiagnostic sample =
                    firstCell(diagnostic, StructureDiagnostic.CellStatus.PIPE_DISCONNECTED);
            if (sample != null) {
                entries.add(new Entry(
                        Component.translatable(
                                "gui.ae2pr.proto_terminal.inspector.detail.position_block",
                                formatCoords(sample.pos()),
                                sample.actualState().getBlock().getName()),
                        TEXT_MUTED,
                        true,
                        0));
            }
        }

        if (diagnostic.missingCount() > 0) {
            entries.add(new Entry(
                    Component.translatable(
                            "gui.ae2pr.proto_terminal.inspector.reason.missing",
                            AmountText.exact(diagnostic.missingCount())),
                    blendLight(ACCENT_GUIDING, 0.25F),
                    false,
                    ACCENT_GUIDING));
            Component materials = summarizeMissingBlocks(diagnostic);
            if (materials != null) {
                entries.add(new Entry(materials, TEXT_MUTED, true, 0));
            }
        }
        return entries;
    }

    // 仅在缺失方块填满后仍不足，或已无缺失方块时提示数量下限不足，避免空地预览时冗余刷屏
    private static boolean shouldDisplayTooFew(
            StructureDiagnostic diagnostic, StructureDiagnostic.CountViolation violation) {
        if (diagnostic.missingCount() == 0) {
            return true;
        }
        Block subject = violation.subjectBlock();
        if (subject == null) {
            return false;
        }
        int potential = violation.actual();
        for (StructureDiagnostic.CellDiagnostic cell : diagnostic.cells()) {
            if (cell.status() == StructureDiagnostic.CellStatus.MISSING
                    && cell.predicate().previewBlocks().contains(subject)) {
                potential++;
            }
        }
        return potential < violation.limit();
    }

    @Nullable
    private static StructureDiagnostic.CellDiagnostic firstCell(
            StructureDiagnostic diagnostic, StructureDiagnostic.CellStatus status) {
        for (StructureDiagnostic.CellDiagnostic cell : diagnostic.cells()) {
            if (cell.status() == status) {
                return cell;
            }
        }
        return null;
    }

    @Nullable
    private static Component summarizeMissingBlocks(StructureDiagnostic diagnostic) {
        Map<Block, Integer> counts = new LinkedHashMap<>();
        for (StructureDiagnostic.CellDiagnostic cell : diagnostic.cells()) {
            if (cell.status() == StructureDiagnostic.CellStatus.MISSING && cell.expectedBlock() != null) {
                counts.merge(cell.expectedBlock(), 1, Integer::sum);
            }
        }
        if (counts.isEmpty()) {
            return null;
        }
        List<Map.Entry<Block, Integer>> sorted = new ArrayList<>(counts.entrySet());
        sorted.sort(Comparator.<Map.Entry<Block, Integer>>comparingInt(Map.Entry::getValue)
                .reversed());
        MutableComponent summary = Component.empty();
        int shown = Math.min(3, sorted.size());
        for (int i = 0; i < shown; i++) {
            if (i > 0) {
                summary.append(Component.literal(" · "));
            }
            Map.Entry<Block, Integer> entry = sorted.get(i);
            summary.append(Component.translatable(
                    "gui.ae2pr.amount.count_named", entry.getKey().getName(), AmountText.exact(entry.getValue())));
        }
        if (sorted.size() > shown) {
            summary.append(Component.translatable(
                    "gui.ae2pr.proto_terminal.inspector.missing_more", AmountText.exact(sorted.size() - shown)));
        }
        return summary;
    }

    private static List<WrappedEntry> wrapEntries(Font font, List<Entry> entries, int innerWidth) {
        List<WrappedEntry> result = new ArrayList<>();
        for (Entry entry : entries) {
            if (result.size() >= MAX_BODY_LINES) {
                break;
            }
            int maxWidth = Math.max(40, innerWidth - (entry.indent() ? 8 : 7));
            List<FormattedCharSequence> lines = font.split(entry.text(), maxWidth);
            int limit = Math.min(lines.size(), entry.indent() ? 2 : 1);
            for (int i = 0; i < limit && result.size() < MAX_BODY_LINES; i++) {
                result.add(new WrappedEntry(lines.get(i), entry.rgb(), entry.indent(), entry.bulletRgb(), i == 0));
            }
        }
        return result;
    }

    private static String formatCoords(BlockPos pos) {
        return pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
    }

    private static int accentColor(StructureDiagnostic diagnostic, boolean formed) {
        if (formed) {
            return ACCENT_FORMED;
        }
        if (diagnostic.hasCriticalErrors()) {
            return ACCENT_ERROR;
        }
        if (diagnostic.hasBlockingErrors()) {
            return ACCENT_WARNING;
        }
        return ACCENT_GUIDING;
    }

    private static int blendLight(int rgb, float amount) {
        int r = Math.round(Mth.lerp(amount, (rgb >> 16) & 0xFF, 255));
        int g = Math.round(Mth.lerp(amount, (rgb >> 8) & 0xFF, 255));
        int b = Math.round(Mth.lerp(amount, rgb & 0xFF, 255));
        return (r << 16) | (g << 8) | b;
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
