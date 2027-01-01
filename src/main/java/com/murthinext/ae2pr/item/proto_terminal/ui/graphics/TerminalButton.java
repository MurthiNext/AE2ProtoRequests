package com.murthinext.ae2pr.item.proto_terminal.ui.graphics;

import com.murthinext.ae2pr.api.util.ColorUtils;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public final class TerminalButton extends Button {

    public enum Icon {
        CLOSE,
        BACK,
        DOCUMENT
    }

    private final float slant;
    private final Icon icon;
    private float opacity = 1;
    private float scale = 1;
    private float offsetX;
    private float offsetY;
    private boolean locked;
    private boolean completed;

    public TerminalButton(int x, int y, int width, int height, Component label, OnPress action) {
        this(x, y, width, height, null, label, action);
    }

    public TerminalButton(int x, int y, int size, Icon icon, Component label, OnPress action) {
        this(x, y, size, size, icon, label, action);
    }

    public TerminalButton(int x, int y, int width, int height, Icon icon, Component label, OnPress action) {
        super(x, y, width, height, label, action, DEFAULT_NARRATION);
        this.slant = TerminalPanel.slant(height);
        this.icon = icon;
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (opacity < 4.0F / 255) {
            return;
        }
        isHovered = isMouseOver(mouseX, mouseY);
        boolean highlighted = isHovered
                || isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard();
        int border = ColorUtils.withAlpha(
                highlighted
                        ? (locked ? TerminalPanel.LOCKED_ACCENT : TerminalPanel.ACCENT)
                        : locked ? TerminalPanel.LOCKED_BORDER : TerminalPanel.BORDER,
                opacity);
        int text = ColorUtils.withAlpha(TerminalPanel.TEXT, opacity);
        int fill = ColorUtils.withAlpha(
                highlighted
                        ? (locked ? 0xFF08111F : 0xFF10233D)
                        : locked ? TerminalPanel.LOCKED_PANEL : TerminalPanel.PANEL,
                opacity);
        graphics.pose().pushPose();
        graphics.pose().translate(getX() + offsetX, getY() + offsetY, 0);
        graphics.pose().scale(scale, scale, 1);
        try {
            TerminalPanel.batch(graphics, () -> {
                TerminalPanel.panel(graphics, 0, 0, width, height, slant, fill, border);
                if (icon == Icon.CLOSE || icon == Icon.BACK) {
                    TerminalSvg iconSvg = icon == Icon.CLOSE ? TerminalSvg.CLOSE : TerminalSvg.BACK;
                    iconSvg.renderCentered(graphics, width / 2.0F, height / 2.0F, 16.0F, 16.0F, text, 0L);
                    return;
                }
                if (icon == Icon.DOCUMENT) {
                    renderDocumentIcon(graphics, highlighted);
                    return;
                }
                Font font = Minecraft.getInstance().font;
                if (height > 22) {
                    renderNodeDetails(graphics, highlighted, border);
                }
                if (locked) {
                    // 未解锁的剧情块不显示标题
                    TerminalPanel.fill(graphics, 14, height - 7, 24, height - 6, border);
                } else if (height > 22) {
                    List<FormattedCharSequence> lines = font.split(getMessage(), width - 34);
                    int count = Math.min(2, lines.size());
                    for (int i = 0; i < count; i++) {
                        FormattedCharSequence line = lines.get(i);
                        TerminalPanel.text(
                                graphics,
                                font,
                                line,
                                (width - font.width(line)) / 2.0F,
                                (height - count * 12) / 2.0F + i * 12 + 2,
                                text);
                    }
                } else {
                    TerminalPanel.text(
                            graphics, font, getMessage(), width / 2.0F - font.width(getMessage()) / 2.0F, 7, text);
                }
            });
        } finally {
            graphics.pose().popPose();
        }
    }

    private void renderDocumentIcon(GuiGraphics graphics, boolean highlighted) {
        TerminalSvg iconSvg;
        if (locked) {
            iconSvg = highlighted ? TerminalSvg.DOCUMENT_LOCKED_HOVER : TerminalSvg.DOCUMENT_LOCKED;
        } else {
            iconSvg = highlighted ? TerminalSvg.DOCUMENT_HOVER : TerminalSvg.DOCUMENT;
        }
        iconSvg.renderCentered(graphics, width / 2.0F, height / 2.0F, 16.0F, 18.0F, opacity, 0L);
    }

    private void renderNodeDetails(GuiGraphics graphics, boolean highlighted, int border) {
        int accentBase;
        if (locked) {
            accentBase = highlighted ? TerminalPanel.LOCKED_ACCENT : TerminalPanel.LOCKED_BORDER;
        } else if (completed) {
            accentBase = highlighted ? 0xFF6CF2C9 : 0xFF52C9A8;
        } else {
            accentBase = highlighted ? 0xFF5CE8FF : TerminalPanel.ACCENT;
        }
        int accent = ColorUtils.withAlpha(accentBase, opacity * (locked ? 0.72F : 0.92F));
        float slope = slant / Math.max(1, height);
        TerminalPanel.batch(graphics, () -> {
            // 沿左斜边内侧绘制斜向状态强调条
            float inset = 3.5F;
            float topY = 5.0F;
            float bottomY = height - 5.0F;
            TerminalPanel.line(
                    graphics,
                    slant - slope * topY + inset,
                    topY,
                    slant - slope * bottomY + inset,
                    bottomY,
                    accent,
                    1.6F);
            // 顶部内微光边，提升卡片立体层次
            TerminalPanel.line(
                    graphics,
                    slant + 6.0F,
                    2.5F,
                    width - 8.0F,
                    2.5F,
                    ColorUtils.withAlpha(accentBase, opacity * (highlighted ? 0.36F : 0.16F)),
                    1.0F);
        });
        if (!locked && completed) {
            TerminalSvg.CHECKMARK.renderCentered(graphics, width - 12.0F, 8.5F, 8.5F, 8.5F, accent, 0L);
        }
        if (!locked) {
            TerminalPanel.fill(graphics, 14, height - 7, 25, height - 6, accent);
            TerminalPanel.fill(
                    graphics, 27, height - 7, 30, height - 6, ColorUtils.withAlpha(accentBase, opacity * 0.52F));
            if (!completed) {
                int dotX = width - 13;
                TerminalPanel.fill(graphics, dotX, 7, dotX + 2, 9, ColorUtils.withAlpha(accentBase, opacity * 0.8F));
            }
        } else {
            TerminalPanel.fill(graphics, 26, height - 7, 28, height - 6, ColorUtils.withAlpha(border, opacity * 0.5F));
        }
    }

    public void setOpacity(float opacity) {
        this.opacity = opacity;
    }

    public void setOffset(float offsetX, float offsetY) {
        this.offsetX = offsetX;
        this.offsetY = offsetY;
    }

    public void setScale(float scale) {
        this.scale = scale;
    }

    public void setLocked(boolean locked) {
        this.locked = locked;
    }

    public void setCompleted(boolean completed) {
        this.completed = completed;
    }

    @Override
    protected boolean clicked(double mouseX, double mouseY) {
        return isMouseOver(mouseX, mouseY);
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        if (!active || !visible) {
            return false;
        }
        return TerminalPanel.contains(
                (mouseX - getX() - offsetX) / scale, (mouseY - getY() - offsetY) / scale, 0, 0, width, height, slant);
    }
}
