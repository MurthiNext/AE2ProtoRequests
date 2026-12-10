package com.murthinext.ae2pr.api.tooltip;

import com.murthinext.ae2pr.api.text.ColorfulText;
import net.minecraft.client.gui.Font;
import net.minecraft.util.FormattedCharSequence;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
final class Gradient implements Effect {

    private static final float LOOPS_PER_SECOND = 0.5F;

    @Override
    public void render(RenderContext context) {
        ColorfulText effect = context.segment().effect();
        float phase = (float) (context.now() / 1000.0D * effect.speed() * LOOPS_PER_SECOND % 1.0D);
        ColorfulBufferSource gradient = new ColorfulBufferSource(effect.colors());
        gradient.configure(context.buffers(), context.lineX(), context.lineWidth(), phase);
        context.font()
                .drawInBatch(
                        FormattedCharSequence.forward(
                                context.segment().text(), context.segment().style().withColor(0xFFFFFF)),
                        context.x(),
                        context.y(),
                        -1,
                        true,
                        context.pose(),
                        gradient,
                        Font.DisplayMode.NORMAL,
                        0,
                        TRANSPARENT_LIGHT);
    }
}
