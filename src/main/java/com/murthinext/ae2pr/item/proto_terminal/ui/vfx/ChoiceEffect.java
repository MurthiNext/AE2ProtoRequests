package com.murthinext.ae2pr.item.proto_terminal.ui.vfx;

import com.murthinext.ae2pr.api.util.ColorUtils;
import com.murthinext.ae2pr.api.util.MathUtils;
import com.murthinext.ae2pr.item.proto_terminal.ui.graphics.TerminalPanel;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

// 选项入场故障特效
@OnlyIn(Dist.CLIENT)
public final class ChoiceEffect {

    private static final int CYAN = 0xFF54E8F2;
    private static final int RED = 0xFFFF537D;

    private ChoiceEffect() {}

    public static void render(
            GuiGraphics graphics,
            Font font,
            int x,
            int y,
            int width,
            int height,
            String text,
            boolean hovered,
            float opacity,
            float progress,
            long now,
            int index) {
        float appear = MathUtils.easeOutCubic(progress);
        float glitch = (1 - progress) * (1 - progress);
        int signal = (int) (now / 32) + index * 131;
        signal = (signal ^ signal >>> 16) * 0x45D9F3B;
        signal ^= signal >>> 16;
        int jitter = Math.round(((signal & 7) - 3) * glitch);
        float split = (2 + (signal >>> 3 & 3)) * glitch;
        float slant = TerminalPanel.slant(height);
        float alpha = opacity * appear;
        if (alpha < 4.0F / 255) {
            return;
        }
        int cyan = ColorUtils.withAlpha(CYAN, alpha * glitch * 0.8F);
        int red = ColorUtils.withAlpha(RED, alpha * glitch * 0.8F);
        int finalSignal = signal;

        TerminalPanel.batch(graphics, () -> {
            if (glitch > 0.01F) {
                TerminalPanel.panel(graphics, x + jitter - split, y + glitch, width, height, slant, 0, cyan);
                TerminalPanel.panel(graphics, x + jitter + split, y - glitch, width, height, slant, 0, red);
            }
            TerminalPanel.panel(
                    graphics,
                    x + jitter,
                    y,
                    width,
                    height,
                    slant,
                    ColorUtils.withAlpha(hovered ? 0xFF10233D : TerminalPanel.PANEL, alpha),
                    ColorUtils.withAlpha(hovered ? TerminalPanel.ACCENT : TerminalPanel.BORDER, alpha));

            graphics.pose().pushPose();
            try {
                graphics.pose().translate(jitter, 0, 0);
                if (cyan >>> 24 >= 4) {
                    graphics.pose().translate(-split, 0, 0);
                    graphics.drawString(font, text, x + 12, y + 6, cyan, false);
                    graphics.pose().translate(split * 2, 0, 0);
                    graphics.drawString(font, text, x + 12, y + 6, red, false);
                    graphics.pose().translate(-split, 0, 0);
                }
                graphics.drawString(font, text, x + 12, y + 6, ColorUtils.withAlpha(TerminalPanel.TEXT, alpha), false);
            } finally {
                graphics.pose().popPose();
            }

            if (glitch > 0.06F) {
                int tearY = y + 2 + (finalSignal >>> 6 & 15) % (height - 4);
                int tearWidth = Math.max(3, Math.round(width * glitch * 0.42F));
                int tearX = x + (finalSignal >>> 10 & 31) % Math.max(1, width - tearWidth - 6) + 3;
                TerminalPanel.fill(graphics, tearX + jitter, tearY, tearX + jitter + tearWidth, tearY + 1, cyan);
                TerminalPanel.fill(
                        graphics,
                        x + width - tearWidth - jitter,
                        tearY + 2,
                        x + width + split - jitter,
                        tearY + 3,
                        red);
            }
        });
    }
}
