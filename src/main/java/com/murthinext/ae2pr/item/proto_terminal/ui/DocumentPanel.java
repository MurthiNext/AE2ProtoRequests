package com.murthinext.ae2pr.item.proto_terminal.ui;

import com.murthinext.ae2pr.api.util.ColorUtils;
import com.murthinext.ae2pr.item.proto_terminal.story.StoryRunner;
import com.murthinext.ae2pr.item.proto_terminal.story.client.StoryClient;
import com.murthinext.ae2pr.item.proto_terminal.story.model.StoryTree;
import com.murthinext.ae2pr.item.proto_terminal.ui.DocumentContent.Block;
import com.murthinext.ae2pr.item.proto_terminal.ui.DocumentContent.BlockKind;
import com.murthinext.ae2pr.item.proto_terminal.ui.DocumentContent.InlineStyle;
import com.murthinext.ae2pr.item.proto_terminal.ui.DocumentContent.Span;
import com.murthinext.ae2pr.item.proto_terminal.ui.DocumentContent.StyledLine;
import com.murthinext.ae2pr.item.proto_terminal.ui.graphics.TerminalPanel;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
final class DocumentPanel extends DetailPanel {

    private static final int CONTENT_INDENT = 4;
    private static final int QUOTE_PAD_X = 10;
    private static final int QUOTE_PAD_Y = 5;
    private static final int LIST_INDENT = 14;
    private static final int HEADING_1_LINE_HEIGHT = 14;
    private static final int PARAGRAPH_GAP = 8;
    private static final int HEADING_GAP_BEFORE = 11;
    private static final int HEADING_GAP_AFTER = 6;
    private static final int LIST_GAP = 4;
    private static final int RULE_HEIGHT = 11;

    private static final int COLOR_HEADING_1 = 0xFFEDF6FF;
    private static final int COLOR_HEADING_2 = 0xFF9AD8FF;
    private static final int COLOR_HEADING_3 = 0xFFAED4EE;
    private static final int COLOR_BOLD = 0xFFF2F9FF;
    private static final int COLOR_ITALIC = 0xFFB8D4EC;
    private static final int COLOR_CODE = 0xFF7BE8FF;
    private static final int COLOR_QUOTE_TEXT = 0xFFAEC8E2;
    private static final int COLOR_QUOTE_BG = 0xFF061324;
    private static final int COLOR_QUOTE_BORDER = 0xFF284764;
    private static final int COLOR_RULE = 0xFF3E678E;

    private record LaidOutBlock(BlockKind kind, int topY, int height, List<StyledLine> lines) {}

    private final List<LaidOutBlock> blocks = new ArrayList<>();

    DocumentPanel(StoryTree story, StoryTree.Node node, StoryRunner runner, boolean unlocked) {
        super(story, node, runner);
        initialize(unlocked);
    }

    @Override
    protected void onUnlock(boolean animateStatus) {
        buildLayout();
        if (runner != null && runner.markDocumentRead(node.id())) {
            StoryClient.recordProgress(runner.snapshot(), node.id());
        }
    }

    @Override
    protected void updateContent(long now) {}

    @Override
    protected HeaderStatus resolveUnlockedStatus() {
        return HeaderStatus.ACTIVE;
    }

    private void buildLayout() {
        blocks.clear();
        int span = Math.max(64, (int) Math.floor(cardSpan(false)));
        List<Block> parsed = DocumentContent.parse(node.documentContent());
        int cursorY = 6;
        BlockKind previousKind = null;

        for (Block block : parsed) {
            if (previousKind != null) {
                cursorY += gapBetween(previousKind, block.kind());
            }
            if (block.kind() == BlockKind.RULE) {
                blocks.add(new LaidOutBlock(BlockKind.RULE, cursorY, RULE_HEIGHT, List.of()));
                cursorY += RULE_HEIGHT;
                previousKind = block.kind();
                continue;
            }
            int textBudget = switch (block.kind()) {
                case QUOTE -> Math.max(32, span - QUOTE_PAD_X * 2 - 2);
                case LIST_ITEM -> Math.max(32, span - CONTENT_INDENT - LIST_INDENT - 2);
                case HEADING_1, HEADING_2 -> Math.max(32, span - CONTENT_INDENT - 10);
                default -> Math.max(32, span - CONTENT_INDENT * 2);
            };
            boolean heading = block.kind() == BlockKind.HEADING_1
                    || block.kind() == BlockKind.HEADING_2
                    || block.kind() == BlockKind.HEADING_3;
            List<StyledLine> lines = DocumentContent.wrap(font, block.paragraphs(), textBudget, heading);
            int lineHeight = block.kind() == BlockKind.HEADING_1 ? HEADING_1_LINE_HEIGHT : LINE_HEIGHT;
            int height = switch (block.kind()) {
                case HEADING_1 -> lines.size() * lineHeight + 5;
                case QUOTE -> QUOTE_PAD_Y * 2 + Math.max(1, lines.size()) * lineHeight - 2;
                default -> Math.max(1, lines.size()) * lineHeight;
            };
            blocks.add(new LaidOutBlock(block.kind(), cursorY, height, lines));
            cursorY += height;
            previousKind = block.kind();
        }
        contentHeight = cursorY + 14;
        scroll = 0;
        targetScroll = 0;
    }

    private static int gapBetween(BlockKind prev, BlockKind next) {
        if (next == BlockKind.HEADING_1 || next == BlockKind.HEADING_2 || next == BlockKind.HEADING_3) {
            return HEADING_GAP_BEFORE;
        }
        if (prev == BlockKind.HEADING_1 || prev == BlockKind.HEADING_2 || prev == BlockKind.HEADING_3) {
            return HEADING_GAP_AFTER;
        }
        if (prev == BlockKind.LIST_ITEM && next == BlockKind.LIST_ITEM) {
            return LIST_GAP;
        }
        return PARAGRAPH_GAP;
    }

    @Override
    protected void renderContent(GuiGraphics graphics, long now, float reveal, int shift) {
        float scrollOffset = (float) scroll;
        float span = cardSpan(false);
        for (LaidOutBlock block : blocks) {
            float topY = VIEW_TOP + block.topY() - scrollOffset;
            float bottomY = topY + block.height();
            if (bottomY < VIEW_TOP - 8.0F || topY > VIEW_BOTTOM + 8.0F) {
                continue;
            }
            switch (block.kind()) {
                case HEADING_1 -> renderHeading1(graphics, block, topY, span, reveal, shift);
                case HEADING_2 -> renderHeading2(graphics, block, topY, reveal, shift);
                case HEADING_3 -> renderHeading3(graphics, block, topY, reveal, shift);
                case QUOTE -> renderQuote(graphics, block, topY, span, reveal, shift);
                case LIST_ITEM -> renderListItem(graphics, block, topY, reveal, shift);
                case RULE -> renderRule(graphics, topY, span, reveal, shift);
                case PARAGRAPH ->
                    renderLines(
                            graphics,
                            block.lines(),
                            topY,
                            CONTENT_INDENT,
                            LINE_HEIGHT,
                            TerminalPanel.TEXT,
                            false,
                            reveal,
                            shift);
            }
        }
    }

    private void renderHeading1(
            GuiGraphics graphics, LaidOutBlock block, float topY, float span, float reveal, int shift) {
        renderLines(
                graphics,
                block.lines(),
                topY,
                CONTENT_INDENT,
                HEADING_1_LINE_HEIGHT,
                COLOR_HEADING_1,
                true,
                reveal,
                shift);
        float ruleY = topY + block.height() - 2.5F;
        float leftX = bandLeft(ruleY) + CONTENT_INDENT + shift;
        float rightX = bandLeft(ruleY) + span - 4.0F + shift;
        float accentEnd = Math.min(rightX, leftX + 32.0F);
        TerminalPanel.batch(graphics, () -> {
            TerminalPanel.line(
                    graphics, leftX, ruleY, accentEnd, ruleY, ColorUtils.withAlpha(ACTIVE_CYAN, reveal * 0.72F), 1.4F);
            if (rightX > accentEnd + 3.0F) {
                TerminalPanel.line(
                        graphics,
                        accentEnd + 3.0F,
                        ruleY,
                        rightX,
                        ruleY,
                        ColorUtils.withAlpha(COLOR_RULE, reveal * 0.42F),
                        1.0F);
            }
        });
    }

    private void renderHeading2(GuiGraphics graphics, LaidOutBlock block, float topY, float reveal, int shift) {
        float barTop = topY + 1.0F;
        float barHeight = Math.max(8.0F, block.height() - 3.0F);
        float barSlant = TerminalPanel.slant(barHeight);
        float bottomLeftX = bandLeft(barTop) + CONTENT_INDENT + shift - barSlant;
        TerminalPanel.slantStrip(
                graphics,
                bottomLeftX,
                barTop,
                1.8F,
                barHeight,
                barSlant,
                ColorUtils.withAlpha(TerminalPanel.ACCENT, reveal * 0.85F));
        renderLines(
                graphics, block.lines(), topY, CONTENT_INDENT + 7, LINE_HEIGHT, COLOR_HEADING_2, true, reveal, shift);
    }

    private void renderHeading3(GuiGraphics graphics, LaidOutBlock block, float topY, float reveal, int shift) {
        renderLines(graphics, block.lines(), topY, CONTENT_INDENT, LINE_HEIGHT, COLOR_HEADING_3, true, reveal, shift);
    }

    private void renderQuote(
            GuiGraphics graphics, LaidOutBlock block, float topY, float span, float reveal, int shift) {
        int cardHeight = block.height();
        float cardSlant = TerminalPanel.slant(cardHeight);
        float topLeftX = bandLeft(topY) + shift;
        float bottomLeftX = topLeftX - cardSlant;
        TerminalPanel.panel(
                graphics,
                bottomLeftX,
                topY,
                span + cardSlant,
                cardHeight,
                cardSlant,
                ColorUtils.withAlpha(COLOR_QUOTE_BG, reveal * 0.62F),
                ColorUtils.withAlpha(COLOR_QUOTE_BORDER, reveal * 0.42F));
        TerminalPanel.slantStrip(
                graphics,
                bottomLeftX,
                topY,
                1.5F,
                cardHeight,
                cardSlant,
                ColorUtils.withAlpha(TerminalPanel.ACCENT, reveal * 0.72F));
        renderLines(
                graphics,
                block.lines(),
                topY + QUOTE_PAD_Y,
                QUOTE_PAD_X,
                LINE_HEIGHT,
                COLOR_QUOTE_TEXT,
                false,
                reveal,
                shift);
    }

    private void renderListItem(GuiGraphics graphics, LaidOutBlock block, float topY, float reveal, int shift) {
        float bulletY = topY + 3.0F;
        float bulletX = bandLeft(bulletY) + CONTENT_INDENT + 4.0F + shift;
        TerminalPanel.fill(
                graphics,
                bulletX,
                bulletY,
                bulletX + 3.0F,
                bulletY + 3.0F,
                ColorUtils.withAlpha(TerminalPanel.ACCENT, reveal * 0.86F));
        renderLines(
                graphics,
                block.lines(),
                topY,
                CONTENT_INDENT + LIST_INDENT,
                LINE_HEIGHT,
                TerminalPanel.TEXT,
                false,
                reveal,
                shift);
    }

    private void renderRule(GuiGraphics graphics, float topY, float span, float reveal, int shift) {
        float lineY = topY + RULE_HEIGHT * 0.5F;
        float leftX = bandLeft(lineY) + CONTENT_INDENT + shift;
        float rightX = bandLeft(lineY) + span - CONTENT_INDENT + shift;
        TerminalPanel.batch(
                graphics,
                () -> TerminalPanel.line(
                        graphics, leftX, lineY, rightX, lineY, ColorUtils.withAlpha(COLOR_RULE, reveal * 0.58F), 1.0F));
    }

    private void renderLines(
            GuiGraphics graphics,
            List<StyledLine> lines,
            float startY,
            float indentX,
            int lineHeight,
            int baseColor,
            boolean forceBold,
            float reveal,
            int shift) {
        TerminalPanel.batch(graphics, () -> {
            for (int i = 0; i < lines.size(); i++) {
                float lineY = startY + i * lineHeight;
                if (lineY + lineHeight < VIEW_TOP || lineY > VIEW_BOTTOM) {
                    continue;
                }
                float cursorX = bandLeft(lineY) + indentX + shift;
                for (Span span : lines.get(i).spans()) {
                    if (span.text().isEmpty()) {
                        continue;
                    }
                    int color = ColorUtils.withAlpha(colorFor(span.style(), baseColor), reveal);
                    if (!forceBold && span.style() == InlineStyle.NORMAL) {
                        TerminalPanel.text(graphics, font, span.text(), cursorX, lineY, color);
                    } else {
                        TerminalPanel.text(
                                graphics,
                                font,
                                DocumentContent.styledComponent(span, forceBold),
                                cursorX,
                                lineY,
                                color);
                    }
                    cursorX += DocumentContent.measureWidth(font, span, forceBold);
                }
            }
        });
    }

    private static int colorFor(InlineStyle style, int baseColor) {
        return switch (style) {
            case BOLD -> COLOR_BOLD;
            case ITALIC -> COLOR_ITALIC;
            case CODE -> COLOR_CODE;
            case NORMAL -> baseColor;
        };
    }
}
