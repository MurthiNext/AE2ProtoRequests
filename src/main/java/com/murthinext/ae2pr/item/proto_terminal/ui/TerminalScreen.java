package com.murthinext.ae2pr.item.proto_terminal.ui;

import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.api.util.ColorUtils;
import com.murthinext.ae2pr.api.util.MathUtils;
import com.murthinext.ae2pr.item.proto_terminal.story.StoryRunner;
import com.murthinext.ae2pr.item.proto_terminal.story.client.StoryClient;
import com.murthinext.ae2pr.item.proto_terminal.story.model.Progress;
import com.murthinext.ae2pr.item.proto_terminal.story.model.StoryTree;
import com.murthinext.ae2pr.item.proto_terminal.story.runtime.StoryRuntimeContext;
import com.murthinext.ae2pr.item.proto_terminal.ui.graphics.TerminalButton;
import com.murthinext.ae2pr.item.proto_terminal.ui.graphics.TerminalFramebuffer;
import com.murthinext.ae2pr.item.proto_terminal.ui.graphics.TerminalPanel;
import com.murthinext.ae2pr.item.proto_terminal.ui.vfx.EntranceTimeline;
import com.murthinext.ae2pr.item.proto_terminal.ui.vfx.OpeningPixel;
import com.murthinext.ae2pr.item.proto_terminal.ui.vfx.Starfield;
import com.murthinext.ae2pr.item.proto_terminal.ui.vfx.TitleRenderer;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * 终端主界面：编排画布过渡、剧情树视图与详情面板切换。
 */
@OnlyIn(Dist.CLIENT)
final class TerminalScreen extends Screen implements StoryClient.SyncListener {

    private static final int TITLE_HEIGHT = 34;
    private static final int TITLE_WIDTH = 171;
    private static final float TITLE_SLANT = TerminalPanel.slant(TITLE_HEIGHT);
    private static final float TITLE_X = TreeViewport.MAIN_X + TreeViewport.MAIN_SLANT - TITLE_SLANT;
    private static final int CONTROL_SIZE = 34;
    private static final int CLOSE_X = TreeViewport.MAIN_X + TreeViewport.MAIN_WIDTH - CONTROL_SIZE;
    private static final int DETAIL_X = DetailPanel.X;
    private static final int DETAIL_Y = DetailPanel.Y;
    private static final int DETAIL_WIDTH = DetailPanel.WIDTH;
    private static final int DETAIL_HEIGHT = DetailPanel.HEIGHT;
    private static final float DETAIL_SLANT = DetailPanel.SLANT;
    private static final int BACK_X = DETAIL_X + DETAIL_WIDTH - CONTROL_SIZE;
    private static final long DETAIL_ENTER_DURATION = 330;
    private static final long DETAIL_EXIT_DURATION = 240;
    private static final long TERMINAL_EXIT_DURATION = 260;

    private record SavedView(TreeViewport.ViewState viewport, Starfield.Snapshot starfield) {}

    private static SavedView savedView;
    private static int sessionEpoch;

    private final StoryTree story;
    private final EntranceTimeline timeline;
    private final TreeViewport viewport = new TreeViewport();
    private final TreeCanvas treeCanvas;
    private final OpeningPixel openingPixels = new OpeningPixel(
            TreeViewport.MAIN_X, TreeViewport.MAIN_Y, TreeViewport.MAIN_WIDTH, TreeViewport.MAIN_HEIGHT);
    private final Starfield starfield =
            new Starfield(TreeViewport.MAIN_X, TreeViewport.MAIN_Y, TreeViewport.MAIN_WIDTH, TreeViewport.MAIN_HEIGHT);
    private final int screenSessionEpoch;

    private long openingStarted = -1;
    private DetailPanel detail;
    private StoryRunner runner;
    private TerminalButton backButton;
    private TerminalButton closeButton;
    private long detailStarted;
    private long detailClosingStarted = -1;
    private long terminalClosingStarted = -1;
    private float detailOpacity;
    private int detailShift = -18;
    private float detailExitOpacity;
    private int detailExitShift;
    private float windowOpacity = 1;
    private long lastRebuildEpoch = -1;
    private String lastRebuildProgramId;

    private TerminalScreen(StoryTree story) {
        super(Component.literal(TitleRenderer.TEXT));
        this.story = story;
        this.timeline = new EntranceTimeline(story.nodes());
        this.treeCanvas = new TreeCanvas(story, timeline);
        this.screenSessionEpoch = sessionEpoch;
        if (savedView != null) {
            viewport.restore(savedView.viewport());
            starfield.restore(savedView.starfield());
        } else {
            // 星空与初始缩放保持一致，后续缩放按同一基准换算
            starfield.zoom(
                    TreeViewport.DEFAULT_ZOOM,
                    TreeViewport.MAIN_X + TreeViewport.MAIN_WIDTH / 2.0F,
                    TreeViewport.MAIN_Y + TreeViewport.MAIN_HEIGHT / 2.0F);
        }
    }

    static void clearSavedView() {
        sessionEpoch++;
        savedView = null;
    }

    static void open() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof TerminalScreen) {
            return;
        }
        FadeOut.clear();
        try {
            StoryTree story = StoryClient.loadTree();
            TerminalScreen screen = new TerminalScreen(story);
            StoryClient.setSyncListener(screen);
            StoryClient.requestSync(story.language(), !story.scriptServerCalls().isEmpty());
            minecraft.setScreen(screen);
            if (minecraft.screen != screen) {
                StoryClient.clearSyncListener(screen);
                StoryClient.stopWatching();
            }
        } catch (Exception exception) {
            ae2pr.LOGGER.error("Failed to load proto terminal story", exception);
            if (minecraft.player != null) {
                minecraft.player.sendSystemMessage(label("load_failed"));
            }
        }
    }

    @Override
    public void onProgressSynced() {
        if (detail != null) {
            showTree();
        }
        treeCanvas.clearReveals();
        Progress progress = StoryClient.progress();
        String originalProgramId = progress.programId;
        Set<String> validNodes = story.nodes().stream().map(StoryTree.Node::id).collect(Collectors.toSet());
        if (progress.nodes.keySet().removeIf(id -> !validNodes.contains(id))) {
            progress.inkState = "";
        }
        try {
            StoryRuntimeContext runtime = StoryRuntimeContext.live(
                    ScriptText.playerName(),
                    () -> minecraft.player,
                    () -> minecraft.level,
                    id -> false,
                    StoryClient::runtimeValue,
                    StoryClient::requestDynamicFunction);
            runner = new StoryRunner(story.program(), progress, runtime);
            boolean alreadySubmitted =
                    lastRebuildEpoch == progress.epoch && Objects.equals(lastRebuildProgramId, originalProgramId);
            if (runner.programChanged() && !alreadySubmitted) {
                lastRebuildEpoch = progress.epoch;
                lastRebuildProgramId = originalProgramId;
                ae2pr.LOGGER.info("Proto terminal story program changed, rebuilding reading progress");
                if (minecraft.player != null) {
                    minecraft.player.sendSystemMessage(label("program_changed"));
                }
                StoryClient.recordProgress(runner.snapshot(), null);
            }
        } catch (RuntimeException exception) {
            runner = null;
            ae2pr.LOGGER.error("Failed to restore proto terminal story", exception);
            if (minecraft.player != null) {
                minecraft.player.sendSystemMessage(label("load_failed"));
            }
        }
        updateVisibility();
    }

    @Override
    public void onUnlocksSynced() {
        if (detail != null && detail.awaitingUnlock() && treeCanvas.isNodeUnlocked(detail.node(), runner != null)) {
            detail.unlock();
            detailStarted = Util.getMillis() - DETAIL_ENTER_DURATION;
            detailOpacity = 1;
            detailShift = 0;
        }
        updateVisibility();
    }

    @Override
    protected void init() {
        viewport.resize(width, height, minecraft.getWindow());
        treeCanvas.rebuildButtons(this::addRenderableWidget, this::showNode);
        backButton = addRenderableWidget(new TerminalButton(
                BACK_X, DETAIL_Y, CONTROL_SIZE, TerminalButton.Icon.BACK, label("back"), button -> closeDetail()));
        closeButton = addRenderableWidget(new TerminalButton(
                CLOSE_X,
                TreeViewport.MAIN_Y,
                CONTROL_SIZE,
                TerminalButton.Icon.CLOSE,
                label("close"),
                button -> closeTerminal()));
        treeCanvas.updateNodePositions(0, runner != null, viewport);
        updateVisibility();
    }

    private boolean isInteractive() {
        return terminalClosingStarted < 0
                && openingStarted >= 0
                && Util.getMillis() - openingStarted >= EntranceTimeline.INTERACTIVE_START;
    }

    private boolean insideAperture(double x, double y, long elapsed) {
        return elapsed >= EntranceTimeline.OPEN_DURATION
                || openingPixels.contains((float) x, (float) y, (float) x + 1, (float) y + 1);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        long now = Util.getMillis();
        if (openingStarted < 0) {
            openingStarted = now;
        }
        updateTransitions(now);
        viewport.updateZoom(now, starfield);
        starfield.updatePan(now);
        if (detail != null && detailClosingStarted < 0 && terminalClosingStarted < 0) {
            detail.update(now);
        }
        if (terminalClosingStarted >= 0 && windowOpacity <= 0) {
            return;
        }
        long elapsed = (terminalClosingStarted < 0 ? now : terminalClosingStarted) - openingStarted;
        boolean hasRunner = runner != null;
        boolean showingDetail = detail != null && detailClosingStarted < 0;
        treeCanvas.updateReveals(elapsed, hasRunner, showingDetail);
        float seconds = elapsed / 1000.0F;
        try (TerminalFramebuffer.Scope offscreen = TerminalFramebuffer.begin(graphics)) {
            float passOpacity = offscreen.isActive() ? 1.0F : windowOpacity;
            graphics.pose().pushPose();
            graphics.pose().translate(viewport.canvasLeft(), viewport.canvasTop(), 0);
            graphics.pose().scale(viewport.canvasScale(), viewport.canvasScale(), 1);
            graphics.setColor(1, 1, 1, passOpacity);
            try {
                float progress = timeline.opening(elapsed);
                renderBackdrop(graphics, progress, seconds);
                treeCanvas.updateNodePositions(elapsed, hasRunner, viewport);
                closeButton.setOpacity(timeline.headerOpacity(elapsed));
                updateVisibility();
                int localMouseX = (int) viewport.localX(mouseX);
                int localMouseY = (int) viewport.localY(mouseY);
                if (elapsed >= EntranceTimeline.CONTENT_START) {
                    boolean allowHover = !showingDetail && insideAperture(localMouseX, localMouseY, elapsed);
                    treeCanvas.render(
                            graphics,
                            viewport,
                            openingPixels,
                            hasRunner,
                            allowHover,
                            localMouseX,
                            localMouseY,
                            partialTick,
                            elapsed);
                    renderTitle(graphics, elapsed);
                    if (detail != null) {
                        int dimColor = ColorUtils.withAlpha(0x020712, detailOpacity * 0.72F);
                        if (progress < 1) {
                            openingPixels.renderDim(graphics, dimColor);
                        } else {
                            TerminalPanel.panel(
                                    graphics,
                                    TreeViewport.MAIN_X,
                                    TreeViewport.MAIN_Y,
                                    TreeViewport.MAIN_WIDTH,
                                    TreeViewport.MAIN_HEIGHT,
                                    TreeViewport.MAIN_SLANT,
                                    dimColor,
                                    0);
                        }
                        renderDetail(graphics, now, detailOpacity, passOpacity, localMouseX, localMouseY);
                        backButton.render(graphics, localMouseX, localMouseY, partialTick);
                    }
                    closeButton.render(graphics, localMouseX, localMouseY, partialTick);
                }
                if (progress < 1) {
                    openingPixels.renderFrontier(graphics, progress, seconds);
                } else {
                    TerminalPanel.outline(
                            graphics,
                            TreeViewport.MAIN_X,
                            TreeViewport.MAIN_Y,
                            TreeViewport.MAIN_WIDTH,
                            TreeViewport.MAIN_HEIGHT,
                            TreeViewport.MAIN_SLANT,
                            TerminalPanel.BORDER);
                }
            } finally {
                graphics.setColor(1, 1, 1, 1);
                graphics.pose().popPose();
            }
            offscreen.finishAndComposite(windowOpacity);
        }
    }

    boolean isFadeOutFinished() {
        return terminalClosingStarted >= 0 && Util.getMillis() - terminalClosingStarted >= TERMINAL_EXIT_DURATION;
    }

    void renderFadeOut(GuiGraphics graphics, float partialTick) {
        if (viewport.needsResize(width, height, minecraft.getWindow())) {
            resize(
                    minecraft,
                    minecraft.getWindow().getGuiScaledWidth(),
                    minecraft.getWindow().getGuiScaledHeight());
        }
        render(graphics, -10000, -10000, partialTick);
        saveView();
    }

    private void renderBackdrop(GuiGraphics graphics, float progress, float seconds) {
        if (progress < 1) {
            openingPixels.update(progress, seconds);
            openingPixels.renderSurface(graphics, starfield, seconds);
        } else {
            starfield.renderNebula(
                    graphics,
                    TreeViewport.MAIN_X,
                    TreeViewport.MAIN_Y,
                    TreeViewport.MAIN_WIDTH,
                    TreeViewport.MAIN_HEIGHT,
                    TreeViewport.MAIN_SLANT,
                    seconds);
        }
        starfield.renderStars(
                graphics,
                TreeViewport.MAIN_X,
                TreeViewport.MAIN_Y,
                TreeViewport.MAIN_WIDTH,
                TreeViewport.MAIN_HEIGHT,
                TreeViewport.MAIN_SLANT,
                seconds,
                MathUtils.easeOutCubic(progress),
                progress < 1 ? openingPixels : null);
    }

    private void renderTitle(GuiGraphics graphics, long elapsed) {
        float opacity = timeline.headerOpacity(elapsed);
        if (opacity < 4.0F / 255) {
            return;
        }
        TerminalPanel.panel(
                graphics,
                TITLE_X,
                TreeViewport.MAIN_Y,
                TITLE_WIDTH,
                TITLE_HEIGHT,
                TITLE_SLANT,
                ColorUtils.withAlpha(0xFF0D1D35, opacity),
                ColorUtils.withAlpha(TerminalPanel.BORDER, opacity));
        TitleRenderer.render(
                graphics,
                TITLE_X,
                TreeViewport.MAIN_Y,
                TITLE_WIDTH,
                TITLE_HEIGHT,
                TITLE_SLANT,
                opacity,
                elapsed - EntranceTimeline.HEADER_START);
    }

    private void renderDetail(GuiGraphics graphics, long now, float reveal, float passOpacity, int mouseX, int mouseY) {
        if (reveal < 4.0F / 255) {
            return;
        }
        int x = DETAIL_X + detailShift;
        TerminalPanel.panel(
                graphics,
                x + 5,
                DETAIL_Y + 6,
                DETAIL_WIDTH,
                DETAIL_HEIGHT,
                DETAIL_SLANT,
                ColorUtils.withAlpha(TerminalPanel.DETAIL_BACKGROUND, reveal * 0.4F),
                0);
        TerminalPanel.panel(
                graphics,
                x,
                DETAIL_Y,
                DETAIL_WIDTH,
                DETAIL_HEIGHT,
                DETAIL_SLANT,
                ColorUtils.withAlpha(TerminalPanel.DETAIL_BACKGROUND, reveal),
                ColorUtils.withAlpha(TerminalPanel.BORDER, reveal));
        starfield.renderDetailStarlight(
                graphics,
                x,
                DETAIL_Y,
                DETAIL_WIDTH,
                DETAIL_HEIGHT,
                DETAIL_SLANT,
                (now - openingStarted) / 1000.0F,
                reveal * 0.7F);
        detail.render(graphics, now, reveal, detailShift, passOpacity, mouseX, mouseY, detailClosingStarted < 0);
    }

    private void showNode(StoryTree.Node node) {
        boolean unlocked = treeCanvas.isNodeUnlocked(node, runner != null);
        detail = node.isDocument()
                ? new DocumentPanel(story, node, runner, unlocked)
                : new StoryPanel(story, node, runner, unlocked);
        detailStarted = Util.getMillis();
        detailClosingStarted = -1;
        detailOpacity = 0;
        detailShift = -18;
        viewport.stopPan();
        setFocused(backButton);
        updateVisibility();
    }

    private void showTree() {
        detail = null;
        detailClosingStarted = -1;
        detailOpacity = 0;
        setFocused(null);
        updateVisibility();
    }

    private void closeDetail() {
        if (detail == null || terminalClosingStarted >= 0) {
            return;
        }
        if (detailClosingStarted >= 0) {
            showTree();
            return;
        }
        detail.save();
        detailClosingStarted = Util.getMillis();
        detailExitOpacity = detailOpacity;
        detailExitShift = detailShift;
        viewport.stopPan();
        setFocused(null);
        if (detailExitOpacity <= 0) {
            showTree();
            return;
        }
        updateVisibility();
    }

    private void closeTerminal() {
        if (terminalClosingStarted < 0) {
            terminalClosingStarted = Util.getMillis();
            if (openingStarted < 0) {
                openingStarted = terminalClosingStarted;
            }
            viewport.stopPan();
            updateVisibility();
            minecraft.setScreen(null);
            if (minecraft.screen == this) {
                terminalClosingStarted = -1;
                windowOpacity = 1;
                updateVisibility();
            } else if (minecraft.screen == null) {
                FadeOut.begin(this);
            }
        }
    }

    private void updateTransitions(long now) {
        windowOpacity = terminalClosingStarted < 0
                ? 1
                : EntranceTimeline.fadeOut(now - terminalClosingStarted, TERMINAL_EXIT_DURATION);
        if (detail == null) {
            return;
        }
        if (detailClosingStarted >= 0) {
            float opacity = EntranceTimeline.fadeOut(now - detailClosingStarted, DETAIL_EXIT_DURATION);
            float progress = 1 - opacity;
            detailOpacity = detailExitOpacity * opacity;
            detailShift = Math.max(-28, detailExitShift - Math.round(18 * progress));
            if (now - detailClosingStarted >= DETAIL_EXIT_DURATION) {
                showTree();
            }
        } else {
            detailOpacity = MathUtils.easeOutCubic((now - detailStarted) / (float) DETAIL_ENTER_DURATION);
            detailShift = Math.round(-18 * (1 - detailOpacity));
        }
    }

    private void updateVisibility() {
        long now = Util.getMillis();
        long elapsed = openingStarted < 0 ? 0 : now - openingStarted;
        boolean interactive = isInteractive();
        boolean showingDetail = detail != null && detailClosingStarted < 0;
        treeCanvas.updateButtonVisibility(elapsed, runner != null, showingDetail, interactive);
        backButton.visible = detail != null;
        backButton.active = detail != null && interactive;
        backButton.setX(BACK_X + detailShift);
        backButton.setOpacity(detailOpacity);
        float headerOpacity = timeline.headerOpacity(elapsed);
        closeButton.visible = headerOpacity > 0;
        closeButton.active = closeButton.visible && interactive;
    }

    private static Component label(String suffix) {
        return Component.translatable("gui.ae2pr.proto_terminal." + suffix);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        double x = viewport.localX(mouseX);
        double y = viewport.localY(mouseY);
        if (!isInteractive()) {
            return true;
        }
        if (closeButton.mouseClicked(x, y, button)) {
            return true;
        }
        if (detail != null) {
            if (backButton.mouseClicked(x, y, button)) {
                return true;
            }
            if (detailClosingStarted < 0) {
                if (button == 0) {
                    detail.click(x, y, detailShift);
                }
                return true;
            }
        }
        long elapsed = Util.getMillis() - openingStarted;
        if (timeline.headerOpacity(elapsed) > 0
                && TerminalPanel.contains(x, y, TITLE_X, TreeViewport.MAIN_Y, TITLE_WIDTH, TITLE_HEIGHT, TITLE_SLANT)) {
            return true;
        }
        if (!viewport.insideTree(x, y)) {
            return backButton.mouseClicked(x, y, button);
        }
        if (insideAperture(x, y, elapsed) && super.mouseClicked(x, y, button)) {
            if (detail != null) {
                setFocused(backButton);
            }
            return true;
        }
        if (button == 0 && viewport.insideTree(x, y)) {
            viewport.startPan();
            setFocused(null);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (viewport.isPanning() && button == 0) {
            float motion = minecraft.options.screenEffectScale().get().floatValue();
            viewport.dragPan(dragX, dragY, starfield, motion);
            treeCanvas.updateNodePositions(Util.getMillis() - openingStarted, runner != null, viewport);
            return true;
        }
        return super.mouseDragged(
                viewport.localX(mouseX),
                viewport.localY(mouseY),
                button,
                dragX / viewport.canvasScale(),
                dragY / viewport.canvasScale());
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        viewport.stopPan();
        return super.mouseReleased(viewport.localX(mouseX), viewport.localY(mouseY), button);
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        super.mouseMoved(viewport.localX(mouseX), viewport.localY(mouseY));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (detail != null
                && detailClosingStarted < 0
                && terminalClosingStarted < 0
                && viewport.insideTree(viewport.localX(mouseX), viewport.localY(mouseY))) {
            detail.scroll(delta);
            return true;
        }
        if (detail == null && hasControlDown() && isInteractive()) {
            viewport.beginZoom(mouseX, mouseY, delta);
            return true;
        }
        return super.mouseScrolled(viewport.localX(mouseX), viewport.localY(mouseY), delta);
    }

    @Override
    public void onClose() {
        if (detail != null && detailClosingStarted < 0) {
            closeDetail();
        } else {
            closeTerminal();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void removed() {
        saveView();
        if (detail != null) {
            detail.save();
        }
        if (terminalClosingStarted < 0) {
            TerminalFramebuffer.release();
        }
        StoryClient.clearSyncListener(this);
        StoryClient.stopWatching();
        super.removed();
    }

    private void saveView() {
        if (screenSessionEpoch == sessionEpoch) {
            savedView = new SavedView(viewport.snapshot(), starfield.snapshot());
        }
    }
}
