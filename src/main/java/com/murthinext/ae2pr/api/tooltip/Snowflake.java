package com.murthinext.ae2pr.api.tooltip;

import com.murthinext.ae2pr.api.text.ColorfulText;
import net.minecraft.client.gui.Font;
import net.minecraft.util.FormattedCharSequence;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
final class Snowflake implements Effect {

    private static final float STEPS_PER_SECOND = 16.0F;

    @Override
    public int rightMargin() {
        return 2;
    }

    @Override
    public void render(RenderContext context) {
        ColorfulText effect = context.segment().effect();
        long step = (long) (context.now() / 1000.0D * effect.speed() * STEPS_PER_SECOND);
        Font font = context.font();
        String text = context.segment().text();
        int x = context.x();
        for (int i = 0, index = 0; i < text.length(); index++) {
            int codePoint = text.codePointAt(i);
            int next = i + Character.charCount(codePoint);
            String glyph = new String(Character.toChars(codePoint));
            long seed = effect.noiseSeed(index, step);
            // 段落首尾字符不抖动，避免侵入相邻文本
            int jitter = i > 0 && next < text.length() && Math.floorMod(seed, 12) == 0
                    ? (int) ((seed >>> 8) % 3) - 1
                    : 0;
            font.drawInBatch(
                    FormattedCharSequence.forward(
                            glyph,
                            context.segment().style().withColor(effect.snowColor(index, step))),
                    x + jitter,
                    context.y(),
                    -1,
                    true,
                    context.pose(),
                    context.buffers(),
                    Font.DisplayMode.NORMAL,
                    0,
                    TRANSPARENT_LIGHT);
            x += font.width(glyph);
            i = next;
        }
    }
}
