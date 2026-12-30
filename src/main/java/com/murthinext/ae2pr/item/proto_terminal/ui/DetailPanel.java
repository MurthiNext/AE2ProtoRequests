package com.murthinext.ae2pr.item.proto_terminal.ui;

import com.murthinext.ae2pr.api.util.ColorUtils;
import com.murthinext.ae2pr.api.util.MathUtils;
import com.murthinext.ae2pr.item.proto_terminal.story.StoryRunner;
import com.murthinext.ae2pr.item.proto_terminal.story.model.StoryTree;
import com.murthinext.ae2pr.item.proto_terminal.ui.graphics.TerminalPanel;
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

/**
 * 终端详情面板基类：统一标题栏、状态徽章、锁定提示、配图与斜边平滑滚动条。
 */
@OnlyIn(Dist.CLIENT)
abstract class DetailPanel {

    static final int X = 38;
    static final int Y = 58;
    static final int WIDTH = 472;
    static final int HEIGHT = 242;
    static final float SLANT = TerminalPanel.slant(HEIGHT);

    protected static final float BAND_PAD_LEFT = 14.0F;
    protected static final float BAND_PAD_RIGHT = 14.0F;
    protected static final float IMAGE_RIGHT_RESERVE = 158.0F;
    protected static final float SCROLLBAR_RESERVE = 10.0F;
    protected static final float HEADER_BACK_RESERVE = 38.0F;
    protected static final int TITLE_Y = 74;
    protected static final int RULE_Y = 91;
    protected static final float RULE_ACCENT_WIDTH = 46.0F;
    protected static final int VIEW_TOP = 98;
    protected static final int VIEW_BOTTOM = 286;
    protected static final int LINE_HEIGHT = 12;
    protected static final int CARD_PAD_X = 9;
    protected static final float ACTIVE_BAR_WIDTH = 1.8F;
    protected static final int ACTIVE_CYAN = 0xFF5CE8FF;
    protected static final int FLASH_WHITE = 0xFFDDF6FF;
    protected static final int COMPLETED_GREEN = 0xFF56E3B6;

    private static final float SCROLL_SMOOTH_MILLIS = 70.0F;
    private static final long STATUS_ENTER_MS = 240;
    private static final long STATUS_INITIAL_DELAY_MS = 180;
    private static final long STATUS_HOLD_MS = 1400;
    private static final long STATUS_EXIT_MS = 240;
    private static final long STATUS_UNLOCK_MORPH_MS = 320;
    private static final long STATUS_COLOR_TRANSITION_MS = 280;
    private static final int UNLOCK_ACCENT = 0xFF5CE8D6;

    protected enum HeaderStatus {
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

    protected final StoryTree story;
    protected final StoryTree.Node node;
    protected final StoryRunner runner;
    protected final Font font = Minecraft.getInstance().font;
    protected List<String> lockRows = List.of();
    protected int contentHeight;
    protected double scroll;
    protected double targetScroll;
    protected long lastScrollUpdate = -1;

    private boolean unlocked;
    private HeaderStatus currentStatus;
    private int statusColorFrom;
    private long statusColorChangedAt = -1;
    private BadgeMode badgeMode = BadgeMode.NONE;
    private long badgeStartedAt = -1;
    private long badgeExitAt = -1;

    protected DetailPanel(StoryTree story, StoryTree.Node node, StoryRunner runner) {
        this.story = story;
        this.node = node;
        this.runner = runner;
    }

    protected final void initialize(boolean initiallyUnlocked) {
        if (initiallyUnlocked) {
            unlock(false);
        } else {
            this.unlocked = false;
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

    final StoryTree.Node node() {
        return node;
    }

    final boolean awaitingUnlock() {
        return !unlocked;
    }

    protected boolean isLocked() {
        return !unlocked;
    }

    final void unlock() {
        unlock(true);
    }

    private void unlock(boolean animateStatus) {
        unlocked = true;
        lockRows = List.of();
        scroll = 0;
        targetScroll = 0;
        lastScrollUpdate = -1;
        onUnlock(animateStatus);
        if (animateStatus) {
            updateStatus(Util.getMillis());
        }
    }

    protected abstract void onUnlock(boolean animateStatus);

    protected abstract void updateContent(long now);

    protected abstract HeaderStatus resolveUnlockedStatus();

    protected abstract void renderContent(GuiGraphics graphics, long now, float reveal, int shift);

    protected void renderOverlay(
            GuiGraphics graphics, long now, float reveal, int shift, int mouseX, int mouseY, boolean interactive) {}

    void click(double x, double y, int shift) {}

    void save() {}

    void scroll(double delta) {
        targetScroll = Mth.clamp(targetScroll - delta * 26, 0, maxScroll());
    }

    final void update(long now) {
        if (unlocked) {
            updateContent(now);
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

    final void render(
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
                renderContent(graphics, now, reveal, shift);
            }
        } finally {
            graphics.disableScissor();
        }

        int border = ColorUtils.withAlpha(TerminalPanel.BORDER, reveal);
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
        if (!locked) {
            renderOverlay(graphics, now, reveal, shift, mouseX, mouseY, interactive);
        }
    }

    private HeaderStatus resolveStatus() {
        return isLocked() ? HeaderStatus.LOCKED : resolveUnlockedStatus();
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
        float progress = MathUtils.easeOutCubic((now - statusColorChangedAt) / (float) STATUS_COLOR_TRANSITION_MS);
        return progress >= 1.0F ? target : ColorUtils.blendOpaque(statusColorFrom, target, progress);
    }

    private static int baseStatusColor(HeaderStatus status, long now) {
        return switch (status) {
            case LOCKED -> TerminalPanel.LOCKED_ACCENT;
            case CALLING ->
                ColorUtils.blendOpaque(TerminalPanel.ACCENT, ACTIVE_CYAN, 0.5F + 0.5F * Mth.sin(now / 140.0F));
            case COMPLETED -> COMPLETED_GREEN;
            case ACTIVE -> TerminalPanel.ACCENT;
        };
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
                ColorUtils.withAlpha(locked ? TerminalPanel.LOCKED_TEXT : TerminalPanel.TEXT, reveal));

        float ruleLeft = bandLeft(RULE_Y) + shift;
        float ruleRight = headerRight(RULE_Y) + shift;
        graphics.drawManaged(() -> {
            TerminalPanel.line(
                    graphics,
                    ruleLeft,
                    RULE_Y + 0.5F,
                    ruleLeft + RULE_ACCENT_WIDTH,
                    RULE_Y + 0.5F,
                    ColorUtils.withAlpha(statusColor, reveal * 0.9F),
                    1.8F);
            TerminalPanel.line(
                    graphics,
                    ruleLeft + RULE_ACCENT_WIDTH + 3.0F,
                    RULE_Y + 0.5F,
                    ruleRight - 6.0F,
                    RULE_Y + 0.5F,
                    ColorUtils.withAlpha(locked ? TerminalPanel.LOCKED_BORDER : TerminalPanel.BORDER, reveal * 0.52F),
                    1.0F);
            TerminalPanel.line(
                    graphics,
                    ruleRight - 3.5F,
                    RULE_Y + 0.5F,
                    ruleRight,
                    RULE_Y + 0.5F,
                    ColorUtils.withAlpha(statusColor, reveal * 0.75F),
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
                    ColorUtils.withAlpha(visual.bgColor(), alpha * 0.9F),
                    ColorUtils.withAlpha(visual.borderColor(), alpha * 0.68F));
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
                    ColorUtils.withAlpha(visual.dotColor(), alpha * dotPulse));
            if (alpha * visual.textAlpha() >= 4.0F / 255.0F) {
                TerminalPanel.text(
                        graphics,
                        font,
                        font.plainSubstrByWidth(visual.label(), Math.max(16, Math.round(visual.width()) - 18)),
                        dotX + 6.0F,
                        badgeY + 3.0F,
                        ColorUtils.withAlpha(visual.textColor(), alpha * visual.textAlpha() * 0.95F));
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
                    ? 1.0F - MathUtils.easeInCubic(Mth.clamp((now - badgeExitAt) / (float) STATUS_EXIT_MS, 0.0F, 1.0F))
                    : 1.0F;
            float rawMorph = Mth.clamp((now - badgeStartedAt) / (float) STATUS_UNLOCK_MORPH_MS, 0.0F, 1.0F);
            float morph = MathUtils.easeOutCubic(rawMorph);
            float flash = rawMorph < 1.0F ? (1.0F - rawMorph) * (1.0F - rawMorph) : 0.0F;
            int targetAccent = ColorUtils.blendOpaque(UNLOCK_ACCENT, FLASH_WHITE, flash * 0.55F);
            int accent = ColorUtils.blendOpaque(TerminalPanel.LOCKED_ACCENT, targetAccent, morph);
            boolean showingOld = rawMorph < 0.35F;
            return new BadgeVisual(
                    slide,
                    Mth.lerp(morph, badgeWidth(lockedLabel), badgeWidth(unlockedLabel)),
                    ColorUtils.blendOpaque(TerminalPanel.LOCKED_PANEL, 0xFF082131, morph),
                    accent,
                    accent,
                    showingOld
                            ? TerminalPanel.LOCKED_TEXT
                            : ColorUtils.blendOpaque(UNLOCK_ACCENT, FLASH_WHITE, flash * 0.45F),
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
                ? 1.0F - MathUtils.easeInCubic(Mth.clamp((now - badgeExitAt) / (float) STATUS_EXIT_MS, 0.0F, 1.0F))
                : MathUtils.easeOutCubic(Mth.clamp((now - badgeStartedAt) / (float) STATUS_ENTER_MS, 0.0F, 1.0F));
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
                ColorUtils.withAlpha(TerminalPanel.LOCKED_PANEL, reveal * 0.85F),
                ColorUtils.withAlpha(TerminalPanel.LOCKED_BORDER, reveal * 0.7F));
        TerminalPanel.slantStrip(
                graphics,
                bottomLeftX,
                cardY,
                ACTIVE_BAR_WIDTH,
                cardHeight,
                cardSlant,
                ColorUtils.withAlpha(TerminalPanel.LOCKED_ACCENT, reveal * 0.9F));
        for (int i = 0; i < lockRows.size(); i++) {
            float lineY = cardY + 8.0F + i * LINE_HEIGHT;
            if (lineY >= VIEW_TOP - LINE_HEIGHT && lineY < VIEW_BOTTOM) {
                TerminalPanel.text(
                        graphics,
                        font,
                        lockRows.get(i),
                        bandLeft(lineY) + CARD_PAD_X + shift,
                        lineY,
                        ColorUtils.withAlpha(TerminalPanel.LOCKED_TEXT, reveal));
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
                ColorUtils.withAlpha(TerminalPanel.DETAIL_BACKGROUND, reveal * 0.95F),
                border);
        graphics.drawManaged(() -> TerminalPanel.line(
                graphics,
                panelX + panelSlant + 4.0F,
                panelY + 2.5F,
                panelX + panelWidth - 4.0F,
                panelY + 2.5F,
                ColorUtils.withAlpha(TerminalPanel.ACCENT, reveal * 0.35F),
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
        float headHeight = Math.min(thumbHeight, 3.0F);
        float trackBottomX = bandRight(bottom, locked) - 4.0F + shift;
        float thumbBottomX = bandRight(thumbBottom, locked) - 4.0F + shift;
        float headBottomX = bandRight(thumbTop + headHeight, locked) - 4.0F + shift;
        TerminalPanel.slantStrip(
                graphics,
                trackBottomX,
                top,
                2.0F,
                trackHeight,
                TerminalPanel.slant(trackHeight),
                ColorUtils.withAlpha(trackColor, reveal * 0.28F));
        TerminalPanel.slantStrip(
                graphics,
                thumbBottomX,
                thumbTop,
                2.0F,
                thumbHeight,
                TerminalPanel.slant(thumbHeight),
                ColorUtils.withAlpha(accent, reveal * 0.88F));
        if (!locked) {
            TerminalPanel.slantStrip(
                    graphics,
                    headBottomX,
                    thumbTop,
                    2.0F,
                    headHeight,
                    TerminalPanel.slant(headHeight),
                    ColorUtils.withAlpha(ACTIVE_CYAN, reveal));
        }
    }

    protected static float outerLeft(float y) {
        return X + SLANT - (y - Y) * TerminalPanel.EDGE_SLOPE;
    }

    protected static float outerRight(float y) {
        return X + WIDTH - (y - Y) * TerminalPanel.EDGE_SLOPE;
    }

    protected static float bandLeft(float y) {
        return outerLeft(y) + BAND_PAD_LEFT;
    }

    protected final float bandRight(float y, boolean ignoreImage) {
        float reserve = !ignoreImage && node.image() != null ? IMAGE_RIGHT_RESERVE : BAND_PAD_RIGHT;
        return outerRight(y) - reserve;
    }

    protected static float headerRight(float y) {
        return outerRight(y) - HEADER_BACK_RESERVE;
    }

    protected final float cardSpan(boolean ignoreImage) {
        return bandRight(VIEW_TOP, ignoreImage) - bandLeft(VIEW_TOP) - SCROLLBAR_RESERVE;
    }

    protected final int maxScroll() {
        return Math.max(0, contentHeight - (VIEW_BOTTOM - VIEW_TOP));
    }
}
