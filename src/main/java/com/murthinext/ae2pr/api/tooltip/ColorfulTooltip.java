package com.murthinext.ae2pr.api.tooltip;

import com.murthinext.ae2pr.api.tooltip.ColorfulComponent.Segment;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTextTooltip;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;

// 特效文本行的客户端渲染入口，按模式交给 ColorfulEffectRenderers 调度
@OnlyIn(Dist.CLIENT)
public final class ColorfulTooltip extends ClientTextTooltip {

    private final ColorfulComponent line;

    public ColorfulTooltip(ColorfulComponent line) {
        // 保留原版文本及样式，供 Modern UI 等识别标题。
        super(ColorfulComponent.toComponent(line.segments()).getVisualOrderText());
        this.line = line;
    }

    @Override
    public int getWidth(Font font) {
        int width = 0;
        for (Segment segment : line.segments()) {
            width += segmentWidth(font, segment) + EffectRenderer.rightMargin(segment);
        }
        return width;
    }

    @Override
    public void renderText(Font font, int lineX, int y, Matrix4f pose, MultiBufferSource.BufferSource bufferSource) {
        long now = Util.getMillis();
        int lineWidth = getWidth(font);
        int advance = 0;
        for (Segment segment : line.segments()) {
            if (segment.effect() == null) {
                drawStatic(font, segment, lineX + advance, y, pose, bufferSource);
            } else {
                EffectRenderer.render(new Effect.RenderContext(
                        segment, font, lineX + advance, y, lineX, lineWidth, now, pose, bufferSource));
            }
            advance += segmentWidth(font, segment) + EffectRenderer.rightMargin(segment);
        }
    }

    private static int segmentWidth(Font font, Segment segment) {
        return font.width(FormattedText.of(segment.text(), segment.style()));
    }

    private static void drawStatic(
            Font font,
            Segment segment,
            int x,
            int y,
            Matrix4f pose,
            MultiBufferSource.BufferSource bufferSource) {
        font.drawInBatch(
                FormattedCharSequence.forward(segment.text(), segment.style()),
                x,
                y,
                -1,
                true,
                pose,
                bufferSource,
                Font.DisplayMode.NORMAL,
                0,
                Effect.TRANSPARENT_LIGHT);
    }
}
