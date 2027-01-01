package com.murthinext.ae2pr.item.proto_terminal.ui;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.murthinext.ae2pr.api.client.render.GuiPixelUtils;
import com.murthinext.ae2pr.api.util.ColorUtils;
import com.murthinext.ae2pr.api.util.MathUtils;
import com.murthinext.ae2pr.item.proto_terminal.story.client.StoryClient;
import com.murthinext.ae2pr.item.proto_terminal.story.model.Progress;
import com.murthinext.ae2pr.item.proto_terminal.story.model.StoryTree;
import com.murthinext.ae2pr.item.proto_terminal.ui.graphics.ClipBand;
import com.murthinext.ae2pr.item.proto_terminal.ui.graphics.TerminalButton;
import com.murthinext.ae2pr.item.proto_terminal.ui.graphics.TerminalPanel;
import com.murthinext.ae2pr.item.proto_terminal.ui.graphics.TerminalStencilClip;
import com.murthinext.ae2pr.item.proto_terminal.ui.vfx.EntranceTimeline;
import com.murthinext.ae2pr.item.proto_terminal.ui.vfx.OpeningPixel;
import com.murthinext.ae2pr.item.proto_terminal.ui.vfx.TreeAssembly;
import com.murthinext.ae2pr.item.proto_terminal.ui.vfx.TreeAssemblyRenderer;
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
import org.joml.Matrix4f;

/**
 * 剧情树节点按钮管理、碎片拼接与新解锁渐进揭示调度。
 */
@OnlyIn(Dist.CLIENT)
final class TreeCanvas {

    private static final int NODE_WIDTH = 144;
    private static final int NODE_HEIGHT = 46;
    private static final int DOC_WIDTH = 39;
    private static final int DOC_HEIGHT = 35;
    private static final int NODE_ENTER_DISTANCE = 24;
    private static final int DOC_ENTER_FLOAT = 14;
    private static final int CONNECTION_COLOR = 0xFF3B5D83;

    private enum RevealMode {
        ASSEMBLE,
        UNLOCK
    }

    private record NodeReveal(RevealMode mode, long start) {}

    private record ConnectionEndpoints(float tx1, float ty1, float tx2, float ty2, boolean vertical) {}

    private final StoryTree story;
    private final EntranceTimeline timeline;
    private final List<TerminalButton> nodeButtons = new ArrayList<>();
    private final Map<String, NodeReveal> reveals = new HashMap<>();
    private TreeAssembly assembly = TreeAssembly.empty();
    private boolean initialRevealed;

    TreeCanvas(StoryTree story, EntranceTimeline timeline) {
        this.story = story;
        this.timeline = timeline;
    }

    void rebuildButtons(
            Function<TerminalButton, TerminalButton> widgetRegistrar, Consumer<StoryTree.Node> onNodeClick) {
        nodeButtons.clear();
        for (StoryTree.Node node : story.nodes()) {
            TerminalButton button = node.isDocument()
                    ? new TerminalButton(
                            0,
                            0,
                            DOC_WIDTH,
                            DOC_HEIGHT,
                            TerminalButton.Icon.DOCUMENT,
                            node.title(),
                            pressed -> onNodeClick.accept(node))
                    : new TerminalButton(
                            0, 0, NODE_WIDTH, NODE_HEIGHT, node.title(), pressed -> onNodeClick.accept(node));
            nodeButtons.add(widgetRegistrar.apply(button));
        }
    }

    void clearReveals() {
        reveals.clear();
        assembly = TreeAssembly.empty();
        initialRevealed = false;
    }

    void updateReveals(long elapsed, boolean hasRunner, boolean showingDetail) {
        if (!hasRunner || !StoryClient.isSynced() || !StoryClient.areNodesSynced()) {
            return;
        }
        if (!initialRevealed) {
            List<StoryTree.Node> initialVisible = new ArrayList<>();
            for (StoryTree.Node node : story.nodes()) {
                if (isNodeVisible(node, hasRunner)) {
                    initialVisible.add(node);
                }
            }
            long assembleBase = Math.max(EntranceTimeline.CONTENT_START, elapsed);
            assembly =
                    TreeAssembly.forNodes(initialVisible, TreeCanvas::nodeWidth, TreeCanvas::nodeHeight, assembleBase);
            for (StoryTree.Node node : initialVisible) {
                TreeAssembly.NodePlan plan = assembly.nodePlan(node);
                reveals.put(node.id(), new NodeReveal(RevealMode.ASSEMBLE, plan.firstStart()));
            }
            initialRevealed = true;
            return;
        }
        if (showingDetail) {
            return;
        }
        List<StoryTree.Node> unlocked = new ArrayList<>();
        int minLayer = Integer.MAX_VALUE;
        for (StoryTree.Node node : story.nodes()) {
            if (reveals.containsKey(node.id()) || !isNodeVisible(node, hasRunner)) {
                continue;
            }
            unlocked.add(node);
            minLayer = Math.min(minLayer, timeline.layer(node));
        }
        if (unlocked.isEmpty()) {
            return;
        }
        long unlockBase = Math.max(EntranceTimeline.CONTENT_START, elapsed);
        for (StoryTree.Node node : unlocked) {
            int relativeLayer = Math.min(timeline.layer(node) - minLayer, 3);
            long start = unlockBase
                    + relativeLayer * (EntranceTimeline.CONNECTION_DURATION + EntranceTimeline.NODE_DURATION);
            reveals.put(node.id(), new NodeReveal(RevealMode.UNLOCK, start));
        }
    }

    void updateButtonVisibility(long elapsed, boolean hasRunner, boolean showingDetail, boolean interactive) {
        for (int i = 0; i < nodeButtons.size(); i++) {
            StoryTree.Node node = story.nodes().get(i);
            TerminalButton button = nodeButtons.get(i);
            float opacity = nodeOpacity(elapsed, node, hasRunner);
            boolean locked = opacity > 0 && !isNodeUnlocked(node, hasRunner);
            button.setLocked(locked);
            button.setCompleted(!locked && isNodeCompleted(node.id()));
            button.visible = opacity > 0;
            button.active = button.visible
                    && !showingDetail
                    && interactive
                    && StoryClient.isSynced()
                    && StoryClient.isRuntimeSynced()
                    && hasRunner;
        }
    }

    void updateNodePositions(long elapsed, boolean hasRunner, TreeViewport viewport) {
        // 剧情块与连线统一吸附到物理像素网格，保持描边亚像素相位恒定
        float deviceScale = viewport.deviceScale();
        float zoom = viewport.contentZoom();
        for (int i = 0; i < nodeButtons.size(); i++) {
            StoryTree.Node node = story.nodes().get(i);
            TerminalButton button = nodeButtons.get(i);
            float offsetX = 0;
            float offsetY = 0;
            float opacity = 0;
            NodeReveal reveal = isNodeVisible(node, hasRunner) ? reveals.get(node.id()) : null;
            if (reveal != null) {
                if (reveal.mode() == RevealMode.ASSEMBLE) {
                    TreeAssembly.NodePlan plan = assembly.nodePlan(node);
                    opacity = plan != null && elapsed >= plan.lockTime() ? 1 : 0;
                } else if (node.isDocument()) {
                    float progress = documentUnlockProgress(elapsed, reveal.start());
                    offsetY = DOC_ENTER_FLOAT * (1 - progress);
                    opacity = progress;
                } else {
                    float progress = EntranceTimeline.nodeProgress(elapsed, reveal.start());
                    offsetX = -NODE_ENTER_DISTANCE * (1 - progress);
                    opacity = progress;
                }
            }
            float x = viewport.treeX(node.x() + offsetX, deviceScale);
            float y = viewport.treeY(node.y() + offsetY, deviceScale);
            button.setScale(zoom);
            button.setX(Math.round(x));
            button.setY(Math.round(y));
            // 用亚像素偏移补回取整与网格吸附的残差，节点与连线共用同一套坐标
            button.setOffset(x - button.getX(), y - button.getY());
            button.setOpacity(opacity);
        }
    }

    void render(
            GuiGraphics graphics,
            TreeViewport viewport,
            OpeningPixel openingPixels,
            boolean hasRunner,
            boolean allowHover,
            int mouseX,
            int mouseY,
            float partialTick,
            long elapsed) {
        graphics.flush();
        try (TerminalStencilClip ignored = TerminalStencilClip.begin(
                graphics, (vertices, pose) -> emitClipMask(vertices, pose, elapsed, openingPixels))) {
            float deviceScale = viewport.deviceScale();
            boolean mouseInside = allowHover && viewport.insideTree(mouseX, mouseY);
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
                    TreeViewport.MAIN_X,
                    TreeViewport.MAIN_Y,
                    TreeViewport.MAIN_X + TreeViewport.MAIN_WIDTH,
                    TreeViewport.MAIN_Y + TreeViewport.MAIN_HEIGHT);
            graphics.flush();
        }
    }

    private static void emitClipMask(VertexConsumer vertices, Matrix4f pose, long elapsed, OpeningPixel openingPixels) {
        if (elapsed >= EntranceTimeline.OPEN_DURATION) {
            float deviceScale = GuiPixelUtils.deviceScale(pose);
            float x = GuiPixelUtils.snapX(pose, TreeViewport.MAIN_X);
            float y = GuiPixelUtils.snapY(pose, TreeViewport.MAIN_Y);
            float width = GuiPixelUtils.snapLength(TreeViewport.MAIN_WIDTH, deviceScale);
            float height = GuiPixelUtils.snapLength(TreeViewport.MAIN_HEIGHT, deviceScale);
            float slant = TreeViewport.MAIN_SLANT;
            maskVertex(vertices, pose, x + slant, y);
            maskVertex(vertices, pose, x, y + height);
            maskVertex(vertices, pose, x + width - slant, y + height);
            maskVertex(vertices, pose, x + width, y);
            return;
        }
        for (ClipBand band : openingPixels.bands()) {
            maskVertex(vertices, pose, band.left(), band.top());
            maskVertex(vertices, pose, band.left(), band.bottom());
            maskVertex(vertices, pose, band.right(), band.bottom());
            maskVertex(vertices, pose, band.right(), band.top());
        }
    }

    private static void maskVertex(VertexConsumer vertices, Matrix4f pose, float x, float y) {
        vertices.vertex(pose, x, y, 0.0F).color(1.0F, 1.0F, 1.0F, 1.0F).endVertex();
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

    private float nodeOpacity(long elapsed, StoryTree.Node node, boolean hasRunner) {
        if (!isNodeVisible(node, hasRunner)) {
            return 0;
        }
        NodeReveal reveal = reveals.get(node.id());
        if (reveal == null) {
            return 0;
        }
        if (reveal.mode() == RevealMode.ASSEMBLE) {
            TreeAssembly.NodePlan plan = assembly.nodePlan(node);
            return plan != null && elapsed >= plan.lockTime() ? 1 : 0;
        }
        return node.isDocument()
                ? documentUnlockProgress(elapsed, reveal.start())
                : EntranceTimeline.nodeProgress(elapsed, reveal.start());
    }

    private static float documentUnlockProgress(long elapsed, long start) {
        return MathUtils.easeOutCubic((elapsed - start) / (float) EntranceTimeline.NODE_DURATION);
    }

    private static int nodeWidth(StoryTree.Node node) {
        return node.isDocument() ? DOC_WIDTH : NODE_WIDTH;
    }

    private static int nodeHeight(StoryTree.Node node) {
        return node.isDocument() ? DOC_HEIGHT : NODE_HEIGHT;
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
        if (elapsed < assembly.endTime()) {
            TerminalPanel.batch(
                    graphics,
                    () -> renderAssembledConnectionLayer(
                            graphics,
                            viewport,
                            deviceScale,
                            hasRunner,
                            elapsed,
                            left,
                            top,
                            right,
                            bottom,
                            lineMargin,
                            true));
        }
        TerminalPanel.batch(graphics, () -> {
            for (StoryTree.Node node : story.nodes()) {
                if (node.isDocument() || !isNodeVisible(node, hasRunner)) {
                    continue;
                }
                NodeReveal nodeReveal = reveals.get(node.id());
                if (nodeReveal == null) {
                    continue;
                }
                boolean connected = false;
                for (StoryTree.Node source : timeline.sources(node)) {
                    if (!isNodeVisible(source, hasRunner)) {
                        continue;
                    }
                    NodeReveal sourceReveal = reveals.get(source.id());
                    if (sourceReveal == null) {
                        continue;
                    }
                    connected = true;
                    if (nodeReveal.mode() == RevealMode.ASSEMBLE && sourceReveal.mode() == RevealMode.ASSEMBLE) {
                        renderAssembledConnection(
                                graphics,
                                viewport,
                                deviceScale,
                                source,
                                node,
                                elapsed,
                                left,
                                top,
                                right,
                                bottom,
                                lineMargin,
                                false);
                    } else {
                        long start = nodeReveal.mode() == RevealMode.UNLOCK ? nodeReveal.start() : sourceReveal.start();
                        float progress = EntranceTimeline.connectionProgress(elapsed, start);
                        if (progress > 0
                                && viewport.treeY(Math.max(source.y(), node.y()) + NODE_HEIGHT / 2.0F, deviceScale)
                                                + lineMargin
                                        >= top
                                && viewport.treeY(Math.min(source.y(), node.y()) + NODE_HEIGHT / 2.0F, deviceScale)
                                                - lineMargin
                                        < bottom) {
                            renderConnection(graphics, viewport, deviceScale, source, node, progress);
                        }
                    }
                }
                if (!connected && nodeReveal.mode() == RevealMode.UNLOCK) {
                    float progress = EntranceTimeline.connectionProgress(elapsed, nodeReveal.start());
                    float reveal = EntranceTimeline.nodeProgress(elapsed, nodeReveal.start());
                    if (progress > 0 && reveal < 1) {
                        float y = viewport.treeY(node.y() + NODE_HEIGHT / 2.0F, deviceScale);
                        if (y + lineMargin >= top && y - lineMargin < bottom) {
                            float x2 = viewport.treeX(node.x() + TerminalPanel.slant(NODE_HEIGHT) / 2, deviceScale);
                            float edge = TreeViewport.MAIN_X
                                    + TreeViewport.MAIN_SLANT
                                            * (1 - (y - TreeViewport.MAIN_Y) / TreeViewport.MAIN_HEIGHT);
                            float x1 = Math.min(edge, x2 - 36 * zoom);
                            TerminalPanel.line(
                                    graphics,
                                    x1,
                                    y,
                                    Mth.lerp(progress, x1, x2),
                                    y,
                                    ColorUtils.withAlpha(CONNECTION_COLOR, 1 - reveal),
                                    Math.max(1, zoom));
                        }
                    }
                }
            }
        });
        float buttonMargin = 0.5F + fringe;
        for (int i = 0; i < nodeButtons.size(); i++) {
            StoryTree.Node node = story.nodes().get(i);
            TerminalButton button = nodeButtons.get(i);
            int width = nodeWidth(node);
            int height = nodeHeight(node);
            NodeReveal reveal = isNodeVisible(node, hasRunner) ? reveals.get(node.id()) : null;
            if (reveal != null && reveal.mode() == RevealMode.ASSEMBLE) {
                TreeAssembly.NodePlan plan = assembly.nodePlan(node);
                if (plan != null && elapsed < plan.lockTime()) {
                    float targetX = viewport.treeX(node.x(), deviceScale);
                    float targetY = viewport.treeY(node.y(), deviceScale);
                    TreeAssemblyRenderer.renderNodeAssembly(
                            graphics,
                            plan,
                            targetX,
                            targetY,
                            width,
                            height,
                            zoom,
                            !isNodeUnlocked(node, hasRunner),
                            elapsed,
                            left,
                            top,
                            right,
                            bottom,
                            fringe);
                    continue;
                }
            }
            if (button.getY() + button.getHeight() * zoom + buttonMargin >= top
                    && button.getY() - buttonMargin < bottom
                    && button.getX() + button.getWidth() * zoom + buttonMargin >= left
                    && button.getX() - buttonMargin < right) {
                button.render(graphics, mouseInside ? mouseX : -10000, mouseInside ? mouseY : -10000, partialTick);
            }
            if (reveal != null && reveal.mode() == RevealMode.ASSEMBLE) {
                TreeAssembly.NodePlan plan = assembly.nodePlan(node);
                if (plan != null && elapsed >= plan.lockTime() && elapsed < plan.finishTime()) {
                    float targetX = viewport.treeX(node.x(), deviceScale);
                    float targetY = viewport.treeY(node.y(), deviceScale);
                    TreeAssemblyRenderer.renderNodeLockOverlay(
                            graphics,
                            plan,
                            targetX,
                            targetY,
                            width,
                            height,
                            zoom,
                            !isNodeUnlocked(node, hasRunner),
                            elapsed,
                            left,
                            top,
                            right,
                            bottom);
                }
            }
        }
    }

    private void renderAssembledConnectionLayer(
            GuiGraphics graphics,
            TreeViewport viewport,
            float deviceScale,
            boolean hasRunner,
            long elapsed,
            float left,
            float top,
            float right,
            float bottom,
            float lineMargin,
            boolean trailsOnly) {
        for (StoryTree.Node node : story.nodes()) {
            if (node.isDocument() || !isNodeVisible(node, hasRunner)) {
                continue;
            }
            NodeReveal nodeReveal = reveals.get(node.id());
            if (nodeReveal == null || nodeReveal.mode() != RevealMode.ASSEMBLE) {
                continue;
            }
            for (StoryTree.Node source : timeline.sources(node)) {
                if (!isNodeVisible(source, hasRunner)) {
                    continue;
                }
                NodeReveal sourceReveal = reveals.get(source.id());
                if (sourceReveal == null || sourceReveal.mode() != RevealMode.ASSEMBLE) {
                    continue;
                }
                renderAssembledConnection(
                        graphics,
                        viewport,
                        deviceScale,
                        source,
                        node,
                        elapsed,
                        left,
                        top,
                        right,
                        bottom,
                        lineMargin,
                        trailsOnly);
            }
        }
    }

    private void renderAssembledConnection(
            GuiGraphics graphics,
            TreeViewport viewport,
            float deviceScale,
            StoryTree.Node source,
            StoryTree.Node target,
            long elapsed,
            float left,
            float top,
            float right,
            float bottom,
            float lineMargin,
            boolean trailsOnly) {
        float nodeSlant = TerminalPanel.slant(NODE_HEIGHT);
        ConnectionEndpoints endpoints = connectionEndpoints(source, target);
        float x1 = viewport.treeX(endpoints.tx1(), deviceScale);
        float y1 = viewport.treeY(endpoints.ty1(), deviceScale);
        float x2 = viewport.treeX(endpoints.tx2(), deviceScale);
        float y2 = viewport.treeY(endpoints.ty2(), deviceScale);
        float zoom = viewport.contentZoom();
        float width = Math.max(1, zoom);
        if (elapsed >= assembly.endTime()) {
            if (!trailsOnly && Math.max(y1, y2) + lineMargin >= top && Math.min(y1, y2) - lineMargin < bottom) {
                TerminalPanel.connection(
                        graphics,
                        x1,
                        y1,
                        x2,
                        y2,
                        nodeSlant,
                        NODE_HEIGHT,
                        endpoints.vertical(),
                        1,
                        CONNECTION_COLOR,
                        width);
            }
            return;
        }
        TerminalPanel.ConnectionPath canvasPath =
                TerminalPanel.connectionPath(x1, y1, x2, y2, nodeSlant, NODE_HEIGHT, endpoints.vertical());
        TerminalPanel.ConnectionPath treePath = TerminalPanel.connectionPath(
                endpoints.tx1(),
                endpoints.ty1(),
                endpoints.tx2(),
                endpoints.ty2(),
                nodeSlant,
                NODE_HEIGHT,
                endpoints.vertical());
        float[] xs = canvasPath.xs();
        float[] ys = canvasPath.ys();
        float[] treeXs = treePath.xs();
        int pieceIndex = 0;
        for (int i = 0; i < 3; i++) {
            if (xs[i] == xs[i + 1] && ys[i] == ys[i + 1]) {
                continue;
            }
            float midTreeX = (treeXs[i] + treeXs[i + 1]) * 0.5F;
            TreeAssembly.SegmentFragment fragment =
                    assembly.segmentFragment(source.id(), target.id(), pieceIndex++, midTreeX);
            if (trailsOnly) {
                TreeAssemblyRenderer.renderSegmentTrail(
                        graphics,
                        xs[i],
                        ys[i],
                        xs[i + 1],
                        ys[i + 1],
                        fragment,
                        zoom,
                        width,
                        elapsed,
                        left,
                        top,
                        right,
                        bottom,
                        lineMargin);
            } else {
                TreeAssemblyRenderer.renderSegmentCore(
                        graphics,
                        xs[i],
                        ys[i],
                        xs[i + 1],
                        ys[i + 1],
                        fragment,
                        zoom,
                        width,
                        CONNECTION_COLOR,
                        elapsed,
                        left,
                        top,
                        right,
                        bottom,
                        lineMargin);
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
        ConnectionEndpoints endpoints = connectionEndpoints(source, target);
        TerminalPanel.connection(
                graphics,
                viewport.treeX(endpoints.tx1(), deviceScale),
                viewport.treeY(endpoints.ty1(), deviceScale),
                viewport.treeX(endpoints.tx2(), deviceScale),
                viewport.treeY(endpoints.ty2(), deviceScale),
                nodeSlant,
                NODE_HEIGHT,
                endpoints.vertical(),
                progress,
                CONNECTION_COLOR,
                Math.max(1, viewport.contentZoom()));
    }

    private static ConnectionEndpoints connectionEndpoints(StoryTree.Node source, StoryTree.Node target) {
        float nodeSlant = TerminalPanel.slant(NODE_HEIGHT);
        float stepX = target.x() - source.x();
        float stepY = target.y() - source.y();
        boolean vertical = Math.abs(stepX) - NODE_WIDTH + nodeSlant < Math.abs(stepY) * nodeSlant / NODE_HEIGHT
                && Math.abs(stepY) - NODE_HEIGHT >= Math.abs(stepX) * NODE_HEIGHT / nodeSlant;
        if (vertical) {
            return new ConnectionEndpoints(
                    source.x() + NODE_WIDTH / 2.0F,
                    stepY < 0 ? source.y() : source.y() + NODE_HEIGHT,
                    target.x() + NODE_WIDTH / 2.0F,
                    stepY < 0 ? target.y() + NODE_HEIGHT : target.y(),
                    true);
        }
        boolean forward = stepX >= 0;
        float leftEdge = nodeSlant / 2;
        float rightEdge = NODE_WIDTH - nodeSlant / 2;
        return new ConnectionEndpoints(
                source.x() + (forward ? rightEdge : leftEdge),
                source.y() + NODE_HEIGHT / 2.0F,
                target.x() + (forward ? leftEdge : rightEdge),
                target.y() + NODE_HEIGHT / 2.0F,
                false);
    }
}
