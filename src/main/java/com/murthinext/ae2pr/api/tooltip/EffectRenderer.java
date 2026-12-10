package com.murthinext.ae2pr.api.tooltip;

import com.murthinext.ae2pr.api.text.ColorfulText;
import com.murthinext.ae2pr.api.tooltip.Effect.RenderContext;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.util.FormattedCharSequence;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

// 特效渲染的统一调度出口：新增模式时只需在这里登记渲染器
@OnlyIn(Dist.CLIENT)
final class EffectRenderer {

    private static final Map<ColorfulText.Mode, Effect> RENDERERS = Map.of(
            ColorfulText.Mode.GRADIENT, new Gradient(),
            ColorfulText.Mode.FLOW, new Flow(),
            ColorfulText.Mode.SNOW, new Snowflake());

    private EffectRenderer() {}

    static void render(RenderContext context) {
        Effect renderer = RENDERERS.get(context.segment().effect().mode());
        if (renderer == null) {
            renderFallback(context);
            return;
        }
        renderer.render(context);
    }

    static int rightMargin(ColorfulComponent.Segment segment) {
        if (segment.effect() == null) {
            return 0;
        }
        Effect renderer = RENDERERS.get(segment.effect().mode());
        return renderer == null ? 0 : renderer.rightMargin();
    }

    // 未登记的模式退回静态主色，保证文本始终可读
    private static void renderFallback(RenderContext context) {
        ColorfulText effect = context.segment().effect();
        context.font()
                .drawInBatch(
                        FormattedCharSequence.forward(
                                context.segment().text(),
                                context.segment().style().withColor(effect.fallbackColor())),
                        context.x(),
                        context.y(),
                        -1,
                        true,
                        context.pose(),
                        context.buffers(),
                        Font.DisplayMode.NORMAL,
                        0,
                        Effect.TRANSPARENT_LIGHT);
    }
}
