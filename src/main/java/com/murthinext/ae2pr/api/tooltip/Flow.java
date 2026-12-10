package com.murthinext.ae2pr.api.tooltip;

import com.murthinext.ae2pr.api.text.ColorfulText;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.util.FormattedCharSequence;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
final class Flow implements Effect {

    private static final float SWITCH_STEPS_PER_SECOND = 4.0F;

    @Override
    public void render(RenderContext context) {
        ColorfulText effect = context.segment().effect();
        int shift = (int) (context.now() / 1000.0D * effect.speed() * SWITCH_STEPS_PER_SECOND);
        List<FormattedCharSequence> characters = new ArrayList<>();
        int index = 0;
        for (int i = 0; i < context.segment().text().length(); index++) {
            int codePoint = context.segment().text().codePointAt(i);
            characters.add(FormattedCharSequence.codepoint(
                    codePoint, context.segment().style().withColor(effect.colorAt(index - shift))));
            i += Character.charCount(codePoint);
        }
        draw(context, FormattedCharSequence.composite(characters));
    }

    private static void draw(RenderContext context, FormattedCharSequence text) {
        Font font = context.font();
        font.drawInBatch(text, context.x(), context.y(), -1, true, context.pose(), context.buffers(),
                Font.DisplayMode.NORMAL, 0, TRANSPARENT_LIGHT);
    }
}
