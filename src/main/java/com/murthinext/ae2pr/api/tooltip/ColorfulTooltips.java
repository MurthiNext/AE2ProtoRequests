package com.murthinext.ae2pr.api.tooltip;

import com.mojang.datafixers.util.Either;
import com.murthinext.ae2pr.api.tooltip.ColorfulComponent.Segment;
import com.murthinext.ae2pr.api.util.TextUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.StringDecomposer;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

// 统一处理物品 Tooltip 中的特效文本：标题动画、行拆分与组件替换
@OnlyIn(Dist.CLIENT)
public final class ColorfulTooltips {

    private static volatile BooleanSupplier colorfulEnabled = () -> true;

    private ColorfulTooltips() {}

    public static void setEnabledSupplier(BooleanSupplier supplier) {
        colorfulEnabled = Objects.requireNonNull(supplier, "supplier");
    }

    public static void replaceTitle(
            List<Either<FormattedText, TooltipComponent>> elements,
            ComponentContents original,
            ComponentContents animated) {
        if (elements.isEmpty() || !(elements.get(0).left().orElse(null) instanceof Component title)) {
            return;
        }
        Component result = replaceTitleName(title, original, animated);
        if (result != title) {
            elements.set(0, Either.left(result));
        }
    }

    private static Component replaceTitleName(
            Component component, ComponentContents original, ComponentContents animated) {
        if (original.equals(component.getContents())) {
            MutableComponent result = MutableComponent.create(animated).setStyle(component.getStyle());
            component.getSiblings().forEach(result::append);
            return result;
        }
        MutableComponent result = null;
        List<Component> siblings = component.getSiblings();
        for (int i = 0; i < siblings.size(); i++) {
            Component sibling = siblings.get(i);
            Component replacement = replaceTitleName(sibling, original, animated);
            if (replacement != sibling) {
                if (result == null) {
                    result = component.copy();
                }
                result.getSiblings().set(i, replacement);
            }
        }
        return result == null ? component : result;
    }

    // 元素列表中是否包含特效文本
    public static boolean containsEffect(List<Either<FormattedText, TooltipComponent>> elements) {
        for (Either<FormattedText, TooltipComponent> element : elements) {
            if (element.left().filter(ColorfulComponent::containsEffect).isPresent()) {
                return true;
            }
        }
        return false;
    }

    public static List<Either<FormattedText, TooltipComponent>> prepareElements(
            List<Either<FormattedText, TooltipComponent>> elements) {
        return prepareElements(elements, null, 0);
    }

    // 携带特效的文本行改由 TooltipComponent 渲染，其余保持原样
    public static List<Either<FormattedText, TooltipComponent>> prepareElements(
            List<Either<FormattedText, TooltipComponent>> elements, Font font, int maxWidth) {
        List<Either<FormattedText, TooltipComponent>> result = new ArrayList<>(elements.size());
        for (Either<FormattedText, TooltipComponent> element : elements) {
            element.ifLeft(text -> prepareText(text, result, font, maxWidth)).ifRight(component -> result.add(element));
        }
        return result;
    }

    private static void prepareText(
            FormattedText text, List<Either<FormattedText, TooltipComponent>> result, Font font, int maxWidth) {
        if (ColorfulComponent.containsEffect(text)) {
            List<Segment> segments = ColorfulComponent.collect(text);
            List<List<Segment>> lines =
                    font == null ? ColorfulComponent.split(segments) : wrap(segments, font, maxWidth);
            boolean colorful = colorfulEnabled.getAsBoolean();
            for (List<Segment> line : lines) {
                if (colorful && ColorfulComponent.hasEffect(line)) {
                    result.add(Either.right(new ColorfulComponent(line)));
                } else {
                    result.add(Either.left(ColorfulComponent.toComponent(line)));
                }
            }
            return;
        }
        for (Component line : splitLines(text)) {
            result.add(Either.left(line));
        }
    }

    // 先按换行拆行，再按可用宽度折行
    private static List<List<Segment>> wrap(List<Segment> segments, Font font, int maxWidth) {
        List<List<Segment>> lines = new ArrayList<>();
        for (List<Segment> line : ColorfulComponent.split(segments)) {
            lines.addAll(wrapLine(line, font, maxWidth));
        }
        return lines;
    }

    private static List<List<Segment>> wrapLine(List<Segment> segments, Font font, int maxWidth) {
        String plain = plainText(segments);
        if (maxWidth <= 0 || plain.isEmpty() || font.width(plain) <= maxWidth) {
            return List.of(segments);
        }
        List<List<Segment>> lines = new ArrayList<>();
        int start = 0;
        while (start < plain.length()) {
            int end = breakIndex(plain, start, font, maxWidth);
            lines.add(slice(segments, start, end));
            start = end;
            // 断行处的前导空格不再显示
            while (start < plain.length() && plain.charAt(start) == ' ') {
                start++;
            }
        }
        return lines;
    }

    private static int breakIndex(String plain, int start, Font font, int maxWidth) {
        String rest = plain.substring(start);
        int count = font.getSplitter().plainIndexAtWidth(rest, maxWidth, Style.EMPTY);
        if (start + count >= plain.length()) {
            return plain.length();
        }
        // 优先在空格处断开，否则硬断
        int space = plain.lastIndexOf(' ', start + count - 1);
        return space > start ? space : start + Math.max(count, 1);
    }

    private static List<Segment> slice(List<Segment> segments, int from, int to) {
        List<Segment> result = new ArrayList<>();
        int offset = 0;
        for (Segment segment : segments) {
            int length = segment.text().length();
            int begin = Math.max(from, offset);
            int end = Math.min(to, offset + length);
            if (begin < end) {
                result.add(segment.slice(begin - offset, end - offset));
            }
            offset += length;
        }
        return result;
    }

    private static String plainText(List<Segment> segments) {
        StringBuilder builder = new StringBuilder();
        for (Segment segment : segments) {
            builder.append(segment.text());
        }
        return builder.toString();
    }

    public static List<Component> splitLines(FormattedText text) {
        LineBuilder builder = new LineBuilder();
        StringDecomposer.iterateFormatted(text, Style.EMPTY, builder::accept);
        builder.finishLine();
        return builder.lines;
    }

    private static final class LineBuilder {
        private final List<Component> lines = new ArrayList<>();
        private final StringBuilder run = new StringBuilder();
        private MutableComponent line = Component.empty();
        private Style runStyle = Style.EMPTY;
        private boolean carriageReturn;

        private boolean accept(int index, Style style, int codePoint) {
            if (codePoint == '\n' && carriageReturn) {
                carriageReturn = false;
                return true;
            }
            carriageReturn = codePoint == '\r';
            if (TextUtils.isLineBreak(codePoint)) {
                finishLine();
            } else {
                if (!style.equals(runStyle)) {
                    finishRun();
                    runStyle = style;
                }
                run.appendCodePoint(codePoint);
            }
            return true;
        }

        private void finishRun() {
            if (!run.isEmpty()) {
                line.append(Component.literal(run.toString()).setStyle(runStyle));
                run.setLength(0);
            }
        }

        private void finishLine() {
            finishRun();
            lines.add(line);
            line = Component.empty();
        }
    }
}
