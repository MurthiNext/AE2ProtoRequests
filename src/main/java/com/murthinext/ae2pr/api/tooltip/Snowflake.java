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
        int[] colors = effect.colors();
        long step = (long) (context.now() / 1000.0D * effect.speed() * STEPS_PER_SECOND);
        Font font = context.font();
        String text = context.segment().text();
        int x = context.x();
        for (int i = 0, index = 0; i < text.length(); index++) {
            int codePoint = text.codePointAt(i);
            int next = i + Character.charCount(codePoint);
            String glyph = new String(Character.toChars(codePoint));
            long seed = noiseSeed(index, step);
            // 段落首尾字符不抖动，避免侵入相邻文本
            int jitter = i > 0 && next < text.length() && Math.floorMod(seed, 12) == 0
                    ? (int) ((seed >>> 8) % 3) - 1
                    : 0;
            font.drawInBatch(
                    FormattedCharSequence.forward(
                            glyph,
                            context.segment().style().withColor(snowColor(colors, index, step, seed))),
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

    private static long noiseSeed(int index, long step) {
        long seed = index * 0x9E3779B97F4A7C15L ^ step * 0xBF58476D1CE4E5B9L;
        seed ^= seed >>> 31;
        seed *= 0x94D049BB133111EBL;
        return seed ^ (seed >>> 29);
    }

    private static int snowColor(int[] colors, int index, long step, long seed) {
        int color = ColorfulText.mix(colors, (seed >>> 40) * 0x1.0p-24F);
        float wave = 0.5F + 0.5F * (float) Math.sin(index * 0.85F - step * 0.6F);
        color = ColorfulText.blend(color, 0xFFFFFF, wave * 0.18F);
        int roll = (int) seed & 0xFF;
        if (roll < 3) {
            return ColorfulText.blend(color, 0xFFFFFF, 0.85F);
        }
        if (roll < 9) {
            return ColorfulText.blend(color, 0x303030, 0.5F);
        }
        return color;
    }
}
