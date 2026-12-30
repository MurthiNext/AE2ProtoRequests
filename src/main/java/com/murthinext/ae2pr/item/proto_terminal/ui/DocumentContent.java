package com.murthinext.ae2pr.item.proto_terminal.ui;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
final class DocumentContent {

    private static final String BREAK_PUNCTUATION = "，。、；：！？…～·,.;:!?)]}\"'》」』】〕〉”）’";
    private static final float MIN_BREAK_FRACTION = 0.5F;

    enum BlockKind {
        HEADING_1,
        HEADING_2,
        HEADING_3,
        PARAGRAPH,
        QUOTE,
        LIST_ITEM,
        RULE
    }

    enum InlineStyle {
        NORMAL,
        BOLD,
        ITALIC,
        CODE
    }

    record Span(String text, InlineStyle style) {}

    record StyledLine(List<Span> spans) {}

    record Block(BlockKind kind, List<List<Span>> paragraphs) {}

    private DocumentContent() {}

    static List<Block> parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        String normalized = raw.replace("\r\n", "\n").replace('\r', '\n');
        String[] rawLines = normalized.split("\n", -1);
        List<Block> blocks = new ArrayList<>();
        List<List<Span>> pendingParagraph = new ArrayList<>();
        List<List<Span>> pendingQuote = new ArrayList<>();

        for (String rawLine : rawLines) {
            String trimmed = rawLine.strip();
            if (trimmed.isEmpty()) {
                flushParagraph(blocks, pendingParagraph);
                flushQuote(blocks, pendingQuote);
                continue;
            }
            if (isRule(trimmed)) {
                flushParagraph(blocks, pendingParagraph);
                flushQuote(blocks, pendingQuote);
                blocks.add(new Block(BlockKind.RULE, List.of()));
                continue;
            }
            if (trimmed.startsWith("### ")) {
                flushParagraph(blocks, pendingParagraph);
                flushQuote(blocks, pendingQuote);
                blocks.add(new Block(
                        BlockKind.HEADING_3,
                        List.of(parseInline(trimmed.substring(4).strip()))));
                continue;
            }
            if (trimmed.startsWith("## ")) {
                flushParagraph(blocks, pendingParagraph);
                flushQuote(blocks, pendingQuote);
                blocks.add(new Block(
                        BlockKind.HEADING_2,
                        List.of(parseInline(trimmed.substring(3).strip()))));
                continue;
            }
            if (trimmed.startsWith("# ")) {
                flushParagraph(blocks, pendingParagraph);
                flushQuote(blocks, pendingQuote);
                blocks.add(new Block(
                        BlockKind.HEADING_1,
                        List.of(parseInline(trimmed.substring(2).strip()))));
                continue;
            }
            if (trimmed.startsWith(">")) {
                flushParagraph(blocks, pendingParagraph);
                String quoteText = trimmed.substring(1).stripLeading();
                pendingQuote.add(parseInline(quoteText));
                continue;
            }
            if (trimmed.startsWith("- ") || trimmed.startsWith("* ")) {
                flushParagraph(blocks, pendingParagraph);
                flushQuote(blocks, pendingQuote);
                blocks.add(new Block(
                        BlockKind.LIST_ITEM,
                        List.of(parseInline(trimmed.substring(2).strip()))));
                continue;
            }
            flushQuote(blocks, pendingQuote);
            pendingParagraph.add(parseInline(rawLine.stripTrailing()));
        }
        flushParagraph(blocks, pendingParagraph);
        flushQuote(blocks, pendingQuote);
        return List.copyOf(blocks);
    }

    static List<StyledLine> wrap(Font font, List<List<Span>> logicalLines, int maxWidth, boolean forceBold) {
        int budget = Math.max(24, maxWidth);
        List<StyledLine> wrapped = new ArrayList<>();
        for (List<Span> spans : logicalLines) {
            if (spans.isEmpty() || spans.stream().allMatch(span -> span.text().isEmpty())) {
                wrapped.add(new StyledLine(List.of()));
                continue;
            }
            wrapLogicalLine(font, spans, budget, forceBold, wrapped);
        }
        return List.copyOf(wrapped);
    }

    static Component styledComponent(Span span, boolean forceBold) {
        MutableComponent component = Component.literal(span.text());
        Style style = Style.EMPTY;
        if (forceBold || span.style() == InlineStyle.BOLD) {
            style = style.withBold(true);
        }
        if (span.style() == InlineStyle.ITALIC) {
            style = style.withItalic(true);
        }
        return component.withStyle(style);
    }

    static int measureWidth(Font font, Span span, boolean forceBold) {
        if (span.text().isEmpty()) {
            return 0;
        }
        if (!forceBold && span.style() == InlineStyle.NORMAL) {
            return font.width(span.text());
        }
        return font.width(styledComponent(span, forceBold));
    }

    private static void flushParagraph(List<Block> blocks, List<List<Span>> pending) {
        if (!pending.isEmpty()) {
            blocks.add(new Block(BlockKind.PARAGRAPH, List.copyOf(pending)));
            pending.clear();
        }
    }

    private static void flushQuote(List<Block> blocks, List<List<Span>> pending) {
        if (!pending.isEmpty()) {
            blocks.add(new Block(BlockKind.QUOTE, List.copyOf(pending)));
            pending.clear();
        }
    }

    private static boolean isRule(String line) {
        if (line.length() < 3) {
            return false;
        }
        char marker = line.charAt(0);
        if (marker != '-' && marker != '*' && marker != '_') {
            return false;
        }
        int count = 0;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == marker) {
                count++;
            } else if (c != ' ') {
                return false;
            }
        }
        return count >= 3;
    }

    private static List<Span> parseInline(String text) {
        if (text.isEmpty()) {
            return List.of();
        }
        List<Span> spans = new ArrayList<>();
        StringBuilder buffer = new StringBuilder();
        int i = 0;
        int len = text.length();
        while (i < len) {
            char c = text.charAt(i);
            if (c == '\\' && i + 1 < len) {
                char next = text.charAt(i + 1);
                if (next == '*' || next == '`' || next == '\\' || next == '#' || next == '>') {
                    buffer.append(next);
                    i += 2;
                    continue;
                }
            }
            if (c == '`') {
                int end = text.indexOf('`', i + 1);
                if (end > i + 1) {
                    flushSpan(spans, buffer, InlineStyle.NORMAL);
                    spans.add(new Span(text.substring(i + 1, end), InlineStyle.CODE));
                    i = end + 1;
                    continue;
                }
            }
            if (c == '*' && i + 1 < len && text.charAt(i + 1) == '*') {
                int end = text.indexOf("**", i + 2);
                if (end > i + 2) {
                    flushSpan(spans, buffer, InlineStyle.NORMAL);
                    spans.add(new Span(text.substring(i + 2, end), InlineStyle.BOLD));
                    i = end + 2;
                    continue;
                }
            }
            if (c == '*') {
                int end = text.indexOf('*', i + 1);
                if (end > i + 1) {
                    flushSpan(spans, buffer, InlineStyle.NORMAL);
                    spans.add(new Span(text.substring(i + 1, end), InlineStyle.ITALIC));
                    i = end + 1;
                    continue;
                }
            }
            buffer.append(c);
            i++;
        }
        flushSpan(spans, buffer, InlineStyle.NORMAL);
        return List.copyOf(spans);
    }

    private static void flushSpan(List<Span> spans, StringBuilder buffer, InlineStyle style) {
        if (buffer.length() > 0) {
            spans.add(new Span(buffer.toString(), style));
            buffer.setLength(0);
        }
    }

    private static void wrapLogicalLine(
            Font font, List<Span> spans, int maxWidth, boolean forceBold, List<StyledLine> out) {
        StringBuilder flat = new StringBuilder();
        List<InlineStyle> styles = new ArrayList<>();
        for (Span span : spans) {
            String text = span.text();
            flat.append(text);
            for (int i = 0; i < text.length(); i++) {
                styles.add(span.style());
            }
        }
        String fullText = flat.toString();
        int total = fullText.length();
        int start = 0;
        while (start < total) {
            int end = findLineBreak(font, fullText, styles, start, maxWidth, forceBold);
            out.add(new StyledLine(sliceSpans(fullText, styles, start, end)));
            start = end;
            while (start < total && fullText.charAt(start) == ' ') {
                start++;
            }
        }
    }

    private static int findLineBreak(
            Font font, String text, List<InlineStyle> styles, int start, int maxWidth, boolean forceBold) {
        int total = text.length();
        int width = 0;
        int end = start;
        int lastPunctuationEnd = -1;
        int lastPunctuationWidth = 0;
        while (end < total) {
            char ch = text.charAt(end);
            int charWidth = charWidth(font, ch, styles.get(end), forceBold);
            if (end > start && width + charWidth > maxWidth) {
                break;
            }
            width += charWidth;
            end++;
            if (BREAK_PUNCTUATION.indexOf(ch) >= 0) {
                lastPunctuationEnd = end;
                lastPunctuationWidth = width;
            }
        }
        if (end < total && lastPunctuationEnd > start && lastPunctuationWidth >= maxWidth * MIN_BREAK_FRACTION) {
            return lastPunctuationEnd;
        }
        return Math.max(start + 1, end);
    }

    private static int charWidth(Font font, char ch, InlineStyle style, boolean forceBold) {
        String s = String.valueOf(ch);
        if (forceBold || style == InlineStyle.BOLD) {
            Style textStyle = Style.EMPTY.withBold(true);
            if (style == InlineStyle.ITALIC) {
                textStyle = textStyle.withItalic(true);
            }
            return font.width(Component.literal(s).withStyle(textStyle));
        }
        if (style == InlineStyle.ITALIC) {
            return font.width(Component.literal(s).withStyle(ChatFormatting.ITALIC));
        }
        return font.width(s);
    }

    private static List<Span> sliceSpans(String text, List<InlineStyle> styles, int start, int end) {
        List<Span> result = new ArrayList<>();
        int cursor = start;
        while (cursor < end) {
            InlineStyle style = styles.get(cursor);
            int next = cursor + 1;
            while (next < end && styles.get(next) == style) {
                next++;
            }
            result.add(new Span(text.substring(cursor, next), style));
            cursor = next;
        }
        return List.copyOf(result);
    }
}
