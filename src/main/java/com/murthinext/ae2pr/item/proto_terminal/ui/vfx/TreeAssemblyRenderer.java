package com.murthinext.ae2pr.item.proto_terminal.ui.vfx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.murthinext.ae2pr.api.util.ColorUtils;
import com.murthinext.ae2pr.api.util.MathUtils;
import com.murthinext.ae2pr.item.proto_terminal.ui.graphics.ShapeRenderer;
import com.murthinext.ae2pr.item.proto_terminal.ui.graphics.TerminalPanel;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;

// 剧情树碎片汇聚特效渲染器
@OnlyIn(Dist.CLIENT)
public final class TreeAssemblyRenderer {

    private static final int HOLO_CYAN = 0xFF5CE8FF;
    private static final int FLASH_WHITE = 0xFFDDF6FF;
    private static final int FLYING_FILL = 0xFF0E2440;
    private static final int LOCKED_FLYING_FILL = 0xFF0A1424;
    private static final long WELD_FLASH_DURATION = 95;
    private static final long GLITCH_TEAR_DURATION = 70;

    private TreeAssemblyRenderer() {}

    public static void renderNodeAssembly(
            GuiGraphics graphics,
            TreeAssembly.NodePlan plan,
            float targetX,
            float targetY,
            int nodeWidth,
            int nodeHeight,
            float zoom,
            boolean locked,
            long elapsed,
            float left,
            float top,
            float right,
            float bottom,
            float fringe) {
        if (elapsed < plan.firstStart()) {
            return;
        }
        float pad = 18.0F * zoom + fringe;
        if (targetX + nodeWidth * zoom + pad < left
                || targetX + plan.minDx() * zoom - pad >= right
                || targetY + (nodeHeight + plan.maxDy()) * zoom + pad < top
                || targetY + plan.minDy() * zoom - pad >= bottom) {
            return;
        }
        float slope = TerminalPanel.EDGE_SLOPE;
        float nodeSlant = TerminalPanel.slant(nodeHeight);
        float span = nodeWidth - nodeSlant;
        int trailTint = locked ? TerminalPanel.LOCKED_ACCENT : HOLO_CYAN;
        int ghostTint = locked ? TerminalPanel.LOCKED_ACCENT : HOLO_CYAN;
        int baseFill = locked ? TerminalPanel.LOCKED_PANEL : TerminalPanel.PANEL;
        int flyFill = locked ? LOCKED_FLYING_FILL : FLYING_FILL;
        int baseBorder = locked ? TerminalPanel.LOCKED_BORDER : TerminalPanel.BORDER;
        int brightBorder = locked ? TerminalPanel.LOCKED_ACCENT : HOLO_CYAN;

        graphics.pose().pushPose();
        graphics.pose().translate(targetX, targetY, 0);
        graphics.pose().scale(zoom, zoom, 1);
        try {
            // 第一层：碎片速度拖尾与伴飞能量微粒
            TerminalPanel.batch(graphics, () -> {
                Matrix4f matrix = graphics.pose().last().pose();
                VertexConsumer vertices = graphics.bufferSource().getBuffer(RenderType.gui());
                for (TreeAssembly.Shard shard : plan.shards()) {
                    float progress = TreeAssembly.progress(elapsed, shard.start(), TreeAssembly.SHARD_DURATION);
                    if (progress <= 0.05F || progress >= 1.0F) {
                        continue;
                    }
                    float opacity = TreeAssembly.opacity(progress);
                    float speed = TreeAssembly.speed(progress);
                    float remaining = 1.0F - TreeAssembly.motion(progress);
                    float tailScale = speed * remaining * 0.65F;
                    if (tailScale < 0.015F) {
                        continue;
                    }
                    float cu = (shard.u0() + shard.u1()) * 0.5F;
                    float cv = (shard.v0() + shard.v1()) * 0.5F;
                    float cx = nodeSlant + cu - slope * cv + shard.dx() * remaining;
                    float cy = cv + shard.dy() * remaining;
                    float tailX = cx + shard.dx() * tailScale;
                    float tailY = cy + shard.dy() * tailScale;
                    float bandWidth = Math.min(shard.v1() - shard.v0(), shard.u1() - shard.u0()) * 0.48F;
                    float trailAlpha = opacity * speed * (locked ? 0.24F : 0.42F);
                    taperedStreak(vertices, matrix, cx, cy, tailX, tailY, bandWidth, trailTint, trailAlpha);
                }
                for (TreeAssembly.Spark spark : plan.sparks()) {
                    float progress = TreeAssembly.progress(elapsed, spark.start(), TreeAssembly.SHARD_DURATION);
                    if (progress <= 0.02F || progress >= 1.0F) {
                        continue;
                    }
                    float fadeIn = TreeAssembly.opacity(progress);
                    float fadeOut = 1.0F - Mth.clamp((progress - 0.82F) / 0.18F, 0.0F, 1.0F);
                    float alpha = fadeIn * fadeOut * (locked ? 0.45F : 0.88F);
                    if (alpha < 4.0F / 255.0F) {
                        continue;
                    }
                    float remaining = 1.0F - TreeAssembly.motion(progress);
                    float speed = TreeAssembly.speed(progress);
                    float sx = spark.targetX() + spark.dx() * remaining;
                    float sy = spark.targetY() + spark.dy() * remaining;
                    int color = spark.bright() && !locked ? FLASH_WHITE : trailTint;
                    float tailX = sx + spark.dx() * speed * 0.22F;
                    float tailY = sy + spark.dy() * speed * 0.22F;
                    taperedStreak(vertices, matrix, sx, sy, tailX, tailY, spark.height() * 0.85F, color, alpha * 0.55F);
                    rotatedQuad(
                            vertices,
                            matrix,
                            sx,
                            sy,
                            spark.width(),
                            spark.height(),
                            (float) Math.atan2(-spark.dy(), -spark.dx()),
                            ColorUtils.withAlpha(color, alpha));
                }
            });

            // 第二层：已锁定碎片的无缝底板填充与外轮廓边框
            TerminalPanel.batch(graphics, () -> {
                Matrix4f matrix = graphics.pose().last().pose();
                VertexConsumer vertices = graphics.bufferSource().getBuffer(RenderType.gui());
                for (TreeAssembly.Shard shard : plan.shards()) {
                    if (elapsed < shard.start() + TreeAssembly.SHARD_DURATION) {
                        continue;
                    }
                    float padLeft = shard.u0() > 0.01F ? 0.35F : 0.0F;
                    float padRight = shard.u1() < span - 0.01F ? 0.35F : 0.0F;
                    float padTop = shard.v0() > 0.01F ? 0.35F : 0.0F;
                    float padBottom = shard.v1() < nodeHeight - 0.01F ? 0.35F : 0.0F;
                    float u0 = shard.u0() - padLeft;
                    float u1 = shard.u1() + padRight;
                    float v0 = shard.v0() - padTop;
                    float v1 = shard.v1() + padBottom;
                    slantedQuad(
                            vertices,
                            matrix,
                            nodeSlant + u0 - slope * v0,
                            v0,
                            u1 - u0,
                            v1 - v0,
                            (v1 - v0) * slope,
                            baseFill);
                }
            });

            // 第三层：已锁定碎片的外边缘描边 + 飞行中碎片的全息残影与本体
            TerminalPanel.batch(graphics, () -> {
                for (TreeAssembly.Shard shard : plan.shards()) {
                    float progress = TreeAssembly.progress(elapsed, shard.start(), TreeAssembly.SHARD_DURATION);
                    if (progress <= 0.0F) {
                        continue;
                    }
                    if (progress >= 1.0F) {
                        drawLockedOuterEdges(graphics, shard, span, nodeHeight, nodeSlant, slope, baseBorder);
                        continue;
                    }
                    float opacity = TreeAssembly.opacity(progress);
                    if (opacity < 4.0F / 255.0F) {
                        continue;
                    }
                    float motion = TreeAssembly.motion(progress);
                    float remaining = 1.0F - motion;
                    float scale = Mth.lerp(motion, 0.84F, 1.0F);
                    float shardSpan = (shard.u1() - shard.u0()) * scale;
                    float shardH = (shard.v1() - shard.v0()) * scale;
                    float shardSlant = shardH * slope;
                    float cu = (shard.u0() + shard.u1()) * 0.5F;
                    float cv = (shard.v0() + shard.v1()) * 0.5F;
                    float centerX = nodeSlant + cu - slope * cv + shard.dx() * remaining;
                    float centerY = cv + shard.dy() * remaining;
                    float angle = shard.angle() * remaining;
                    float panelWidth = shardSpan + shardSlant;

                    float ghostAlpha = opacity * (1.0F - motion) * (locked ? 0.22F : 0.42F);
                    if (ghostAlpha >= 4.0F / 255.0F) {
                        float ghostShift = 0.085F + TreeAssembly.speed(progress) * 0.075F;
                        drawRotatedShardPanel(
                                graphics,
                                centerX + shard.dx() * ghostShift,
                                centerY + shard.dy() * ghostShift,
                                panelWidth,
                                shardH,
                                shardSlant,
                                angle * 1.18F,
                                0,
                                ColorUtils.withAlpha(ghostTint, ghostAlpha));
                    }

                    int fill = ColorUtils.withAlpha(ColorUtils.blendOpaque(flyFill, baseFill, motion), opacity);
                    int border = ColorUtils.withAlpha(
                            ColorUtils.blendOpaque(brightBorder, baseBorder, motion * 0.65F), opacity);
                    drawRotatedShardPanel(
                            graphics, centerX, centerY, panelWidth, shardH, shardSlant, angle, fill, border);
                }
            });

            // 第四层：碎片拼合瞬间的焊缝高光闪光
            TerminalPanel.batch(graphics, () -> {
                Matrix4f matrix = graphics.pose().last().pose();
                VertexConsumer vertices = graphics.bufferSource().getBuffer(RenderType.gui());
                for (TreeAssembly.Shard shard : plan.shards()) {
                    long lockAge = elapsed - (shard.start() + TreeAssembly.SHARD_DURATION);
                    if (lockAge < 0 || lockAge >= WELD_FLASH_DURATION) {
                        continue;
                    }
                    float decay = 1.0F - lockAge / (float) WELD_FLASH_DURATION;
                    float flash = decay * decay;
                    float w = shard.u1() - shard.u0();
                    float h = shard.v1() - shard.v0();
                    float x0 = nodeSlant + shard.u0() - slope * shard.v0();
                    float y0 = shard.v0();
                    int flashFill =
                            ColorUtils.withAlpha(locked ? TerminalPanel.LOCKED_ACCENT : FLASH_WHITE, flash * 0.28F);
                    slantedQuad(vertices, matrix, x0, y0, w, h, h * slope, flashFill);
                    int seamColor =
                            ColorUtils.withAlpha(locked ? TerminalPanel.LOCKED_ACCENT : FLASH_WHITE, flash * 0.72F);
                    // 沿水平拼接缝绘制瞬间电弧高光
                    float seamV = shard.upper() ? shard.v1() : shard.v0();
                    if (seamV > 0.01F && seamV < nodeHeight - 0.01F) {
                        float seamX = nodeSlant + shard.u0() - slope * seamV;
                        edgeGlow(vertices, matrix, seamX, seamV, seamX + w, seamV, 2.2F, seamColor);
                    }
                }
            });
        } finally {
            graphics.pose().popPose();
        }
    }

    public static void renderNodeLockOverlay(
            GuiGraphics graphics,
            TreeAssembly.NodePlan plan,
            float targetX,
            float targetY,
            int nodeWidth,
            int nodeHeight,
            float zoom,
            boolean locked,
            long elapsed,
            float left,
            float top,
            float right,
            float bottom) {
        long lockAge = elapsed - plan.lockTime();
        if (lockAge < 0 || lockAge >= TreeAssembly.LOCK_FLASH_DURATION) {
            return;
        }
        float pad = 8.0F * zoom;
        if (targetX + nodeWidth * zoom + pad < left
                || targetX - pad >= right
                || targetY + nodeHeight * zoom + pad < top
                || targetY - pad >= bottom) {
            return;
        }
        float t = lockAge / (float) TreeAssembly.LOCK_FLASH_DURATION;
        float pulse = (1.0F - t) * (1.0F - t);
        float slope = TerminalPanel.EDGE_SLOPE;
        float slant = TerminalPanel.slant(nodeHeight);
        float span = nodeWidth - slant;

        graphics.pose().pushPose();
        graphics.pose().translate(targetX, targetY, 0);
        graphics.pose().scale(zoom, zoom, 1);
        try {
            TerminalPanel.batch(graphics, () -> {
                Matrix4f matrix = graphics.pose().last().pose();
                VertexConsumer vertices = graphics.bufferSource().getBuffer(RenderType.gui());
                // 从左向右扫过的斜切高光束
                float sweepCenter = Mth.lerp(MathUtils.easeOutCubic(t), -26.0F, span + 26.0F);
                float halfWidth = 24.0F;
                float peakAlpha = (1.0F - t) * (locked ? 0.22F : 0.44F);
                int sheenColor = locked ? TerminalPanel.LOCKED_ACCENT : FLASH_WHITE;
                renderSheenStrip(
                        vertices,
                        matrix,
                        sweepCenter - halfWidth,
                        sweepCenter,
                        0.0F,
                        peakAlpha,
                        span,
                        nodeHeight,
                        slant,
                        slope,
                        sheenColor);
                renderSheenStrip(
                        vertices,
                        matrix,
                        sweepCenter,
                        sweepCenter + halfWidth,
                        peakAlpha,
                        0.0F,
                        span,
                        nodeHeight,
                        slant,
                        slope,
                        sheenColor);

                // 外轮廓能量光晕脉冲
                int glowColor = ColorUtils.withAlpha(
                        locked ? TerminalPanel.LOCKED_ACCENT : HOLO_CYAN, pulse * (locked ? 0.22F : 0.36F));
                float radius = 3.2F + pulse * 3.0F;
                edgeGlow(vertices, matrix, slant, 0, nodeWidth, 0, radius, glowColor);
                edgeGlow(vertices, matrix, 0, nodeHeight, span, nodeHeight, radius, glowColor);
                edgeGlow(vertices, matrix, slant, 0, 0, nodeHeight, radius, glowColor);
                edgeGlow(vertices, matrix, nodeWidth, 0, span, nodeHeight, radius, glowColor);

                // 锁定瞬间的轻量化数字扫描闪烁线
                if (lockAge < GLITCH_TEAR_DURATION) {
                    float tearDecay = 1.0F - lockAge / (float) GLITCH_TEAR_DURATION;
                    float tearAlpha = tearDecay * tearDecay * (locked ? 0.35F : 0.72F);
                    int tearColor = ColorUtils.withAlpha(locked ? TerminalPanel.LOCKED_ACCENT : HOLO_CYAN, tearAlpha);
                    float y1 = 8.0F + (plan.hash() & 7) * 2.0F;
                    float y2 = nodeHeight - 9.0F - ((plan.hash() >>> 3) & 7) * 1.5F;
                    float w1 = span * (0.32F + tearDecay * 0.28F);
                    float u1 = Mth.lerp(1.0F - tearDecay, 6.0F, span - w1 - 6.0F);
                    slantedQuad(vertices, matrix, slant + u1 - slope * y1, y1, w1, 1.2F, 1.2F * slope, tearColor);
                    float w2 = span * (0.24F + tearDecay * 0.22F);
                    float u2 = Mth.lerp(tearDecay, 8.0F, span - w2 - 8.0F);
                    slantedQuad(vertices, matrix, slant + u2 - slope * y2, y2, w2, 1.0F, slope, tearColor);
                }
            });

            TerminalPanel.batch(
                    graphics,
                    () -> TerminalPanel.outline(
                            graphics,
                            0,
                            0,
                            nodeWidth,
                            nodeHeight,
                            slant,
                            ColorUtils.withAlpha(locked ? TerminalPanel.LOCKED_ACCENT : FLASH_WHITE, pulse * 0.82F)));
        } finally {
            graphics.pose().popPose();
        }
    }

    public static void renderSegmentTrail(
            GuiGraphics graphics,
            float x1,
            float y1,
            float x2,
            float y2,
            TreeAssembly.SegmentFragment fragment,
            float zoom,
            float lineWidth,
            long elapsed,
            float left,
            float top,
            float right,
            float bottom,
            float lineMargin) {
        float progress = TreeAssembly.progress(elapsed, fragment.start(), TreeAssembly.SEGMENT_DURATION);
        if (progress <= 0.0F) {
            return;
        }
        Matrix4f matrix = graphics.pose().last().pose();
        VertexConsumer vertices = graphics.bufferSource().getBuffer(RenderType.gui());
        if (progress < 1.0F) {
            float opacity = TreeAssembly.opacity(progress);
            float speed = TreeAssembly.speed(progress);
            float remaining = 1.0F - TreeAssembly.motion(progress);
            float tailFactor = speed * remaining * 0.58F;
            if (tailFactor < 0.015F) {
                return;
            }
            float midX = (x1 + x2) * 0.5F + fragment.dx() * zoom * remaining;
            float midY = (y1 + y2) * 0.5F + fragment.dy() * zoom * remaining;
            float halfX = (x2 - x1) * 0.5F;
            float halfY = (y2 - y1) * 0.5F;
            float angle = fragment.angle() * remaining;
            float cos = Mth.cos(angle);
            float sin = Mth.sin(angle);
            float rx = halfX * cos - halfY * sin;
            float ry = halfX * sin + halfY * cos;
            float ax1 = midX - rx;
            float ay1 = midY - ry;
            float ax2 = midX + rx;
            float ay2 = midY + ry;
            float tailMidX = midX + fragment.dx() * zoom * tailFactor;
            float tailMidY = midY + fragment.dy() * zoom * tailFactor;
            float tailAngle = fragment.angle() * Math.min(1.0F, remaining + tailFactor);
            float tailCos = Mth.cos(tailAngle);
            float tailSin = Mth.sin(tailAngle);
            float trx = halfX * tailCos - halfY * tailSin;
            float tryY = halfX * tailSin + halfY * tailCos;
            float tx1 = tailMidX - trx;
            float ty1 = tailMidY - tryY;
            float tx2 = tailMidX + trx;
            float ty2 = tailMidY + tryY;
            float minX = Math.min(Math.min(ax1, ax2), Math.min(tx1, tx2));
            float maxX = Math.max(Math.max(ax1, ax2), Math.max(tx1, tx2));
            float minY = Math.min(Math.min(ay1, ay2), Math.min(ty1, ty2));
            float maxY = Math.max(Math.max(ay1, ay2), Math.max(ty1, ty2));
            if (maxY + lineMargin < top
                    || minY - lineMargin >= bottom
                    || maxX + lineMargin < left
                    || minX - lineMargin >= right) {
                return;
            }
            int headColor = ColorUtils.withAlpha(HOLO_CYAN, opacity * speed * 0.42F);
            int tailColor = ColorUtils.stripAlpha(headColor);
            float cross = (ax2 - ax1) * (ty2 - ay1) - (ay2 - ay1) * (tx2 - ax1);
            if (cross < 0.0F) {
                vertex(vertices, matrix, ax1, ay1, headColor);
                vertex(vertices, matrix, ax2, ay2, headColor);
                vertex(vertices, matrix, tx2, ty2, tailColor);
                vertex(vertices, matrix, tx1, ty1, tailColor);
            } else {
                vertex(vertices, matrix, ax2, ay2, headColor);
                vertex(vertices, matrix, ax1, ay1, headColor);
                vertex(vertices, matrix, tx1, ty1, tailColor);
                vertex(vertices, matrix, tx2, ty2, tailColor);
            }
            return;
        }
        long lockAge = elapsed - (fragment.start() + TreeAssembly.SEGMENT_DURATION);
        if (lockAge < 0 || lockAge >= TreeAssembly.SEGMENT_FLASH_DURATION) {
            return;
        }
        float flashPad = lineMargin + 6.0F * zoom;
        if (Math.max(y1, y2) + flashPad < top
                || Math.min(y1, y2) - flashPad >= bottom
                || Math.max(x1, x2) + flashPad < left
                || Math.min(x1, x2) - flashPad >= right) {
            return;
        }
        float decay = 1.0F - lockAge / (float) TreeAssembly.SEGMENT_FLASH_DURATION;
        float flash = decay * decay;
        edgeGlow(
                vertices,
                matrix,
                x1,
                y1,
                x2,
                y2,
                lineWidth + 2.4F * zoom * flash,
                ColorUtils.withAlpha(HOLO_CYAN, flash * 0.48F));
        // 接头处的十字焊点微光
        float reach = (2.6F + 3.8F * flash) * zoom;
        float thickness = Math.max(0.75F, 0.9F * zoom);
        int sparkColor = ColorUtils.withAlpha(FLASH_WHITE, flash * 0.85F);
        int sparkFade = ColorUtils.stripAlpha(sparkColor);
        crossSpark(vertices, matrix, x2, y2, reach, thickness, sparkColor, sparkFade);
    }

    public static void renderSegmentCore(
            GuiGraphics graphics,
            float x1,
            float y1,
            float x2,
            float y2,
            TreeAssembly.SegmentFragment fragment,
            float zoom,
            float lineWidth,
            int settledColor,
            long elapsed,
            float left,
            float top,
            float right,
            float bottom,
            float lineMargin) {
        float progress = TreeAssembly.progress(elapsed, fragment.start(), TreeAssembly.SEGMENT_DURATION);
        float opacity = TreeAssembly.opacity(progress);
        if (opacity < 4.0F / 255.0F) {
            return;
        }
        float motion = TreeAssembly.motion(progress);
        float remaining = 1.0F - motion;
        float ax1;
        float ay1;
        float ax2;
        float ay2;
        if (remaining > 0.0F) {
            float midX = (x1 + x2) * 0.5F + fragment.dx() * zoom * remaining;
            float midY = (y1 + y2) * 0.5F + fragment.dy() * zoom * remaining;
            float halfX = (x2 - x1) * 0.5F;
            float halfY = (y2 - y1) * 0.5F;
            float angle = fragment.angle() * remaining;
            float cos = Mth.cos(angle);
            float sin = Mth.sin(angle);
            float rx = halfX * cos - halfY * sin;
            float ry = halfX * sin + halfY * cos;
            ax1 = midX - rx;
            ay1 = midY - ry;
            ax2 = midX + rx;
            ay2 = midY + ry;
        } else {
            ax1 = x1;
            ay1 = y1;
            ax2 = x2;
            ay2 = y2;
        }
        if (Math.max(ay1, ay2) + lineMargin < top
                || Math.min(ay1, ay2) - lineMargin >= bottom
                || Math.max(ax1, ax2) + lineMargin < left
                || Math.min(ax1, ax2) - lineMargin >= right) {
            return;
        }
        int tint;
        if (progress < 1.0F) {
            tint = ColorUtils.blendOpaque(HOLO_CYAN, settledColor, motion * 0.72F);
        } else {
            long lockAge = elapsed - (fragment.start() + TreeAssembly.SEGMENT_DURATION);
            float flash = lockAge >= 0 && lockAge < TreeAssembly.SEGMENT_FLASH_DURATION
                    ? 1.0F - lockAge / (float) TreeAssembly.SEGMENT_FLASH_DURATION
                    : 0.0F;
            tint = ColorUtils.blendOpaque(settledColor, FLASH_WHITE, flash * flash * 0.65F);
        }
        TerminalPanel.line(graphics, ax1, ay1, ax2, ay2, ColorUtils.withAlpha(tint, opacity), lineWidth);
    }

    private static void drawRotatedShardPanel(
            GuiGraphics graphics,
            float centerX,
            float centerY,
            float width,
            float height,
            float slant,
            float angle,
            int fill,
            int border) {
        graphics.pose().pushPose();
        graphics.pose().translate(centerX, centerY, 0);
        if (Math.abs(angle) > 1.0E-4F) {
            graphics.pose().mulPose(Axis.ZP.rotation(angle));
        }
        try {
            drawShardPanel(graphics, -width * 0.5F, -height * 0.5F, width, height, slant, fill, border);
        } finally {
            graphics.pose().popPose();
        }
    }

    private static void drawShardPanel(
            GuiGraphics graphics, float x, float y, float width, float height, float slant, int fill, int border) {
        if (width <= slant || height <= 0 || (fill | border) >>> 24 == 0) {
            return;
        }
        if (ShapeRenderer.isReady()) {
            ShapeRenderer.panel(graphics, x, y, width, height, slant, fill, border);
        } else {
            TerminalPanel.panel(
                    graphics,
                    x,
                    y,
                    Math.max(1, Math.round(width)),
                    Math.max(1, Math.round(height)),
                    slant,
                    fill,
                    border);
        }
    }

    private static void drawLockedOuterEdges(
            GuiGraphics graphics,
            TreeAssembly.Shard shard,
            float span,
            int nodeHeight,
            float nodeSlant,
            float slope,
            int borderColor) {
        if (shard.v0() <= 0.01F) {
            TerminalPanel.line(graphics, nodeSlant + shard.u0(), 0.5F, nodeSlant + shard.u1(), 0.5F, borderColor, 1);
        }
        if (shard.v1() >= nodeHeight - 0.01F) {
            TerminalPanel.line(graphics, shard.u0(), nodeHeight - 0.5F, shard.u1(), nodeHeight - 0.5F, borderColor, 1);
        }
        if (shard.u0() <= 0.01F) {
            TerminalPanel.line(
                    graphics,
                    nodeSlant - slope * shard.v0() + 0.5F,
                    shard.v0(),
                    nodeSlant - slope * shard.v1() + 0.5F,
                    shard.v1(),
                    borderColor,
                    1);
        }
        if (shard.u1() >= span - 0.01F) {
            TerminalPanel.line(
                    graphics,
                    nodeSlant + span - slope * shard.v0() - 0.5F,
                    shard.v0(),
                    nodeSlant + span - slope * shard.v1() - 0.5F,
                    shard.v1(),
                    borderColor,
                    1);
        }
    }

    private static void renderSheenStrip(
            VertexConsumer vertices,
            Matrix4f matrix,
            float uStart,
            float uEnd,
            float alphaStart,
            float alphaEnd,
            float span,
            int height,
            float slant,
            float slope,
            int color) {
        if (uEnd <= 0.0F || uStart >= span || uEnd <= uStart) {
            return;
        }
        float clampedStart = Math.max(0.0F, uStart);
        float clampedEnd = Math.min(span, uEnd);
        float total = uEnd - uStart;
        float a0 = Mth.lerp((clampedStart - uStart) / total, alphaStart, alphaEnd);
        float a1 = Mth.lerp((clampedEnd - uStart) / total, alphaStart, alphaEnd);
        int leftColor = ColorUtils.withAlpha(color, a0);
        int rightColor = ColorUtils.withAlpha(color, a1);
        float topLeftX = slant + clampedStart;
        float topRightX = slant + clampedEnd;
        float bottomLeftX = topLeftX - slope * height;
        float bottomRightX = topRightX - slope * height;
        vertex(vertices, matrix, topLeftX, 0, leftColor);
        vertex(vertices, matrix, bottomLeftX, height, leftColor);
        vertex(vertices, matrix, bottomRightX, height, rightColor);
        vertex(vertices, matrix, topRightX, 0, rightColor);
    }

    private static void taperedStreak(
            VertexConsumer vertices,
            Matrix4f matrix,
            float headX,
            float headY,
            float tailX,
            float tailY,
            float halfWidth,
            int color,
            float alpha) {
        float length = (float) Math.hypot(tailX - headX, tailY - headY);
        if (length <= 0.5F || alpha < 1.0F / 255.0F) {
            return;
        }
        float nx = -(tailY - headY) / length * halfWidth;
        float ny = (tailX - headX) / length * halfWidth;
        int headColor = ColorUtils.withAlpha(color, alpha);
        int tailColor = ColorUtils.stripAlpha(headColor);
        vertex(vertices, matrix, headX - nx, headY - ny, headColor);
        vertex(vertices, matrix, headX + nx, headY + ny, headColor);
        vertex(vertices, matrix, tailX + nx * 0.25F, tailY + ny * 0.25F, tailColor);
        vertex(vertices, matrix, tailX - nx * 0.25F, tailY - ny * 0.25F, tailColor);
    }

    private static void edgeGlow(
            VertexConsumer vertices, Matrix4f matrix, float x1, float y1, float x2, float y2, float radius, int color) {
        float length = (float) Math.hypot(x2 - x1, y2 - y1);
        if (length <= 0.01F || radius <= 0.01F || (color >>> 24) == 0) {
            return;
        }
        float nx = -(y2 - y1) / length * radius;
        float ny = (x2 - x1) / length * radius;
        int transparent = ColorUtils.stripAlpha(color);
        vertex(vertices, matrix, x1 + nx, y1 + ny, transparent);
        vertex(vertices, matrix, x2 + nx, y2 + ny, transparent);
        vertex(vertices, matrix, x2, y2, color);
        vertex(vertices, matrix, x1, y1, color);
        vertex(vertices, matrix, x1, y1, color);
        vertex(vertices, matrix, x2, y2, color);
        vertex(vertices, matrix, x2 - nx, y2 - ny, transparent);
        vertex(vertices, matrix, x1 - nx, y1 - ny, transparent);
    }

    private static void crossSpark(
            VertexConsumer vertices,
            Matrix4f matrix,
            float x,
            float y,
            float reach,
            float thickness,
            int centerColor,
            int edgeColor) {
        float half = thickness * 0.5F;
        // 水平闪光臂
        vertex(vertices, matrix, x - reach, y - half, edgeColor);
        vertex(vertices, matrix, x - reach, y + half, edgeColor);
        vertex(vertices, matrix, x, y + half, centerColor);
        vertex(vertices, matrix, x, y - half, centerColor);
        vertex(vertices, matrix, x, y - half, centerColor);
        vertex(vertices, matrix, x, y + half, centerColor);
        vertex(vertices, matrix, x + reach, y + half, edgeColor);
        vertex(vertices, matrix, x + reach, y - half, edgeColor);
        // 竖直闪光臂
        vertex(vertices, matrix, x - half, y - reach, edgeColor);
        vertex(vertices, matrix, x - half, y, centerColor);
        vertex(vertices, matrix, x + half, y, centerColor);
        vertex(vertices, matrix, x + half, y - reach, edgeColor);
        vertex(vertices, matrix, x - half, y, centerColor);
        vertex(vertices, matrix, x - half, y + reach, edgeColor);
        vertex(vertices, matrix, x + half, y + reach, edgeColor);
        vertex(vertices, matrix, x + half, y, centerColor);
    }

    private static void rotatedQuad(
            VertexConsumer vertices,
            Matrix4f matrix,
            float cx,
            float cy,
            float width,
            float height,
            float angle,
            int color) {
        float cos = Mth.cos(angle);
        float sin = Mth.sin(angle);
        float hw = width * 0.5F;
        float hh = height * 0.5F;
        float ux = cos * hw;
        float uy = sin * hw;
        float vx = -sin * hh;
        float vy = cos * hh;
        vertex(vertices, matrix, cx - ux - vx, cy - uy - vy, color);
        vertex(vertices, matrix, cx - ux + vx, cy - uy + vy, color);
        vertex(vertices, matrix, cx + ux + vx, cy + uy + vy, color);
        vertex(vertices, matrix, cx + ux - vx, cy + uy - vy, color);
    }

    private static void slantedQuad(
            VertexConsumer vertices,
            Matrix4f matrix,
            float topLeftX,
            float y,
            float span,
            float height,
            float slant,
            int color) {
        vertex(vertices, matrix, topLeftX, y, color);
        vertex(vertices, matrix, topLeftX - slant, y + height, color);
        vertex(vertices, matrix, topLeftX + span - slant, y + height, color);
        vertex(vertices, matrix, topLeftX + span, y, color);
    }

    private static void vertex(VertexConsumer vertices, Matrix4f matrix, float x, float y, int color) {
        vertices.vertex(matrix, x, y, 0)
                .color(ColorUtils.red(color), ColorUtils.green(color), ColorUtils.blue(color), ColorUtils.alpha(color))
                .endVertex();
    }
}
