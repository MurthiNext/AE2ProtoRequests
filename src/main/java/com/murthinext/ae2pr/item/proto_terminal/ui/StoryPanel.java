package com.murthinext.ae2pr.item.proto_terminal.ui;

import com.murthinext.ae2pr.item.proto_terminal.story.StoryRunner;
import com.murthinext.ae2pr.item.proto_terminal.story.StoryRunner.Choice;
import com.murthinext.ae2pr.item.proto_terminal.story.model.Progress.ToolCall;
import com.murthinext.ae2pr.item.proto_terminal.story.model.StoryTree;
import com.murthinext.ae2pr.item.proto_terminal.ui.Playback.Entry;
import com.murthinext.ae2pr.item.proto_terminal.ui.graphics.TerminalPanel;
import com.murthinext.ae2pr.item.proto_terminal.ui.vfx.ChoiceEffect;
import com.murthinext.ae2pr.item.proto_terminal.ui.vfx.ToolCallEffect;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;
import org.joml.Vector3f;

@OnlyIn(Dist.CLIENT)
final class StoryPanel {

    static final int X = 38;
    static final int Y = 58;
    static final int WIDTH = 472;
    static final int HEIGHT = 242;
    static final float SLANT = TerminalPanel.slant(HEIGHT);

    private static final float BAND_PAD_LEFT = 14.0F;
    private static final float BAND_PAD_RIGHT = 14.0F;
    private static final float IMAGE_RIGHT_RESERVE = 158.0F;
    private static final float SCROLLBAR_RESERVE = 10.0F;
    private static final float HEADER_BACK_RESERVE = 38.0F;
    private static final int TITLE_Y = 74;
    private static final int RULE_Y = 91;
    private static final float RULE_ACCENT_WIDTH = 46.0F;
    private static final int VIEW_TOP = 98;
    private static final int VIEW_BOTTOM = 286;
    private static final int LINE_HEIGHT = 12;
    private static final int HEADER_HEIGHT = 12;
    private static final int CARD_PAD_X = 9;
    private static final int CARD_PAD_Y = 5;
    private static final int PLAIN_PAD_Y = 4;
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
    private static final float SCROLL_SMOOTH_MILLIS = 70.0F;
    private static final long STATUS_ENTER_MS = 240;
    private static final long STATUS_INITIAL_DELAY_MS = 180;
    private static final long STATUS_HOLD_MS = 1400;
    private static final long STATUS_EXIT_MS = 240;
    private static final long STATUS_UNLOCK_MORPH_MS = 320;
    private static final long STATUS_COLOR_TRANSITION_MS = 280;

    private static final int ACTIVE_CYAN = 0xFF5CE8FF;
    private static final int FLASH_WHITE = 0xFFDDF6FF;
    private static final int UNLOCK_ACCENT = 0xFF5CE8D6;
    private static final int COMPLETED_GREEN = 0xFF56E3B6;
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

    private enum HeaderStatus {
        LOCKED,
        CALLING,
        COMPLETED,
        ACTIVE
    }

    private enum BadgeMode {
        NONE,
        LOCKED_PERSISTENT,
        UNLOCKED_TRANSITION,
        COMPLETED_NOTICE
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

    private record BadgeVisual(
            float slide,
            float width,
            int bgColor,
            int borderColor,
            int dotColor,
            int textColor,
            float textAlpha,
            String label,
            float sweepProgress) {}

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

    private final StoryTree.Node node;
    private final StoryRunner runner;
    private final Font font = Minecraft.getInstance().font;
    private final List<LayoutBlock> blocks = new ArrayList<>();
    private final List<OptionHit> optionHits = new ArrayList<>();
    private List<String> lockRows = List.of();
    private Playback playback;
    private Entry lastEntry;
    private int lastChoiceCount;
    private boolean failureShown;
    private int contentHeight;
    private double scroll;
    private double targetScroll;
    private long lastScrollUpdate = -1;
    private boolean autoScroll = true;

    private HeaderStatus currentStatus;
    private int statusColorFrom;
    private long statusColorChangedAt = -1;
    private BadgeMode badgeMode = BadgeMode.NONE;
    private long badgeStartedAt = -1;
    private long badgeExitAt = -1;

    StoryPanel(StoryTree story, StoryTree.Node node, StoryRunner runner, boolean unlocked) {
        this.node = node;
        this.runner = runner;
        if (unlocked) {
            unlock(false);
        } else {
            int lockTextWidth = Math.max(48, Math.round(cardSpan(true)) - CARD_PAD_X * 2);
            lockRows = ConditionFormatter.unlockTip(story, node).stream()
                    .flatMap(tip -> ScriptText.wrap(font, tip, lockTextWidth).stream())
                    .toList();
            contentHeight = lockRows.size() * LINE_HEIGHT + 28;
        }
        long now = Util.getMillis();
        currentStatus = resolveStatus();
        statusColorFrom = baseStatusColor(currentStatus, now);
        if (currentStatus == HeaderStatus.LOCKED) {
            badgeMode = BadgeMode.LOCKED_PERSISTENT;
            badgeStartedAt = now;
        } else if (currentStatus == HeaderStatus.COMPLETED) {
            badgeMode = BadgeMode.COMPLETED_NOTICE;
            badgeStartedAt = now + STATUS_INITIAL_DELAY_MS;
            badgeExitAt = badgeStartedAt + STATUS_ENTER_MS + STATUS_HOLD_MS;
        }
        Minecraft.getInstance()
                .getNarrator()
                .sayNow(isLocked() && !lockRows.isEmpty() ? Component.literal(lockRows.get(0)) : node.title());
    }

    StoryTree.Node node() {
        return node;
    }

    boolean awaitingUnlock() {
        return playback == null;
    }

    private boolean isLocked() {
        return playback == null || playback.failed();
    }

    void unlock() {
        unlock(true);
    }

    private void unlock(boolean animateStatus) {
        lockRows = List.of();
        blocks.clear();
        optionHits.clear();
        scroll = 0;
        targetScroll = 0;
        lastScrollUpdate = -1;
        autoScroll = true;
        lastEntry = null;
        lastChoiceCount = 0;
        playback = new Playback(
                runner, node, text -> Minecraft.getInstance().getNarrator().sayNow(Component.literal(text)));
        rebuildLayout();
        scroll = targetScroll;
        if (animateStatus) {
            updateStatus(Util.getMillis());
        }
    }

    void update(long now) {
        if (playback != null) {
            playback.update(now);
            rebuildLayout();
        }
        updateStatus(now);
        if (lastScrollUpdate < 0) {
            scroll = targetScroll;
            lastScrollUpdate = now;
        } else {
            long deltaMillis = Math.max(0L, now - lastScrollUpdate);
            lastScrollUpdate = now;
            if (Math.abs(targetScroll - scroll) < 0.35) {
                scroll = targetScroll;
            } else {
                double blend = -Math.expm1(-deltaMillis / (double) SCROLL_SMOOTH_MILLIS);
                scroll = Mth.lerp(blend, scroll, targetScroll);
            }
        }
    }

    private HeaderStatus resolveStatus() {
        if (isLocked()) {
            return HeaderStatus.LOCKED;
        }
        if (playback.playingToolCall()) {
            return HeaderStatus.CALLING;
        }
        return playback.finished() ? HeaderStatus.COMPLETED : HeaderStatus.ACTIVE;
    }

    private void updateStatus(long now) {
        HeaderStatus next = resolveStatus();
        if (next != currentStatus) {
            HeaderStatus previous = currentStatus;
            statusColorFrom = currentStatusColor(now);
            statusColorChangedAt = now;
            currentStatus = next;
            if (next == HeaderStatus.LOCKED) {
                badgeMode = BadgeMode.LOCKED_PERSISTENT;
                badgeStartedAt = now;
                badgeExitAt = -1;
            } else if (previous == HeaderStatus.LOCKED) {
                badgeMode = BadgeMode.UNLOCKED_TRANSITION;
                badgeStartedAt = now;
                badgeExitAt = now + STATUS_UNLOCK_MORPH_MS + STATUS_HOLD_MS;
            } else if (next == HeaderStatus.COMPLETED) {
                badgeMode = BadgeMode.COMPLETED_NOTICE;
                badgeStartedAt = now;
                badgeExitAt = now + STATUS_ENTER_MS + STATUS_HOLD_MS;
            }
        }
        if (badgeMode != BadgeMode.NONE
                && badgeMode != BadgeMode.LOCKED_PERSISTENT
                && badgeExitAt >= 0
                && now >= badgeExitAt + STATUS_EXIT_MS) {
            badgeMode = BadgeMode.NONE;
            badgeStartedAt = -1;
            badgeExitAt = -1;
        }
    }

    private int currentStatusColor(long now) {
        int target = baseStatusColor(currentStatus, now);
        if (statusColorChangedAt < 0) {
            return target;
        }
        float progress = TerminalPanel.ease((now - statusColorChangedAt) / (float) STATUS_COLOR_TRANSITION_MS);
        return progress >= 1.0F ? target : TerminalPanel.mix(statusColorFrom, target, progress);
    }

    private static int baseStatusColor(HeaderStatus status, long now) {
        return switch (status) {
            case LOCKED -> TerminalPanel.LOCKED_ACCENT;
            case CALLING -> TerminalPanel.mix(TerminalPanel.ACCENT, ACTIVE_CYAN, 0.5F + 0.5F * Mth.sin(now / 140.0F));
            case COMPLETED -> COMPLETED_GREEN;
            case ACTIVE -> TerminalPanel.ACCENT;
        };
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

    void save() {
        if (playback != null) {
            playback.save();
        }
    }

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

    void scroll(double delta) {
        targetScroll = Mth.clamp(targetScroll - delta * 26, 0, maxScroll());
        autoScroll = targetScroll >= maxScroll() - 1;
    }

    void render(
            GuiGraphics graphics,
            long now,
            float reveal,
            int shift,
            float windowOpacity,
            int mouseX,
            int mouseY,
            boolean interactive) {
        boolean locked = isLocked();
        renderHeader(graphics, now, reveal, shift, locked);

        Matrix4f pose = graphics.pose().last().pose();
        float clipLeft = bandLeft(VIEW_BOTTOM) - 8.0F + shift;
        float clipRight =
                (!locked && node.image() != null ? bandRight(VIEW_TOP, false) + 2.0F : outerRight(VIEW_TOP) - 2.0F)
                        + shift;
        Vector3f topLeft = pose.transformPosition(new Vector3f(clipLeft, VIEW_TOP, 0));
        Vector3f bottomRight = pose.transformPosition(new Vector3f(clipRight, VIEW_BOTTOM, 0));
        graphics.enableScissor((int) topLeft.x, (int) topLeft.y, Mth.ceil(bottomRight.x), Mth.ceil(bottomRight.y));
        try {
            if (locked) {
                renderLockTip(graphics, reveal, shift);
            } else {
                renderBlocks(graphics, now, reveal, shift);
            }
        } finally {
            graphics.disableScissor();
        }

        int border = TerminalPanel.alpha(TerminalPanel.BORDER, reveal);
        if (!locked && node.image() != null) {
            renderImage(graphics, reveal, shift, windowOpacity, border);
        }
        renderScrollbar(
                graphics,
                reveal,
                shift,
                locked,
                locked ? TerminalPanel.LOCKED_BORDER : TerminalPanel.BORDER,
                locked ? TerminalPanel.LOCKED_ACCENT : TerminalPanel.ACCENT);
        if (locked) {
            return;
        }
        if (playback.waitingForAdvance()) {
            renderAdvanceMarker(graphics, now, reveal, shift);
        }
        renderOptions(graphics, now, shift, reveal, mouseX, mouseY, interactive);
    }

    private void renderHeader(GuiGraphics graphics, long now, float reveal, int shift, boolean locked) {
        int statusColor = currentStatusColor(now);
        float titleLeft = bandLeft(TITLE_Y) + shift;
        float titleRight = headerRight(TITLE_Y) + shift;
        float reservedRight = renderStatusBadge(graphics, now, reveal, shift);

        float titleBudget = titleRight - titleLeft - (reservedRight > 0.0F ? reservedRight + 10.0F : 0.0F);
        String titleText = locked
                ? Component.translatable("gui.ae2pr.proto_terminal.status.encrypted_record")
                        .getString()
                : node.title().getString();
        TerminalPanel.text(
                graphics,
                font,
                font.plainSubstrByWidth(titleText, Math.max(40, Math.round(titleBudget))),
                titleLeft,
                TITLE_Y,
                TerminalPanel.alpha(locked ? TerminalPanel.LOCKED_TEXT : TerminalPanel.TEXT, reveal));

        float ruleLeft = bandLeft(RULE_Y) + shift;
        float ruleRight = headerRight(RULE_Y) + shift;
        graphics.drawManaged(() -> {
            TerminalPanel.line(
                    graphics,
                    ruleLeft,
                    RULE_Y + 0.5F,
                    ruleLeft + RULE_ACCENT_WIDTH,
                    RULE_Y + 0.5F,
                    TerminalPanel.alpha(statusColor, reveal * 0.9F),
                    1.8F);
            TerminalPanel.line(
                    graphics,
                    ruleLeft + RULE_ACCENT_WIDTH + 3.0F,
                    RULE_Y + 0.5F,
                    ruleRight - 6.0F,
                    RULE_Y + 0.5F,
                    TerminalPanel.alpha(locked ? TerminalPanel.LOCKED_BORDER : TerminalPanel.BORDER, reveal * 0.52F),
                    1.0F);
            TerminalPanel.line(
                    graphics,
                    ruleRight - 3.5F,
                    RULE_Y + 0.5F,
                    ruleRight,
                    RULE_Y + 0.5F,
                    TerminalPanel.alpha(statusColor, reveal * 0.75F),
                    1.8F);
        });
    }

    private float renderStatusBadge(GuiGraphics graphics, long now, float reveal, int shift) {
        BadgeVisual visual = resolveBadgeVisual(now);
        if (visual == null) {
            return 0.0F;
        }
        float alpha = reveal * visual.slide();
        if (alpha < 4.0F / 255.0F) {
            return 0.0F;
        }
        int badgeHeight = 14;
        float badgeSlant = TerminalPanel.slant(badgeHeight);
        float badgeY = TITLE_Y - 3.0F;
        float rightAnchor = headerRight(badgeY) + shift;
        float slideOffset = (1.0F - visual.slide()) * (visual.width() + 10.0F);
        float panelX = rightAnchor - visual.width() + slideOffset;

        Matrix4f pose = graphics.pose().last().pose();
        Vector3f clipMin = pose.transformPosition(new Vector3f(bandLeft(badgeY) + shift, badgeY - 2.0F, 0));
        Vector3f clipMax = pose.transformPosition(new Vector3f(rightAnchor + 2.0F, badgeY + badgeHeight + 2.0F, 0));
        graphics.enableScissor((int) clipMin.x, (int) clipMin.y, Mth.ceil(clipMax.x), Mth.ceil(clipMax.y));
        try {
            TerminalPanel.panel(
                    graphics,
                    panelX,
                    badgeY,
                    visual.width(),
                    badgeHeight,
                    badgeSlant,
                    TerminalPanel.alpha(visual.bgColor(), alpha * 0.9F),
                    TerminalPanel.alpha(visual.borderColor(), alpha * 0.68F));
            if (visual.sweepProgress() >= 0.0F) {
                TerminalPanel.sweep(
                        graphics,
                        panelX,
                        badgeY,
                        visual.width() - badgeSlant,
                        badgeHeight,
                        badgeSlant,
                        visual.sweepProgress(),
                        14.0F,
                        alpha * 0.42F,
                        FLASH_WHITE);
            }
            float dotPulse = badgeMode == BadgeMode.LOCKED_PERSISTENT ? 0.6F : 0.55F + 0.45F * Mth.sin(now / 260.0F);
            float dotX = panelX + badgeSlant * 0.5F + 5.5F;
            float dotY = badgeY + 5.0F;
            graphics.fill(
                    Math.round(dotX),
                    Math.round(dotY),
                    Math.round(dotX) + 3,
                    Math.round(dotY) + 3,
                    TerminalPanel.alpha(visual.dotColor(), alpha * dotPulse));
            if (alpha * visual.textAlpha() >= 4.0F / 255.0F) {
                TerminalPanel.text(
                        graphics,
                        font,
                        font.plainSubstrByWidth(visual.label(), Math.max(16, Math.round(visual.width()) - 18)),
                        dotX + 6.0F,
                        badgeY + 3.0F,
                        TerminalPanel.alpha(visual.textColor(), alpha * visual.textAlpha() * 0.95F));
            }
        } finally {
            graphics.disableScissor();
        }
        return visual.width() * visual.slide();
    }

    private BadgeVisual resolveBadgeVisual(long now) {
        if (badgeMode == BadgeMode.NONE || badgeStartedAt < 0) {
            return null;
        }
        if (badgeMode == BadgeMode.LOCKED_PERSISTENT) {
            String label = Component.translatable("gui.ae2pr.proto_terminal.status.locked")
                    .getString();
            return new BadgeVisual(
                    1.0F,
                    badgeWidth(label),
                    TerminalPanel.LOCKED_PANEL,
                    TerminalPanel.LOCKED_ACCENT,
                    TerminalPanel.LOCKED_ACCENT,
                    TerminalPanel.LOCKED_TEXT,
                    1.0F,
                    label,
                    -1.0F);
        }
        if (badgeMode == BadgeMode.UNLOCKED_TRANSITION) {
            String lockedLabel = Component.translatable("gui.ae2pr.proto_terminal.status.locked")
                    .getString();
            String unlockedLabel = Component.translatable("gui.ae2pr.proto_terminal.status.unlocked")
                    .getString();
            float slide = badgeExitAt >= 0 && now >= badgeExitAt
                    ? 1.0F - TerminalPanel.easeIn(Mth.clamp((now - badgeExitAt) / (float) STATUS_EXIT_MS, 0.0F, 1.0F))
                    : 1.0F;
            float rawMorph = Mth.clamp((now - badgeStartedAt) / (float) STATUS_UNLOCK_MORPH_MS, 0.0F, 1.0F);
            float morph = TerminalPanel.ease(rawMorph);
            float flash = rawMorph < 1.0F ? (1.0F - rawMorph) * (1.0F - rawMorph) : 0.0F;
            int targetAccent = TerminalPanel.mix(UNLOCK_ACCENT, FLASH_WHITE, flash * 0.55F);
            int accent = TerminalPanel.mix(TerminalPanel.LOCKED_ACCENT, targetAccent, morph);
            boolean showingOld = rawMorph < 0.35F;
            return new BadgeVisual(
                    slide,
                    Mth.lerp(morph, badgeWidth(lockedLabel), badgeWidth(unlockedLabel)),
                    TerminalPanel.mix(TerminalPanel.LOCKED_PANEL, 0xFF082131, morph),
                    accent,
                    accent,
                    showingOld
                            ? TerminalPanel.LOCKED_TEXT
                            : TerminalPanel.mix(UNLOCK_ACCENT, FLASH_WHITE, flash * 0.45F),
                    showingOld ? 1.0F - rawMorph / 0.35F : Mth.clamp((rawMorph - 0.35F) / 0.35F, 0.0F, 1.0F),
                    showingOld ? lockedLabel : unlockedLabel,
                    rawMorph < 1.0F ? rawMorph : -1.0F);
        }
        if (now < badgeStartedAt) {
            return null;
        }
        String label = Component.translatable("gui.ae2pr.proto_terminal.status.completed")
                .getString();
        float slide = badgeExitAt >= 0 && now >= badgeExitAt
                ? 1.0F - TerminalPanel.easeIn(Mth.clamp((now - badgeExitAt) / (float) STATUS_EXIT_MS, 0.0F, 1.0F))
                : TerminalPanel.ease(Mth.clamp((now - badgeStartedAt) / (float) STATUS_ENTER_MS, 0.0F, 1.0F));
        return new BadgeVisual(
                slide,
                badgeWidth(label),
                0xFF09182D,
                COMPLETED_GREEN,
                COMPLETED_GREEN,
                COMPLETED_GREEN,
                1.0F,
                label,
                -1.0F);
    }

    private float badgeWidth(String label) {
        return Math.min(116.0F, font.width(label) + 22.0F);
    }

    private void renderBlocks(GuiGraphics graphics, long now, float reveal, int shift) {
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
                            : TerminalPanel.ease((now - entry.pastStarted()) / (float) LINE_COLOR_DURATION);
            if (block.kind() == EntryKind.TOOL_CALL) {
                renderToolBlock(graphics, block, now, reveal, shift, scrollOffset, span, past);
            } else {
                renderDialogueBlock(graphics, block, now, reveal, shift, scrollOffset, span, past);
            }
        }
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
                : TerminalPanel.ease((now - entry.enteredAt()) / (float) Playback.LINE_ENTER_DURATION);
        boolean running = entry.isToolRunning(now);
        float runProgress = entry.enteredAt() < 0
                ? 1.0F
                : Mth.clamp((now - entry.enteredAt()) / (float) Playback.TOOL_RUNNING_DURATION, 0.0F, 1.0F);
        float settleProgress = entry.toolCompletedAt() <= 0
                ? 0.0F
                : Mth.clamp((now - entry.toolCompletedAt()) / (float) Playback.TOOL_SETTLE_DURATION, 0.0F, 1.0F);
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
        float enter =
                entry.enteredAt() < 0 ? 1.0F : TerminalPanel.ease((now - entry.enteredAt()) / (float) enterDuration);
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

        float offsetX = entry.isOption() ? (1.0F - enter) * OPTION_ENTER_DISTANCE : 0.0F;
        float offsetY = entry.isOption() ? 0.0F : (1.0F - enter) * LINE_ENTER_OFFSET_Y;

        graphics.pose().pushPose();
        try {
            graphics.pose().translate(offsetX, offsetY, 0.0F);
            if (block.showHeader()) {
                renderSpeakerHeader(graphics, block, headerY, span, shift, past, alpha);
            }

            CardPalette palette = paletteFor(block.kind());
            int bgColor = TerminalPanel.mix(palette.bgActive(), palette.bgPast(), past);
            int barColor = TerminalPanel.mix(palette.barActive(), palette.barPast(), past);
            int borderColor = TerminalPanel.mix(palette.borderActive(), palette.borderPast(), past);
            float bgAlpha = Mth.lerp(past, palette.alphaActive(), palette.alphaPast());

            TerminalPanel.panel(
                    graphics,
                    bottomLeftX,
                    cardY,
                    span + cardSlant,
                    cardHeight,
                    cardSlant,
                    TerminalPanel.alpha(bgColor, alpha * bgAlpha),
                    TerminalPanel.alpha(borderColor, alpha * Mth.lerp(past, 0.64F, 0.32F)));

            float barWidth = past < 0.5F ? 2.0F : 1.2F;
            int barArgb = TerminalPanel.alpha(barColor, alpha * Mth.lerp(past, 0.95F, 0.62F));
            graphics.drawManaged(() -> TerminalPanel.line(
                    graphics,
                    topLeftX + 1.0F,
                    cardY + 0.5F,
                    bottomLeftX + 1.0F,
                    cardY + cardHeight - 0.5F,
                    barArgb,
                    barWidth));

            int textColor = TerminalPanel.alpha(
                    TerminalPanel.mix(TerminalPanel.TEXT, TEXT_PAST, past), alpha * Mth.lerp(past, 1.0F, 0.88F));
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
                float cursorX = bandLeft(cursorY) + CARD_PAD_X + shift + font.width(lines.get(lastLineIndex)) + 1.0F;
                float blink = 0.35F + 0.65F * (0.5F + 0.5F * Mth.sin(now / 120.0F));
                int px = Math.round(cursorX);
                int py = Math.round(cursorY);
                graphics.fill(px, py, px + 3, py + 8, TerminalPanel.alpha(ACTIVE_CYAN, alpha * blink));
            }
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
        int accent = TerminalPanel.mix(colors.active(), colors.past(), past);
        int nameColor = TerminalPanel.alpha(accent, alpha * Mth.lerp(past, 0.96F, 0.78F));
        float labelX = bandLeft(headerY) + shift + 1.0F;
        String clipped = font.plainSubstrByWidth(speakerTag, Math.max(24, Math.round(span) - 12));
        TerminalPanel.text(graphics, font, clipped, labelX, headerY + 1.0F, nameColor);

        float ruleStart = labelX + font.width(clipped) + 6.0F;
        float ruleEnd = bandLeft(headerY + 5.0F) + span + shift - 2.0F;
        if (ruleEnd > ruleStart + 8.0F) {
            int ruleColor = TerminalPanel.alpha(accent, alpha * Mth.lerp(past, 0.24F, 0.11F));
            graphics.drawManaged(() ->
                    TerminalPanel.line(graphics, ruleStart, headerY + 5.0F, ruleEnd, headerY + 5.0F, ruleColor, 1.0F));
        }
    }

    private void renderAdvanceMarker(GuiGraphics graphics, long now, float reveal, int shift) {
        float blink = 0.55F + 0.45F * Mth.sin(now / 260.0F);
        float markerY = VIEW_BOTTOM - 12.0F + Mth.sin(now / 260.0F) * 1.5F;
        float markerX = bandRight(markerY, false) - SCROLLBAR_RESERVE - 12.0F + shift;
        int color = TerminalPanel.alpha(TerminalPanel.ACCENT, reveal * blink);
        graphics.drawManaged(() -> {
            TerminalPanel.line(graphics, markerX, markerY, markerX + 4.0F, markerY + 4.0F, color, 1.0F);
            TerminalPanel.line(graphics, markerX + 8.0F, markerY, markerX + 4.0F, markerY + 4.0F, color, 1.0F);
        });
    }

    private void renderLockTip(GuiGraphics graphics, float reveal, int shift) {
        float span = cardSpan(true);
        int cardHeight = Math.max(32, lockRows.size() * LINE_HEIGHT + 16);
        float cardSlant = TerminalPanel.slant(cardHeight);
        float cardY = VIEW_TOP + 10.0F - (float) scroll;
        float topLeftX = bandLeft(cardY) + shift;
        float bottomLeftX = topLeftX - cardSlant;
        TerminalPanel.panel(
                graphics,
                bottomLeftX,
                cardY,
                span + cardSlant,
                cardHeight,
                cardSlant,
                TerminalPanel.alpha(TerminalPanel.LOCKED_PANEL, reveal * 0.85F),
                TerminalPanel.alpha(TerminalPanel.LOCKED_BORDER, reveal * 0.7F));
        graphics.drawManaged(() -> TerminalPanel.line(
                graphics,
                topLeftX + 1.0F,
                cardY + 0.5F,
                bottomLeftX + 1.0F,
                cardY + cardHeight - 0.5F,
                TerminalPanel.alpha(TerminalPanel.LOCKED_ACCENT, reveal * 0.9F),
                2.0F));
        for (int i = 0; i < lockRows.size(); i++) {
            float lineY = cardY + 8.0F + i * LINE_HEIGHT;
            if (lineY >= VIEW_TOP - LINE_HEIGHT && lineY < VIEW_BOTTOM) {
                TerminalPanel.text(
                        graphics,
                        font,
                        lockRows.get(i),
                        bandLeft(lineY) + CARD_PAD_X + shift,
                        lineY,
                        TerminalPanel.alpha(TerminalPanel.LOCKED_TEXT, reveal));
            }
        }
    }

    private void renderImage(GuiGraphics graphics, float reveal, int shift, float windowOpacity, int border) {
        float scale = Math.min(110.0F / node.imageWidth(), 138.0F / node.imageHeight());
        int width = Math.max(1, Math.round(node.imageWidth() * scale));
        int height = Math.max(1, Math.round(node.imageHeight() * scale));
        int panelY = VIEW_TOP;
        int panelWidth = 148;
        int panelHeight = 158;
        float panelSlant = TerminalPanel.slant(panelHeight);
        float panelX = outerRight(panelY) - BAND_PAD_RIGHT - panelWidth + shift;
        TerminalPanel.panel(
                graphics,
                panelX,
                panelY,
                panelWidth,
                panelHeight,
                panelSlant,
                TerminalPanel.alpha(TerminalPanel.DETAIL_BACKGROUND, reveal * 0.95F),
                border);
        graphics.drawManaged(() -> TerminalPanel.line(
                graphics,
                panelX + panelSlant + 4.0F,
                panelY + 2.5F,
                panelX + panelWidth - 4.0F,
                panelY + 2.5F,
                TerminalPanel.alpha(TerminalPanel.ACCENT, reveal * 0.35F),
                1.0F));
        graphics.setColor(1, 1, 1, reveal * windowOpacity);
        try {
            graphics.blit(
                    node.image(),
                    Math.round(panelX) + 19 + (110 - width) / 2,
                    panelY + 10 + (138 - height) / 2,
                    width,
                    height,
                    0,
                    0,
                    node.imageWidth(),
                    node.imageHeight(),
                    node.imageWidth(),
                    node.imageHeight());
        } finally {
            graphics.setColor(1, 1, 1, windowOpacity);
        }
    }

    private void renderScrollbar(
            GuiGraphics graphics, float reveal, int shift, boolean locked, int trackColor, int accent) {
        int maxScroll = maxScroll();
        if (maxScroll <= 0) {
            return;
        }
        float top = VIEW_TOP + 3.0F;
        float bottom = VIEW_BOTTOM - 3.0F;
        float trackHeight = bottom - top;
        float thumbHeight = Math.max(16.0F, trackHeight * trackHeight / Math.max(1, contentHeight));
        float thumbTop = top + (trackHeight - thumbHeight) * (float) Mth.clamp(scroll / maxScroll, 0.0, 1.0);
        float thumbBottom = thumbTop + thumbHeight;
        float trackTopX = bandRight(top, locked) - 3.0F + shift;
        float trackBottomX = bandRight(bottom, locked) - 3.0F + shift;
        float thumbTopX = bandRight(thumbTop, locked) - 3.0F + shift;
        float thumbBottomX = bandRight(thumbBottom, locked) - 3.0F + shift;
        float headBottom = Math.min(thumbBottom, thumbTop + 3.0F);
        float headBottomX = bandRight(headBottom, locked) - 3.0F + shift;
        graphics.drawManaged(() -> {
            TerminalPanel.line(
                    graphics,
                    trackTopX,
                    top,
                    trackBottomX,
                    bottom,
                    TerminalPanel.alpha(trackColor, reveal * 0.28F),
                    2.0F);
            TerminalPanel.line(
                    graphics,
                    thumbTopX,
                    thumbTop,
                    thumbBottomX,
                    thumbBottom,
                    TerminalPanel.alpha(accent, reveal * 0.88F),
                    2.0F);
            if (!locked) {
                TerminalPanel.line(
                        graphics,
                        thumbTopX,
                        thumbTop,
                        headBottomX,
                        headBottom,
                        TerminalPanel.alpha(ACTIVE_CYAN, reveal),
                        2.0F);
            }
        });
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
            float appear = TerminalPanel.ease(progress);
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

    private static float outerLeft(float y) {
        return X + SLANT - (y - Y) * TerminalPanel.EDGE_SLOPE;
    }

    private static float outerRight(float y) {
        return X + WIDTH - (y - Y) * TerminalPanel.EDGE_SLOPE;
    }

    private static float bandLeft(float y) {
        return outerLeft(y) + BAND_PAD_LEFT;
    }

    private float bandRight(float y, boolean ignoreImage) {
        float reserve = !ignoreImage && node.image() != null ? IMAGE_RIGHT_RESERVE : BAND_PAD_RIGHT;
        return outerRight(y) - reserve;
    }

    private static float headerRight(float y) {
        return outerRight(y) - HEADER_BACK_RESERVE;
    }

    private float cardSpan(boolean ignoreImage) {
        return bandRight(VIEW_TOP, ignoreImage) - bandLeft(VIEW_TOP) - SCROLLBAR_RESERVE;
    }

    private int maxScroll() {
        return Math.max(0, contentHeight - (VIEW_BOTTOM - VIEW_TOP));
    }
}
