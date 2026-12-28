package com.murthinext.ae2pr.item.proto_terminal.ui;

import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.murthinext.ae2pr.item.proto_terminal.story.client.StoryClient;
import com.murthinext.ae2pr.item.proto_terminal.story.model.Progress;
import com.murthinext.ae2pr.item.proto_terminal.story.model.StoryTree;
import com.murthinext.ae2pr.item.proto_terminal.ui.graphics.ClipBand;
import com.murthinext.ae2pr.item.proto_terminal.ui.graphics.TerminalButton;
import com.murthinext.ae2pr.item.proto_terminal.ui.graphics.TerminalPanel;
import com.murthinext.ae2pr.item.proto_terminal.ui.vfx.EntranceTimeline;
import com.murthinext.ae2pr.item.proto_terminal.ui.vfx.OpeningPixel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.lwjgl.opengl.GL11;

// 剧情树节点按钮管理、渐进揭示调度与斜边剪裁连线渲染
@OnlyIn(Dist.CLIENT)
final class TreeCanvas {

    private static final int NODE_WIDTH = 144;
    private static final int NODE_HEIGHT = 46;
    private static final int NODE_ENTER_DISTANCE = 24;
    // 父块读完后，子块连线的起始停顿
    private static final long POST_FINISH_DELAY = 340;

    private final StoryTree story;
    private final EntranceTimeline timeline;
    private final List<TerminalButton> nodeButtons = new ArrayList<>();
    private final Map<String, Long> revealAt = new HashMap<>();

    TreeCanvas(StoryTree story, EntranceTimeline timeline) {
        this.story = story;
        this.timeline = timeline;
    }

    void rebuildButtons(
            Function<TerminalButton, TerminalButton> widgetRegistrar, Consumer<StoryTree.Node> onNodeClick) {
        nodeButtons.clear();
        for (StoryTree.Node node : story.nodes()) {
            nodeButtons.add(widgetRegistrar.apply(new TerminalButton(
                    0, 0, NODE_WIDTH, NODE_HEIGHT, node.title(), button -> onNodeClick.accept(node))));
        }
    }

    void clearReveals() {
        revealAt.clear();
    }

    /**
     * 父块读完后登记子块的入场起点：根节点沿用打开时的逐层时序，
     * 其余节点在回到剧情树后才开始连线动画。
     */
    void updateReveals(long elapsed, boolean hasRunner, boolean showingDetail) {
        for (StoryTree.Node node : story.nodes()) {
            if (revealAt.containsKey(node.id()) || !isNodeVisible(node, hasRunner)) {
                continue;
            }
            boolean root = node.links().isEmpty();
            if (!root && (showingDetail || !StoryClient.isSynced())) {
                continue;
            }
            revealAt.put(
                    node.id(),
                    root
                            ? timeline.connectionStart(node)
                            : elapsed
                                    + POST_FINISH_DELAY
                                    + Math.min(timeline.layer(node), 3)
                                            * (EntranceTimeline.CONNECTION_DURATION + EntranceTimeline.NODE_DURATION));
        }
    }

    void updateButtonVisibility(long elapsed, boolean hasRunner, boolean showingDetail, boolean interactive) {
        for (int i = 0; i < nodeButtons.size(); i++) {
            StoryTree.Node node = story.nodes().get(i);
            TerminalButton button = nodeButtons.get(i);
            float progress = nodeReveal(elapsed, node, hasRunner);
            boolean locked = progress > 0 && !isNodeUnlocked(node, hasRunner);
            button.setLocked(locked);
            button.visible = progress > 0;
            button.active = button.visible
                    && !showingDetail
                    && interactive
                    && StoryClient.isSynced()
                    && StoryClient.isRuntimeSynced()
                    && hasRunner;
        }
    }

    void updateNodePositions(long elapsed, boolean hasRunner, TreeViewport viewport, Window window) {
        // 剧情块与连线统一吸附到物理像素网格，保持描边亚像素相位恒定
        float deviceScale = viewport.deviceScale(window);
        float zoom = viewport.contentZoom();
        for (int i = 0; i < nodeButtons.size(); i++) {
            StoryTree.Node node = story.nodes().get(i);
            TerminalButton button = nodeButtons.get(i);
            float progress = nodeReveal(elapsed, node, hasRunner);
            float x = viewport.treeX(node.x() - NODE_ENTER_DISTANCE * (1 - progress), deviceScale);
            float y = viewport.treeY(node.y(), deviceScale);
            button.setScale(zoom);
            button.setX(Math.round(x));
            button.setY(Math.round(y));
            // 用亚像素偏移补回取整与网格吸附的残差，节点与连线共用同一套坐标
            button.setOffset(x - button.getX(), y - button.getY());
            button.setOpacity(progress);
        }
    }

    void render(
            GuiGraphics graphics,
            TreeViewport viewport,
            Window window,
            OpeningPixel openingPixels,
            boolean hasRunner,
            boolean allowHover,
            int mouseX,
            int mouseY,
            float partialTick,
            long elapsed) {
        double guiScale = window.getGuiScale();
        List<ClipBand> clipBands = viewport.clipBandsFor(elapsed, guiScale, openingPixels);
        boolean wasScissored = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        int[] previousScissor = new int[4];
        GL11.glGetIntegerv(GL11.GL_SCISSOR_BOX, previousScissor);
        graphics.flush();
        try {
            float deviceScale = viewport.deviceScale(window);
            boolean mouseInside = allowHover && viewport.insideTree(mouseX, mouseY);
            for (ClipBand band : clipBands) {
                RenderSystem.enableScissor(
                        band.left(),
                        window.getHeight() - band.bottom(),
                        band.right() - band.left(),
                        band.bottom() - band.top());
                float left = viewport.toCanvasX(band.left(), guiScale);
                float top = viewport.toCanvasY(band.top(), guiScale);
                float right = viewport.toCanvasX(band.right(), guiScale);
                float bottom = viewport.toCanvasY(band.bottom(), guiScale);
                renderBand(
                        graphics,
                        viewport,
                        deviceScale,
                        hasRunner,
                        mouseInside,
                        mouseX,
                        mouseY,
                        partialTick,
                        elapsed,
                        left,
                        top,
                        right,
                        bottom);
                graphics.flush();
            }
        } finally {
            if (wasScissored) {
                RenderSystem.enableScissor(
                        previousScissor[0], previousScissor[1], previousScissor[2], previousScissor[3]);
            } else {
                RenderSystem.disableScissor();
            }
        }
    }

    boolean isNodeVisible(StoryTree.Node node, boolean hasRunner) {
        return hasRunner
                && StoryClient.areNodesSynced()
                && (StoryClient.isNodeRevealed(node.id()) || isNodeCompleted(node.id()));
    }

    boolean isNodeUnlocked(StoryTree.Node node, boolean hasRunner) {
        return hasRunner
                && StoryClient.areNodesSynced()
                && (StoryClient.isNodeUnlocked(node.id()) || isNodeCompleted(node.id()));
    }

    private boolean isNodeCompleted(String id) {
        Progress.NodeProgress nodeProgress = StoryClient.progress().nodes.get(id);
        return nodeProgress != null && nodeProgress.finished;
    }

    private float connectionProgress(long elapsed, StoryTree.Node node, boolean hasRunner) {
        if (!isNodeVisible(node, hasRunner)) {
            return 0;
        }
        Long start = revealAt.get(node.id());
        return start == null ? 0 : EntranceTimeline.connectionProgress(elapsed, start);
    }

    private float nodeReveal(long elapsed, StoryTree.Node node, boolean hasRunner) {
        if (!isNodeVisible(node, hasRunner)) {
            return 0;
        }
        Long start = revealAt.get(node.id());
        return start == null ? 0 : EntranceTimeline.nodeProgress(elapsed, start);
    }

    private void renderBand(
            GuiGraphics graphics,
            TreeViewport viewport,
            float deviceScale,
            boolean hasRunner,
            boolean mouseInside,
            int mouseX,
            int mouseY,
            float partialTick,
            long elapsed,
            float left,
            float top,
            float right,
            float bottom) {
        float zoom = viewport.contentZoom();
        float fringe = 1 / deviceScale;
        float lineMargin = Math.max(1, zoom) / 2 + fringe;
        graphics.drawManaged(() -> {
            for (StoryTree.Node node : story.nodes()) {
                float progress = connectionProgress(elapsed, node, hasRunner);
                if (progress <= 0) {
                    continue;
                }
                boolean connected = false;
                for (StoryTree.Node source : timeline.sources(node)) {
                    if (!isNodeVisible(source, hasRunner)) {
                        continue;
                    }
                    connected = true;
                    if (viewport.treeY(Math.max(source.y(), node.y()) + NODE_HEIGHT / 2.0F, deviceScale) + lineMargin
                                    >= top
                            && viewport.treeY(Math.min(source.y(), node.y()) + NODE_HEIGHT / 2.0F, deviceScale)
                                            - lineMargin
                                    < bottom) {
                        renderConnection(graphics, viewport, deviceScale, source, node, progress);
                    }
                }
                float reveal = nodeReveal(elapsed, node, hasRunner);
                if (!connected && reveal < 1) {
                    float y = viewport.treeY(node.y() + NODE_HEIGHT / 2.0F, deviceScale);
                    if (y + lineMargin >= top && y - lineMargin < bottom) {
                        float x2 = viewport.treeX(node.x() + TerminalPanel.slant(NODE_HEIGHT) / 2, deviceScale);
                        float edge = TreeViewport.MAIN_X
                                + TreeViewport.MAIN_SLANT * (1 - (y - TreeViewport.MAIN_Y) / TreeViewport.MAIN_HEIGHT);
                        float x1 = Math.min(edge, x2 - 36 * zoom);
                        TerminalPanel.line(
                                graphics,
                                x1,
                                y,
                                Mth.lerp(progress, x1, x2),
                                y,
                                TerminalPanel.alpha(0xFF3B5D83, 1 - reveal),
                                Math.max(1, zoom));
                    }
                }
            }
        });
        float buttonMargin = 0.5F + fringe;
        for (TerminalButton button : nodeButtons) {
            if (button.getY() + button.getHeight() * zoom + buttonMargin >= top
                    && button.getY() - buttonMargin < bottom
                    && button.getX() + button.getWidth() * zoom + buttonMargin >= left
                    && button.getX() - buttonMargin < right) {
                button.render(graphics, mouseInside ? mouseX : -10000, mouseInside ? mouseY : -10000, partialTick);
            }
        }
    }

    private void renderConnection(
            GuiGraphics graphics,
            TreeViewport viewport,
            float deviceScale,
            StoryTree.Node source,
            StoryTree.Node target,
            float progress) {
        float nodeSlant = TerminalPanel.slant(NODE_HEIGHT);
        float stepX = target.x() - source.x();
        float stepY = target.y() - source.y();
        boolean vertical = Math.abs(stepX) - NODE_WIDTH + nodeSlant < Math.abs(stepY) * nodeSlant / NODE_HEIGHT
                && Math.abs(stepY) - NODE_HEIGHT >= Math.abs(stepX) * NODE_HEIGHT / nodeSlant;
        float x1;
        float y1;
        float x2;
        float y2;
        if (vertical) {
            x1 = viewport.treeX(source.x() + NODE_WIDTH / 2.0F, deviceScale);
            x2 = viewport.treeX(target.x() + NODE_WIDTH / 2.0F, deviceScale);
            y1 = viewport.treeY(stepY < 0 ? source.y() : source.y() + NODE_HEIGHT, deviceScale);
            y2 = viewport.treeY(stepY < 0 ? target.y() + NODE_HEIGHT : target.y(), deviceScale);
        } else {
            boolean forward = stepX >= 0;
            float leftEdge = nodeSlant / 2;
            float rightEdge = NODE_WIDTH - nodeSlant / 2;
            x1 = viewport.treeX(source.x() + (forward ? rightEdge : leftEdge), deviceScale);
            y1 = viewport.treeY(source.y() + NODE_HEIGHT / 2.0F, deviceScale);
            x2 = viewport.treeX(target.x() + (forward ? leftEdge : rightEdge), deviceScale);
            y2 = viewport.treeY(target.y() + NODE_HEIGHT / 2.0F, deviceScale);
        }
        TerminalPanel.connection(
                graphics,
                x1,
                y1,
                x2,
                y2,
                nodeSlant,
                NODE_HEIGHT,
                vertical,
                progress,
                0xFF3B5D83,
                Math.max(1, viewport.contentZoom()));
    }
}
