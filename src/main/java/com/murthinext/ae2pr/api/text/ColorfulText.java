package com.murthinext.ae2pr.api.text;

import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/**
 * 自带配色排布的特效文本内容。
 * <p>
 * 普通界面按字符写入颜色，物品 Tooltip 内由客户端接管为动态渲染。原版无法序列化自定义
 * {@link ComponentContents}，因此不要把它交给方块名、菜单标题等会经网络同步的文本。
 * <p>
 * 统一经 {@link #component(String, Mode, float, int...)} 生成；新增模式时在 {@link Mode}
 * 与客户端渲染调度中各登记一次即可。
 */
public record ColorfulText(String text, Mode mode, int[] colors, float speed) implements ComponentContents {

    public static final float DEFAULT_SPEED = 1.0F;
    private static final float SPEED = 0.5F;

    public enum Mode {
        GRADIENT(SPEED),
        FLOW(SPEED),
        SNOW(DEFAULT_SPEED);

        private final float speed;

        Mode(float speed) {
            this.speed = speed;
        }

        public float speed() {
            return speed;
        }
    }

    public interface StyledEffectConsumer<T> extends FormattedText.StyledContentConsumer<T> {
        Optional<T> acceptEffect(Style style, ColorfulText effect);
    }

    public ColorfulText {
        colors = normalize(colors);
        speed = speed > 0.0F ? speed : DEFAULT_SPEED;
    }

    @Override
    public int[] colors() {
        return colors.clone();
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        return obj instanceof ColorfulText other
                && Float.compare(speed, other.speed) == 0
                && mode == other.mode
                && Objects.equals(text, other.text)
                && Arrays.equals(colors, other.colors);
    }

    @Override
    public int hashCode() {
        int result = Objects.hash(text, mode, speed);
        return 31 * result + Arrays.hashCode(colors);
    }

    // 统一出口：按模式生成可放进 Tooltip 的特效文本
    public static MutableComponent component(String text, Mode mode, float speed, int... colors) {
        return MutableComponent.create(of(text, mode, speed, colors));
    }

    public static MutableComponent component(String text, Mode mode, int... colors) {
        return component(text, mode, DEFAULT_SPEED, colors);
    }

    public static ColorfulText of(String text, Mode mode, float speed, int... colors) {
        return new ColorfulText(text, mode, colors, speed);
    }

    public static ColorfulText gradient(String text, float speed, int... colors) {
        return of(text, Mode.GRADIENT, speed, colors);
    }

    public static ColorfulText flow(String text, float speed, int... colors) {
        return of(text, Mode.FLOW, speed, colors);
    }

    public static ColorfulText snow(String text, float speed, int... colors) {
        return of(text, Mode.SNOW, speed, colors);
    }

    // 颜色统一按 RGB 处理
    private static int[] normalize(int[] colors) {
        if (colors == null || colors.length == 0) {
            return new int[] {0xFFFFFF};
        }
        int[] normalized = new int[colors.length];
        for (int i = 0; i < colors.length; i++) {
            normalized[i] = colors[i] & 0xFFFFFF;
        }
        return normalized;
    }

    // 按顺序取色，索引自动循环
    public int colorAt(int index) {
        return colors[Math.floorMod(index, colors.length)];
    }

    public static int mix(int[] colors, float fraction) {
        float scaled = Math.max(0.0F, Math.min(1.0F, fraction)) * (colors.length - 1);
        int index = (int) scaled;
        int from = colors[index];
        int to = colors[Math.min(index + 1, colors.length - 1)];
        return blend(from, to, scaled - index);
    }

    public static int blend(int from, int to, float delta) {
        float clamped = Math.max(0.0F, Math.min(1.0F, delta));
        return interpolate(from >>> 16 & 0xFF, to >>> 16 & 0xFF, clamped) << 16
                | interpolate(from >>> 8 & 0xFF, to >>> 8 & 0xFF, clamped) << 8
                | interpolate(from & 0xFF, to & 0xFF, clamped);
    }

    private static int interpolate(int from, int to, float delta) {
        return Math.round(from + (to - from) * delta);
    }

    public int fallbackColor() {
        return colors[0];
    }

    @Override
    public <T> Optional<T> visit(FormattedText.ContentConsumer<T> consumer) {
        return consumer.accept(text);
    }

    @Override
    public <T> Optional<T> visit(FormattedText.StyledContentConsumer<T> consumer, Style style) {
        if (consumer instanceof StyledEffectConsumer<T> effectConsumer) {
            return effectConsumer.acceptEffect(style, this);
        }
        int count = Math.max(text.codePointCount(0, text.length()) - 1, 1);
        int offset = 0;
        for (int step = 0; offset < text.length(); step++) {
            int codePoint = text.codePointAt(offset);
            int color = mode == Mode.GRADIENT ? mix(colors, (float) step / count) : colorAt(step);
            Optional<T> result = consumer.accept(style.withColor(color), new String(Character.toChars(codePoint)));
            if (result.isPresent()) {
                return result;
            }
            offset += Character.charCount(codePoint);
        }
        return Optional.empty();
    }
}
