package com.murthinext.ae2pr.api.tooltip;

import com.murthinext.ae2pr.api.text.ColorfulText;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.inventory.tooltip.TooltipComponent;

public record ColorfulComponent(List<Segment> segments) implements TooltipComponent {

    private static final ColorfulText.StyledEffectConsumer<Boolean> EFFECT_FINDER =
            new ColorfulText.StyledEffectConsumer<>() {
                @Override
                public Optional<Boolean> accept(Style style, String text) {
                    return Optional.empty();
                }

                @Override
                public Optional<Boolean> acceptEffect(Style style, ColorfulText effect) {
                    return Optional.of(true);
                }
            };

    public ColorfulComponent(List<Segment> segments) {
        this.segments = List.copyOf(segments);
    }

    // 行内片段
    public record Segment(String text, Style style, ColorfulText effect) {

        Segment slice(int from, int to) {
            return new Segment(text.substring(from, to), style, effect);
        }
    }

    public static boolean containsEffect(FormattedText text) {
        return text.visit(EFFECT_FINDER, Style.EMPTY).isPresent();
    }

    public static boolean hasEffect(List<Segment> segments) {
        for (Segment segment : segments) {
            if (segment.effect() != null) {
                return true;
            }
        }
        return false;
    }

    public static List<Segment> collect(FormattedText text) {
        List<Segment> segments = new ArrayList<>();
        text.visit(new SegmentCollector(segments), Style.EMPTY);
        return segments;
    }

    private record SegmentCollector(List<Segment> segments) implements ColorfulText.StyledEffectConsumer<Void> {
        @Override
        public Optional<Void> accept(Style style, String text) {
            segments.add(new Segment(text, style, null));
            return Optional.empty();
        }

        @Override
        public Optional<Void> acceptEffect(Style style, ColorfulText effect) {
            segments.add(new Segment(effect.text(), style, effect));
            return Optional.empty();
        }
    }

    // 按换行拆分为多行片段集合
    public static List<List<Segment>> split(List<Segment> segments) {
        List<List<Segment>> lines = new ArrayList<>();
        List<Segment> current = new ArrayList<>();
        for (Segment segment : segments) {
            String text = segment.text();
            int length = text.length();
            int start = 0;
            while (start < length) {
                int newline = indexOfNewline(text, start);
                if (newline < 0) {
                    current.add(segment.slice(start, length));
                    break;
                }
                if (newline > start) {
                    current.add(segment.slice(start, newline));
                }
                lines.add(current);
                current = new ArrayList<>();
                // \r\n 视为一次换行
                start = newline + 1 < length && text.charAt(newline) == '\r' && text.charAt(newline + 1) == '\n'
                        ? newline + 2
                        : newline + 1;
            }
        }
        lines.add(current);
        return lines;
    }

    private static int indexOfNewline(String text, int from) {
        int lineFeed = text.indexOf('\n', from);
        int carriageReturn = text.indexOf('\r', from);
        if (lineFeed < 0) {
            return carriageReturn;
        }
        if (carriageReturn < 0) {
            return lineFeed;
        }
        return Math.min(lineFeed, carriageReturn);
    }

    public static Component toComponent(List<Segment> segments) {
        MutableComponent result = Component.empty();
        for (Segment segment : segments) {
            if (!segment.text().isEmpty()) {
                Style style = segment.effect() == null
                        ? segment.style()
                        : segment.style().withColor(segment.effect().fallbackColor());
                result.append(Component.literal(segment.text()).setStyle(style));
            }
        }
        return result;
    }
}
