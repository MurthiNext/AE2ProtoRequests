package com.murthinext.ae2pr.item.proto_terminal.ui;

import com.murthinext.ae2pr.api.util.ColorUtils;
import com.murthinext.ae2pr.api.util.MathUtils;
import com.murthinext.ae2pr.item.proto_terminal.story.StoryRunner;
import com.murthinext.ae2pr.item.proto_terminal.story.StoryRunner.Choice;
import com.murthinext.ae2pr.item.proto_terminal.story.model.Progress.ToolCall;
import com.murthinext.ae2pr.item.proto_terminal.story.model.StoryTree;
import com.murthinext.ae2pr.item.proto_terminal.ui.Playback.Entry;
import com.murthinext.ae2pr.item.proto_terminal.ui.graphics.TerminalPanel;
import com.murthinext.ae2pr.item.proto_terminal.ui.graphics.TerminalSvg;
import com.murthinext.ae2pr.item.proto_terminal.ui.vfx.ChoiceEffect;
import com.murthinext.ae2pr.item.proto_terminal.ui.vfx.ToolCallEffect;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
final class StoryPanel extends DetailPanel {

    private static final int HEADER_HEIGHT = 12;
    private static final int CARD_PAD_Y = 5;
    private static final int PLAIN_PAD_Y = 4;
    private static final float PAST_BAR_WIDTH = 1.0F;
    private static final int GROUP_GAP = 9;
    private static final int COMPACT_GAP = 4;
    private static final int TOOL_GAP = 4;
    private static final int CHOICE_HEIGHT = 20;
    private static final int CHOICE_GAP = 5;
    private static final int CHOICE_MAX_WIDTH = 244;
    private static final long CHOICE_REVEAL_DURATION = 360;
    private static final long CHOICE_REVEAL_STAGGER = 38;
    private static final float OPTION_ENTER_DISTANCE = 26.0F;
    private static final float LINE_ENTER_OFFSET_Y = 5.0F;
    private static final long LINE_COLOR_DURATION = 420;
    private static final int TEXT_PAST = 0xFF8FB2D1;

    private static final CardPalette SPOKEN_PALETTE =
            new CardPalette(0xFF0A1B32, 0xFF060F1E, 0xFF66D9FF, 0xFF2C4D6E, 0xFF2F587D, 0xFF172B40, 0.88F, 0.54F);
    private static final CardPalette OPTION_PALETTE =
            new CardPalette(0xFF0C2338, 0xFF061322, 0xFF5CE8D6, 0xFF295668, 0xFF2B6882, 0xFF173144, 0.86F, 0.56F);
    private static final CardPalette PLAIN_PALETTE = new CardPalette(
            0xFF071425, 0xFF050C18, TerminalPanel.BORDER, 0xFF2C4D6E, 0xFF2B4A68, 0xFF182A3D, 0.72F, 0.45F);

    private static final SpeakerColors SPOKEN_SPEAKER = new SpeakerColors(0xFF83D9FF, 0xFF658AA9);
    private static final SpeakerColors OPTION_SPEAKER = new SpeakerColors(0xFF78F2E4, 0xFF579796);

    private enum EntryKind {
        SPOKEN,
        OPTION,
        PLAIN,
        TOOL_CALL
    }

    private record CardPalette(
            int bgActive,
            int bgPast,
            int barActive,
            int barPast,
            int borderActive,
            int borderPast,
            float alphaActive,
            float alphaPast) {}

    private record SpeakerColors(int active, int past) {}

    private record LayoutBlock(
            EntryKind kind,
            Entry entry,
            boolean showHeader,
            int topY,
            int cardTopY,
            int cardHeight,
            List<String> visibleLines,
            boolean current,
            boolean showCursor) {}

    private record OptionHit(float x, float y, int width, int height, float slant, Choice choice) {

        boolean contains(double px, double py) {
            return TerminalPanel.contains(px, py, x, y, width, height, slant);
        }
    }

    private final List<LayoutBlock> blocks = new ArrayList<>();
    private final List<OptionHit> optionHits = new ArrayList<>();
    private Playback playback;
    private Entry lastEntry;
    private int lastChoiceCount;
    private boolean failureShown;
    private boolean autoScroll = true;

    StoryPanel(StoryTree story, StoryTree.Node node, StoryRunner runner, boolean unlocked) {
        super(story, node, runner);
        initialize(unlocked);
    }

    @Override
    protected boolean isLocked() {
        return super.isLocked() || playback == null || playback.failed();
    }

    @Override
    protected void onUnlock(boolean animateStatus) {
        blocks.clear();
        optionHits.clear();
        autoScroll = true;
        lastEntry = null;
        lastChoiceCount = 0;
        failureShown = false;
        playback = new Playback(
                runner, node, text -> Minecraft.getInstance().getNarrator().sayNow(Component.literal(text)));
        rebuildLayout();
        scroll = targetScroll;
    }

    @Override
    protected void updateContent(long now) {
        if (playback != null) {
            playback.update(now);
            rebuildLayout();
        }
    }

    @Override
    protected HeaderStatus resolveUnlockedStatus() {
        if (playback.playingToolCall()) {
            return HeaderStatus.CALLING;
        }
        return playback.finished() ? HeaderStatus.COMPLETED : HeaderStatus.ACTIVE;
    }

    private void rebuildLayout() {
        if (playback.failed()) {
            if (!failureShown) {
                failureShown = true;
                optionHits.clear();
                int lockTextWidth = Math.max(48, Math.round(cardSpan(true)) - CARD_PAD_X * 2);
                lockRows = ScriptText.wrap(
                        font,
                        Component.translatable("gui.ae2pr.proto_terminal.load_failed")
                                .getString(),
                        lockTextWidth);
                contentHeight = lockRows.size() * LINE_HEIGHT + 28;
            }
            return;
        }
        boolean choicesVisible = !playback.typing()
                && !playback.playingToolCall()
                && !playback.choices().isEmpty();
        int visibleChoiceCount = choicesVisible ? playback.choices().size() : 0;
        if (lastEntry != playback.current() || visibleChoiceCount > lastChoiceCount) {
            lastEntry = playback.current();
            autoScroll = true;
        }
        lastChoiceCount = visibleChoiceCount;

        blocks.clear();
        int span = Math.max(64, (int) Math.floor(cardSpan(false)));
        int textWidth = Math.max(32, span - CARD_PAD_X * 2 - 2);
        List<Entry> log = playback.log();
        int lastIndex = log.size() - 1;
        int cursorY = 4;
        EntryKind previousKind = null;
        String previousSpeaker = null;

        for (int i = 0; i < log.size(); i++) {
            Entry entry = log.get(i);
            boolean current = i == lastIndex;
            EntryKind kind = classify(entry);
            boolean sameSpeakerGroup = kind != EntryKind.TOOL_CALL
                    && kind != EntryKind.PLAIN
                    && previousKind != null
                    && previousKind != EntryKind.TOOL_CALL
                    && previousKind != EntryKind.PLAIN
                    && entry.speaker().equals(previousSpeaker);

            if (i > 0) {
                if (kind == EntryKind.TOOL_CALL && previousKind == EntryKind.TOOL_CALL) {
                    cursorY += TOOL_GAP;
                } else if (sameSpeakerGroup) {
                    cursorY += COMPACT_GAP;
                } else {
                    cursorY += GROUP_GAP;
                }
            }

            if (kind == EntryKind.TOOL_CALL) {
                ToolCall call = entry.toolCall();
                int cardHeight = ToolCallEffect.measureHeight(font, call, span);
                blocks.add(
                        new LayoutBlock(kind, entry, false, cursorY, cursorY, cardHeight, List.of(), current, false));
                cursorY += cardHeight;
                previousKind = kind;
                previousSpeaker = null;
                continue;
            }

            boolean showHeader = kind != EntryKind.PLAIN
                    && !sameSpeakerGroup
                    && !entry.speaker().isBlank();
            List<String> visibleLines = visibleLines(entry, textWidth, current && playback.typing());
            int cardTopY = cursorY + (showHeader ? HEADER_HEIGHT : 0);
            int padY = kind == EntryKind.PLAIN ? PLAIN_PAD_Y : CARD_PAD_Y;
            int cardHeight = padY * 2 + Math.max(1, visibleLines.size()) * LINE_HEIGHT - 2;
            blocks.add(new LayoutBlock(
                    kind,
                    entry,
                    showHeader,
                    cursorY,
                    cardTopY,
                    cardHeight,
                    visibleLines,
                    current,
                    current && playback.typing()));
            cursorY = cardTopY + cardHeight;
            previousKind = kind;
            previousSpeaker = entry.speaker();
        }

        int bottomPad = 14;
        if (visibleChoiceCount > 0) {
            bottomPad = Math.max(bottomPad, visibleChoiceCount * (CHOICE_HEIGHT + CHOICE_GAP) + 10);
        } else if (playback.waitingForAdvance()) {
            bottomPad = 18;
        }
        contentHeight = cursorY + bottomPad;
        targetScroll = autoScroll ? maxScroll() : Mth.clamp(targetScroll, 0, maxScroll());
    }

    private List<String> visibleLines(Entry entry, int textWidth, boolean isTyping) {
        int visible = isTyping ? playback.typedGlyphs() : entry.bodyLength();
        String body = entry.body();
        List<String> wrapped = entry.wrappedBody(font, textWidth);
        List<String> lines = new ArrayList<>(wrapped.size());
        int cursor = 0;
        for (String piece : wrapped) {
            int start = body.indexOf(piece, cursor);
            if (start < 0) {
                start = cursor;
            }
            cursor = start + piece.length();
            int remaining = visible - start;
            if (remaining <= 0) {
                break;
            }
            lines.add(piece.length() <= remaining ? piece : piece.substring(0, remaining));
        }
        if (lines.isEmpty()) {
            lines.add("");
        }
        return List.copyOf(lines);
    }

    private static EntryKind classify(Entry entry) {
        if (entry.isToolCall()) {
            return EntryKind.TOOL_CALL;
        }
        if (entry.isOption()) {
            return EntryKind.OPTION;
        }
        return entry.speaker().isBlank() ? EntryKind.PLAIN : EntryKind.SPOKEN;
    }

    @Override
    void save() {
        if (playback != null) {
            playback.save();
        }
    }

    @Override
    void click(double x, double y, int shift) {
        if (isLocked()) {
            return;
        }
        for (OptionHit hit : optionHits) {
            if (hit.contains(x, y)) {
                playback.choose(hit.choice());
                optionHits.clear();
                return;
            }
        }
        if (TerminalPanel.contains(x, y, X + shift, Y, WIDTH, HEIGHT, SLANT)) {
            playback.advance();
        }
    }

    @Override
    void scroll(double delta) {
        super.scroll(delta);
        autoScroll = targetScroll >= maxScroll() - 1;
    }

    @Override
    protected void renderContent(GuiGraphics graphics, long now, float reveal, int shift) {
        float scrollOffset = (float) scroll;
        float span = cardSpan(false);
        for (LayoutBlock block : blocks) {
            float topY = VIEW_TOP + block.topY() - scrollOffset;
            float bottomY = VIEW_TOP + block.cardTopY() + block.cardHeight() - scrollOffset;
            if (bottomY < VIEW_TOP - 8.0F || topY > VIEW_BOTTOM + 8.0F) {
                continue;
            }
            Entry entry = block.entry();
            float past = block.current()
                    ? 0.0F
                    : entry.pastStarted() < 0
                            ? 1.0F
                            : MathUtils.easeOutCubic((now - entry.pastStarted()) / (float) LINE_COLOR_DURATION);
            if (block.kind() == EntryKind.TOOL_CALL) {
                renderToolBlock(graphics, block, now, reveal, shift, scrollOffset, span, past);
            } else {
                renderDialogueBlock(graphics, block, now, reveal, shift, scrollOffset, span, past);
            }
        }
    }

    @Override
    protected void renderOverlay(
            GuiGraphics graphics, long now, float reveal, int shift, int mouseX, int mouseY, boolean interactive) {
        if (playback.waitingForAdvance()) {
            renderAdvanceMarker(graphics, now, reveal, shift);
        }
        renderOptions(graphics, now, shift, reveal, mouseX, mouseY, interactive);
    }

    private void renderToolBlock(
            GuiGraphics graphics,
            LayoutBlock block,
            long now,
            float reveal,
            int shift,
            float scrollOffset,
            float span,
            float past) {
        Entry entry = block.entry();
        ToolCall call = entry.toolCall();
        if (call == null) {
            return;
        }
        float cardY = VIEW_TOP + block.cardTopY() - scrollOffset;
        float topLeftX = bandLeft(cardY) + shift;
        float enter = entry.enteredAt() < 0
                ? 1.0F
                : MathUtils.easeOutCubic((now - entry.enteredAt()) / (float) Playback.LINE_ENTER_DURATION);
        boolean running = entry.isToolRunning(now);
        float runProgress = entry.enteredAt() < 0
                ? 1.0F
                : Mth.clamp((now - entry.enteredAt()) / (float) Playback.TOOL_RUNNING_DURATION, 0.0F, 1.0F);
        long settleDuration = Playback.toolSettleDuration(call);
        float settleProgress = entry.toolCompletedAt() <= 0
                ? 0.0F
                : Mth.clamp((now - entry.toolCompletedAt()) / (float) settleDuration, 0.0F, 1.0F);
        ToolCallEffect.RenderState state =
                new ToolCallEffect.RenderState(running, runProgress, settleProgress, past, enter, reveal);
        ToolCallEffect.render(graphics, font, topLeftX, cardY, span, block.cardHeight(), call, state, now);
    }

    private void renderDialogueBlock(
            GuiGraphics graphics,
            LayoutBlock block,
            long now,
            float reveal,
            int shift,
            float scrollOffset,
            float span,
            float past) {
        Entry entry = block.entry();
        long enterDuration = entry.isOption() ? Playback.OPTION_ENTER_DURATION : Playback.LINE_ENTER_DURATION;
        float enter = entry.enteredAt() < 0
                ? 1.0F
                : MathUtils.easeOutCubic((now - entry.enteredAt()) / (float) enterDuration);
        float alpha = reveal * enter;
        if (alpha < 4.0F / 255.0F) {
            return;
        }

        float headerY = VIEW_TOP + block.topY() - scrollOffset;
        float cardY = VIEW_TOP + block.cardTopY() - scrollOffset;
        int cardHeight = block.cardHeight();
        float cardSlant = TerminalPanel.slant(cardHeight);
        float topLeftX = bandLeft(cardY) + shift;
        float bottomLeftX = topLeftX - cardSlant;

        float offsetY = entry.isOption() ? 0.0F : (1.0F - enter) * LINE_ENTER_OFFSET_Y;
        float offsetX = entry.isOption() ? (1.0F - enter) * OPTION_ENTER_DISTANCE : -offsetY * TerminalPanel.EDGE_SLOPE;

        graphics.pose().pushPose();
        try {
            graphics.pose().translate(offsetX, offsetY, 0.0F);
            TerminalPanel.batch(graphics, () -> {
                if (block.showHeader()) {
                    renderSpeakerHeader(graphics, block, headerY, span, shift, past, alpha);
                }

                CardPalette palette = paletteFor(block.kind());
                int bgColor = ColorUtils.blendOpaque(palette.bgActive(), palette.bgPast(), past);
                int barColor = ColorUtils.blendOpaque(palette.barActive(), palette.barPast(), past);
                int borderColor = ColorUtils.blendOpaque(palette.borderActive(), palette.borderPast(), past);
                float bgAlpha = Mth.lerp(past, palette.alphaActive(), palette.alphaPast());

                TerminalPanel.panel(
                        graphics,
                        bottomLeftX,
                        cardY,
                        span + cardSlant,
                        cardHeight,
                        cardSlant,
                        ColorUtils.withAlpha(bgColor, alpha * bgAlpha),
                        ColorUtils.withAlpha(borderColor, alpha * Mth.lerp(past, 0.64F, 0.32F)));

                float barWidth = Mth.lerp(past, ACTIVE_BAR_WIDTH, PAST_BAR_WIDTH);
                int barArgb = ColorUtils.withAlpha(barColor, alpha * Mth.lerp(past, 0.95F, 0.62F));
                TerminalPanel.slantStrip(graphics, bottomLeftX, cardY, barWidth, cardHeight, cardSlant, barArgb);

                int textColor = ColorUtils.withAlpha(
                        ColorUtils.blendOpaque(TerminalPanel.TEXT, TEXT_PAST, past),
                        alpha * Mth.lerp(past, 1.0F, 0.88F));
                int padY = block.kind() == EntryKind.PLAIN ? PLAIN_PAD_Y : CARD_PAD_Y;
                List<String> lines = block.visibleLines();
                for (int i = 0; i < lines.size(); i++) {
                    String line = lines.get(i);
                    float lineY = cardY + padY + i * LINE_HEIGHT;
                    float lineX = bandLeft(lineY) + CARD_PAD_X + shift;
                    TerminalPanel.text(graphics, font, line, lineX, lineY, textColor);
                }

                if (block.showCursor() && !lines.isEmpty()) {
                    int lastLineIndex = lines.size() - 1;
                    float cursorY = cardY + padY + lastLineIndex * LINE_HEIGHT;
                    float cursorX =
                            bandLeft(cursorY) + CARD_PAD_X + shift + font.width(lines.get(lastLineIndex)) + 1.0F;
                    float blink = 0.35F + 0.65F * (0.5F + 0.5F * Mth.sin(now / 120.0F));
                    TerminalPanel.fill(
                            graphics,
                            cursorX,
                            cursorY,
                            cursorX + 3.0F,
                            cursorY + 8.0F,
                            ColorUtils.withAlpha(ACTIVE_CYAN, alpha * blink));
                }
            });
        } finally {
            graphics.pose().popPose();
        }
    }

    private static CardPalette paletteFor(EntryKind kind) {
        return switch (kind) {
            case OPTION -> OPTION_PALETTE;
            case PLAIN -> PLAIN_PALETTE;
            default -> SPOKEN_PALETTE;
        };
    }

    private void renderSpeakerHeader(
            GuiGraphics graphics, LayoutBlock block, float headerY, float span, int shift, float past, float alpha) {
        String speakerTag = "<" + block.entry().speaker() + ">";
        SpeakerColors colors = block.kind() == EntryKind.OPTION ? OPTION_SPEAKER : SPOKEN_SPEAKER;
        int accent = ColorUtils.blendOpaque(colors.active(), colors.past(), past);
        int nameColor = ColorUtils.withAlpha(accent, alpha * Mth.lerp(past, 0.96F, 0.78F));
        float labelX = bandLeft(headerY) + shift + 1.0F;
        String clipped = font.plainSubstrByWidth(speakerTag, Math.max(24, Math.round(span) - 12));
        TerminalPanel.text(graphics, font, clipped, labelX, headerY + 1.0F, nameColor);

        float ruleStart = labelX + font.width(clipped) + 6.0F;
        float ruleEnd = bandLeft(headerY + 5.0F) + span + shift - 2.0F;
        if (ruleEnd > ruleStart + 8.0F) {
            int ruleColor = ColorUtils.withAlpha(accent, alpha * Mth.lerp(past, 0.24F, 0.11F));
            TerminalPanel.batch(
                    graphics,
                    () -> TerminalPanel.line(
                            graphics, ruleStart, headerY + 5.0F, ruleEnd, headerY + 5.0F, ruleColor, 1.0F));
        }
    }

    private void renderAdvanceMarker(GuiGraphics graphics, long now, float reveal, int shift) {
        float blink = 0.55F + 0.45F * Mth.sin(now / 260.0F);
        float markerY = VIEW_BOTTOM - 12.0F + Mth.sin(now / 260.0F) * 1.5F;
        float markerX = bandRight(markerY, false) - SCROLLBAR_RESERVE - 12.0F + shift;
        int color = ColorUtils.withAlpha(TerminalPanel.ACCENT, reveal * blink);
        TerminalSvg.ADVANCE_MARKER.render(graphics, markerX - 2.0F, markerY - 2.0F, 12.0F, 8.0F, color, 0L);
    }

    private void renderOptions(
            GuiGraphics graphics, long now, int shift, float reveal, int mouseX, int mouseY, boolean interactive) {
        optionHits.clear();
        if (playback.typing() || playback.playingToolCall() || !interactive) {
            return;
        }
        List<Choice> choices = playback.choices();
        int bottom = Y + HEIGHT - 14;
        float choiceSlant = TerminalPanel.slant(CHOICE_HEIGHT);
        for (int i = 0; i < choices.size(); i++) {
            Choice option = choices.get(i);
            float progress = playback.choiceStarted() < 0
                    ? 1
                    : Mth.clamp(
                            (now - playback.choiceStarted() - Math.min(i, 5) * CHOICE_REVEAL_STAGGER)
                                    / (float) CHOICE_REVEAL_DURATION,
                            0,
                            1);
            if (progress <= 0) {
                continue;
            }
            float appear = MathUtils.easeOutCubic(progress);
            String text = ScriptText.plainOf(option.text());
            int width = Mth.clamp(font.width(text) + 26, 56, CHOICE_MAX_WIDTH);
            int y = bottom - CHOICE_HEIGHT - i * (CHOICE_HEIGHT + CHOICE_GAP);
            int x = Math.round(outerRight(y) - BAND_PAD_RIGHT - width + (1 - appear) * 12) + shift;
            boolean hovered = TerminalPanel.contains(mouseX, mouseY, x, y, width, CHOICE_HEIGHT, choiceSlant);
            ChoiceEffect.render(
                    graphics,
                    font,
                    x,
                    y,
                    width,
                    CHOICE_HEIGHT,
                    font.plainSubstrByWidth(text, width - 20),
                    hovered,
                    reveal,
                    progress,
                    now,
                    option.index());
            optionHits.add(new OptionHit(x, y, width, CHOICE_HEIGHT, choiceSlant, option));
        }
    }
}
