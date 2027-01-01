package com.murthinext.ae2pr.item.proto_terminal.ui.vfx;

import com.murthinext.ae2pr.api.util.ColorUtils;
import com.murthinext.ae2pr.api.util.MathUtils;
import com.murthinext.ae2pr.item.proto_terminal.story.model.Progress.ToolCall;
import com.murthinext.ae2pr.item.proto_terminal.ui.graphics.TerminalPanel;
import com.murthinext.ae2pr.item.proto_terminal.ui.graphics.TerminalSvg;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public final class ToolCallEffect {

    public static final int SINGLE_LINE_HEIGHT = 20;
    public static final int DOUBLE_LINE_HEIGHT = 31;

    private static final int ACTIVE_CYAN = 0xFF5CE8FF;
    private static final int FLASH_WHITE = 0xFFDDF6FF;
    private static final int DONE_GREEN = 0xFF56E3B6;
    private static final int DONE_GREEN_PAST = 0xFF3E8C79;
    private static final int FAIL_RED = 0xFFFF5C6C;
    private static final int FAIL_RED_PAST = 0xFF9E424D;
    private static final int FAIL_FLASH = 0xFFFFC4CA;
    private static final int RESULT_FALSE = 0xFFF28B82;
    private static final int RESULT_NUMBER = 0xFFF6D58E;
    private static final int RESULT_STRING = 0xFFD6EEFF;
    private static final int RESULT_NULL = 0xFF8AA4BE;
    private static final int FAIL_REASON = 0xFFFF9CA6;
    private static final int FAIL_REASON_PAST = 0xFFB56E78;

    private static final int RUNNING_BG = 0xFF061B2B;
    private static final int DONE_BG = 0xFF071625;
    private static final int PAST_BG = 0xFF040C17;
    private static final int FAIL_BG = 0xFF210A15;
    private static final int FAIL_PAST_BG = 0xFF110710;
    private static final int RUNNING_BORDER = 0xFF3E9AB8;
    private static final int DONE_BORDER = 0xFF4483A4;
    private static final int PAST_BORDER = 0xFF233C54;
    private static final int FAIL_BORDER = 0xFFC24658;
    private static final int FAIL_PAST_BORDER = 0xFF5E2935;
    private static final int NAME_ACTIVE = 0xFF6BE8FF;
    private static final int NAME_PAST = 0xFF6E9BB8;
    private static final int ARGS_ACTIVE = 0xFFB8D6EE;
    private static final int ARGS_PAST = 0xFF6987A1;

    private static final int ICON_SLOT_WIDTH = 16;
    private static final int INNER_PADDING_LEFT = 8;
    private static final int INNER_PADDING_RIGHT = 8;
    private static final int RESULT_GAP = 10;
    private static final int ARROW_WIDTH = 11;
    private static final float SWEEP_HALF_WIDTH = 22.0F;
    private static final float RUNNING_BAR_WIDTH = 1.8F;
    private static final float DONE_BAR_WIDTH = 1.5F;
    private static final float PAST_BAR_WIDTH = 1.0F;
    private static final float FAIL_SHAKE_AMPLITUDE = 4.5F;
    private static final float FAIL_SHAKE_CYCLES = 3.0F;

    public record RenderState(
            boolean running, float runProgress, float settleProgress, float past, float enter, float opacity) {}

    private ToolCallEffect() {}

    public static int measureHeight(Font font, ToolCall call, int span) {
        int innerWidth = Math.max(40, span - INNER_PADDING_LEFT - ICON_SLOT_WIDTH - INNER_PADDING_RIGHT);
        int signatureWidth = font.width(call.signature());
        int resultWidth = ARROW_WIDTH + font.width(call.result());
        return signatureWidth + RESULT_GAP + resultWidth <= innerWidth ? SINGLE_LINE_HEIGHT : DOUBLE_LINE_HEIGHT;
    }

    public static void render(
            GuiGraphics graphics,
            Font font,
            float topLeftX,
            float topY,
            float span,
            int height,
            ToolCall call,
            RenderState state,
            long now) {
        float alpha = state.opacity() * state.enter();
        if (alpha < 4.0F / 255.0F || span <= 16.0F) {
            return;
        }
        boolean running = state.running();
        boolean failed = call.failed();
        float past = state.past();
        float settleProgress = state.settleProgress();
        float slant = TerminalPanel.slant(height);
        float panelX = topLeftX - slant;
        float panelWidth = span + slant;
        float settleFlash = settleProgress > 0.0F && settleProgress < 1.0F
                ? (1.0F - settleProgress) * (1.0F - settleProgress)
                : 0.0F;
        float shakeX = !running && failed && settleFlash > 0.0F
                ? Mth.sin(settleProgress * Mth.TWO_PI * FAIL_SHAKE_CYCLES) * settleFlash * FAIL_SHAKE_AMPLITUDE
                : 0.0F;
        float pulse = 0.5F + 0.5F * Mth.sin(now / 150.0F);

        int fillColor;
        int borderColor;
        if (running) {
            fillColor = ColorUtils.withAlpha(RUNNING_BG, alpha * 0.92F);
            borderColor =
                    ColorUtils.withAlpha(ColorUtils.blendOpaque(RUNNING_BORDER, ACTIVE_CYAN, pulse * 0.7F), alpha);
        } else {
            int settledFill = failed
                    ? ColorUtils.blendOpaque(FAIL_BG, FAIL_PAST_BG, past)
                    : ColorUtils.blendOpaque(DONE_BG, PAST_BG, past);
            int settledBorder = failed
                    ? ColorUtils.blendOpaque(FAIL_BORDER, FAIL_PAST_BORDER, past)
                    : ColorUtils.blendOpaque(DONE_BORDER, PAST_BORDER, past);
            if (settleFlash > 0.01F) {
                if (failed) {
                    settledFill = ColorUtils.blendOpaque(settledFill, FAIL_RED, settleFlash * 0.18F);
                }
                settledBorder =
                        ColorUtils.blendOpaque(settledBorder, failed ? FAIL_FLASH : FLASH_WHITE, settleFlash * 0.75F);
            }
            fillColor = ColorUtils.withAlpha(settledFill, alpha * Mth.lerp(past, 0.88F, 0.62F));
            borderColor = ColorUtils.withAlpha(settledBorder, alpha * Mth.lerp(past, 0.92F, 0.72F));
        }

        graphics.pose().pushPose();
        try {
            graphics.pose().translate((1.0F - state.enter()) * 10.0F + shakeX, 0.0F, 0.0F);
            TerminalPanel.batch(graphics, () -> {
                TerminalPanel.panel(graphics, panelX, topY, panelWidth, height, slant, fillColor, borderColor);

                int settledBarBase = failed
                        ? (settleFlash > 0.01F
                                ? ColorUtils.blendOpaque(FAIL_RED, FAIL_FLASH, settleFlash * 0.55F)
                                : ColorUtils.blendOpaque(FAIL_RED, FAIL_RED_PAST, past))
                        : ColorUtils.blendOpaque(DONE_GREEN, DONE_GREEN_PAST, past);
                int barColor = ColorUtils.withAlpha(
                        running ? ColorUtils.blendOpaque(ACTIVE_CYAN, FLASH_WHITE, pulse * 0.4F) : settledBarBase,
                        alpha * (running ? 0.95F : Mth.lerp(past, 0.9F, 0.6F)));
                float settledBarWidth = Mth.lerp(past, DONE_BAR_WIDTH, PAST_BAR_WIDTH);
                float barWidth = running
                        ? RUNNING_BAR_WIDTH
                        : settleProgress > 0.0F && settleProgress < 1.0F
                                ? Mth.lerp(MathUtils.easeOutCubic(settleProgress), RUNNING_BAR_WIDTH, settledBarWidth)
                                : settledBarWidth;
                TerminalPanel.slantStrip(graphics, panelX, topY, barWidth, height, slant, barColor);

                if (running) {
                    TerminalPanel.sweep(
                            graphics,
                            panelX,
                            topY,
                            span,
                            height,
                            slant,
                            (now % 900L) / 900.0F,
                            SWEEP_HALF_WIDTH,
                            alpha * 0.24F,
                            ACTIVE_CYAN);
                    renderProgressBar(graphics, panelX, topY, span, height, state.runProgress(), alpha);
                } else if (settleFlash > 0.01F) {
                    int sweepColor = failed ? ColorUtils.blendOpaque(FAIL_RED, FAIL_FLASH, 0.45F) : FLASH_WHITE;
                    float sweepPeak = failed ? 0.42F : 0.34F;
                    TerminalPanel.sweep(
                            graphics,
                            panelX,
                            topY,
                            span,
                            height,
                            slant,
                            settleProgress,
                            SWEEP_HALF_WIDTH,
                            alpha * settleFlash * sweepPeak,
                            sweepColor);
                }

                float slope = TerminalPanel.EDGE_SLOPE;
                float iconCenterY = topY + 10.0F;
                float iconCenterX = topLeftX - 10.0F * slope + INNER_PADDING_LEFT + 4.0F;
                if (running) {
                    renderSpinner(graphics, iconCenterX, iconCenterY, now, alpha);
                } else if (failed) {
                    int crossColor = ColorUtils.withAlpha(
                            settleFlash > 0.01F
                                    ? ColorUtils.blendOpaque(FAIL_RED, FAIL_FLASH, settleFlash * 0.65F)
                                    : ColorUtils.blendOpaque(FAIL_RED, FAIL_RED_PAST, past),
                            alpha);
                    renderCross(graphics, iconCenterX, iconCenterY, crossColor);
                } else {
                    int checkColor = ColorUtils.withAlpha(
                            settleFlash > 0.01F
                                    ? ColorUtils.blendOpaque(DONE_GREEN, FLASH_WHITE, settleFlash * 0.65F)
                                    : ColorUtils.blendOpaque(DONE_GREEN, DONE_GREEN_PAST, past),
                            alpha);
                    renderCheckmark(graphics, iconCenterX, iconCenterY, checkColor);
                }

                boolean twoLine = height > SINGLE_LINE_HEIGHT;
                float firstRowY = topY + 6.0F;
                float firstRowLeft = topLeftX - 6.0F * slope + INNER_PADDING_LEFT + ICON_SLOT_WIDTH;
                float firstRowRight = topLeftX - 6.0F * slope + span - INNER_PADDING_RIGHT;
                float secondRowY = topY + 18.0F;
                float secondRowLeft = topLeftX - 18.0F * slope + INNER_PADDING_LEFT + ICON_SLOT_WIDTH;
                float secondRowRight = topLeftX - 18.0F * slope + span - INNER_PADDING_RIGHT;

                int nameColor = ColorUtils.withAlpha(
                        running ? ACTIVE_CYAN : ColorUtils.blendOpaque(NAME_ACTIVE, NAME_PAST, past), alpha);
                int argsColor = ColorUtils.withAlpha(
                        running ? ARGS_ACTIVE : ColorUtils.blendOpaque(ARGS_ACTIVE, ARGS_PAST, past), alpha);

                if (running) {
                    String runningLabel = Component.translatable("gui.ae2pr.proto_terminal.tool.running")
                            .getString();
                    int dotsWidth = 14;
                    int statusWidth = font.width(runningLabel) + dotsWidth + 6;
                    int signatureBudget = Math.max(
                            24,
                            Math.round(
                                    twoLine
                                            ? firstRowRight - firstRowLeft
                                            : firstRowRight - firstRowLeft - statusWidth));
                    renderSignature(
                            graphics, font, firstRowLeft, firstRowY, signatureBudget, call, nameColor, argsColor);
                    float statusY = twoLine ? secondRowY : firstRowY;
                    float statusRight = twoLine ? secondRowRight : firstRowRight;
                    float labelX = statusRight - dotsWidth - font.width(runningLabel) - 2.0F;
                    TerminalPanel.text(
                            graphics,
                            font,
                            runningLabel,
                            labelX,
                            statusY,
                            ColorUtils.withAlpha(
                                    ColorUtils.blendOpaque(TerminalPanel.ACCENT, ACTIVE_CYAN, pulse), alpha * 0.85F));
                    renderRunningDots(graphics, statusRight - dotsWidth + 2.0F, statusY + 4.0F, now, alpha);
                } else {
                    String resultText = call.result();
                    int rowWidth = Math.max(24, Math.round(firstRowRight - firstRowLeft));
                    int resultMaxWidth;
                    if (twoLine) {
                        resultMaxWidth = Math.max(24, Math.round(secondRowRight - secondRowLeft - ARROW_WIDTH - 2.0F));
                    } else {
                        int remainingForResult = rowWidth - font.width(call.signature()) - RESULT_GAP - ARROW_WIDTH;
                        int cappedMax = Math.max(24, rowWidth - 24 - RESULT_GAP - ARROW_WIDTH);
                        resultMaxWidth = Mth.clamp(Math.max(rowWidth / 2, remainingForResult), 24, cappedMax);
                    }
                    String shownResult = clipEllipsis(font, resultText, resultMaxWidth);
                    int resultBlockWidth = ARROW_WIDTH + font.width(shownResult);
                    int signatureBudget = twoLine ? rowWidth : Math.max(24, rowWidth - resultBlockWidth - RESULT_GAP);
                    renderSignature(
                            graphics, font, firstRowLeft, firstRowY, signatureBudget, call, nameColor, argsColor);

                    float resultFade = settleProgress > 0.0F
                            ? MathUtils.easeOutCubic(Math.min(1.0F, settleProgress * 1.8F))
                            : 1.0F;
                    float resultAlpha = alpha * resultFade;
                    if (resultAlpha >= 4.0F / 255.0F) {
                        float resultY = twoLine ? secondRowY : firstRowY;
                        float resultX = twoLine ? secondRowLeft + 2.0F : firstRowRight - resultBlockWidth;
                        int arrowBase = failed
                                ? (settleFlash > 0.01F
                                        ? ColorUtils.blendOpaque(FAIL_RED, FAIL_FLASH, settleFlash * 0.5F)
                                        : ColorUtils.blendOpaque(FAIL_RED, FAIL_RED_PAST, past))
                                : ColorUtils.blendOpaque(TerminalPanel.ACCENT, ARGS_PAST, past);
                        int arrowColor = ColorUtils.withAlpha(arrowBase, resultAlpha * 0.85F);
                        renderResultArrow(graphics, resultX, resultY + 4.0F, arrowColor);
                        int valueColor = failed
                                ? failedResultColor(past, settleFlash)
                                : resultColor(resultText, past, settleFlash);
                        TerminalPanel.text(
                                graphics,
                                font,
                                shownResult,
                                resultX + ARROW_WIDTH,
                                resultY,
                                ColorUtils.withAlpha(valueColor, resultAlpha));
                    }
                }
            });
        } finally {
            graphics.pose().popPose();
        }
    }

    private static void renderSignature(
            GuiGraphics graphics,
            Font font,
            float x,
            float y,
            int maxWidth,
            ToolCall call,
            int nameColor,
            int argsColor) {
        String name = call.name();
        String argsPart = "(" + call.args() + ")";
        int nameWidth = font.width(name);
        if (nameWidth >= maxWidth) {
            TerminalPanel.text(graphics, font, clipEllipsis(font, name, maxWidth), x, y, nameColor);
            return;
        }
        TerminalPanel.batch(graphics, () -> {
            TerminalPanel.text(graphics, font, name, x, y, nameColor);
            int remaining = maxWidth - nameWidth;
            if (remaining > 6) {
                TerminalPanel.text(
                        graphics, font, clipEllipsis(font, argsPart, remaining), x + nameWidth, y, argsColor);
            }
        });
    }

    private static void renderSpinner(GuiGraphics graphics, float centerX, float centerY, long now, float alpha) {
        TerminalSvg.TOOL_SPINNER.renderCentered(graphics, centerX + 0.5F, centerY + 0.5F, 8.0F, 8.0F, alpha, now);
    }

    private static void renderCheckmark(GuiGraphics graphics, float centerX, float centerY, int color) {
        TerminalSvg.CHECKMARK.renderCentered(graphics, centerX + 0.2F, centerY, 10.5F, 10.5F, color, 0L);
    }

    private static void renderCross(GuiGraphics graphics, float centerX, float centerY, int color) {
        TerminalSvg.CROSS.renderCentered(graphics, centerX + 0.2F, centerY, 10.0F, 10.0F, color, 0L);
    }

    private static void renderResultArrow(GuiGraphics graphics, float x, float y, int color) {
        TerminalSvg.RESULT_ARROW.render(graphics, x - 1.5F, y - 4.0F, 10.0F, 8.0F, color, 0L);
    }

    private static void renderRunningDots(GuiGraphics graphics, float x, float y, long now, float alpha) {
        TerminalSvg.TOOL_RUNNING_DOTS.render(graphics, x - 1.0F, y - 1.0F, 12.0F, 4.0F, alpha, now);
    }

    private static void renderProgressBar(
            GuiGraphics graphics, float x, float y, float span, int height, float progress, float alpha) {
        float clamped = Mth.clamp(progress, 0.0F, 1.0F);
        float barLength = Math.max(2.0F, (span - 4.0F) * MathUtils.easeOutCubic(clamped));
        float barY = y + height - 1.5F;
        TerminalPanel.batch(graphics, () -> {
            TerminalPanel.line(
                    graphics,
                    x + 2.0F,
                    barY,
                    x + 2.0F + barLength,
                    barY,
                    ColorUtils.withAlpha(ACTIVE_CYAN, alpha * 0.75F),
                    1.0F);
            float headStart = Math.max(x + 2.0F, x + 2.0F + barLength - 8.0F);
            TerminalPanel.line(
                    graphics,
                    headStart,
                    barY,
                    x + 2.0F + barLength,
                    barY,
                    ColorUtils.withAlpha(FLASH_WHITE, alpha * 0.95F),
                    1.0F);
        });
    }

    private static int failedResultColor(float past, float settleFlash) {
        int mixed = ColorUtils.blendOpaque(FAIL_REASON, FAIL_REASON_PAST, past);
        return settleFlash > 0.01F ? ColorUtils.blendOpaque(mixed, FAIL_FLASH, settleFlash * 0.55F) : mixed;
    }

    private static int resultColor(String value, float past, float settleFlash) {
        int base;
        if ("true".equals(value)) {
            base = DONE_GREEN;
        } else if ("false".equals(value)) {
            base = RESULT_FALSE;
        } else if ("null".equals(value)) {
            base = RESULT_NULL;
        } else if (value.startsWith("\"")) {
            base = RESULT_STRING;
        } else {
            base = RESULT_NUMBER;
        }
        int mixed = ColorUtils.blendOpaque(base, ARGS_PAST, past * 0.62F);
        return settleFlash > 0.01F ? ColorUtils.blendOpaque(mixed, FLASH_WHITE, settleFlash * 0.55F) : mixed;
    }

    private static String clipEllipsis(Font font, String text, int maxWidth) {
        if (font.width(text) <= maxWidth) {
            return text;
        }
        int ellipsisWidth = font.width("...");
        if (maxWidth <= ellipsisWidth) {
            return font.plainSubstrByWidth(text, maxWidth);
        }
        return font.plainSubstrByWidth(text, maxWidth - ellipsisWidth) + "...";
    }
}
