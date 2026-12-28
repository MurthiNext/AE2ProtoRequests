package com.murthinext.ae2pr.item.proto_terminal.ui.vfx;

import com.murthinext.ae2pr.item.proto_terminal.story.model.StoryTree;
import com.murthinext.ae2pr.item.proto_terminal.ui.graphics.TerminalPanel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

// 剧情树展开与节点分层入场时序计算
@OnlyIn(Dist.CLIENT)
public final class EntranceTimeline {

    public static final long OPEN_DURATION = 900;
    public static final long CONTENT_START = 250;
    public static final long HEADER_START = OPEN_DURATION - 150;
    public static final long NODE_DURATION = 240;
    public static final long CONNECTION_DURATION = 180;
    private static final long HEADER_DURATION = 160;
    private final Map<String, Entrance> entrances = new HashMap<>();

    private record Entrance(int layer, List<StoryTree.Node> sources) {}

    public EntranceTimeline(List<StoryTree.Node> nodes) {
        Map<String, StoryTree.Node> byId = new HashMap<>();
        Map<String, List<StoryTree.Node>> neighbors = new HashMap<>();
        for (StoryTree.Node node : nodes) {
            byId.put(node.id(), node);
            neighbors.put(node.id(), new ArrayList<>());
        }
        for (StoryTree.Node node : nodes) {
            for (String link : node.links()) {
                StoryTree.Node source = byId.get(link);
                if (source != null
                        && source != node
                        && !neighbors.get(node.id()).contains(source)) {
                    neighbors.get(node.id()).add(source);
                    neighbors.get(source.id()).add(node);
                }
            }
        }
        List<StoryTree.Node> ordered = new ArrayList<>(nodes);
        ordered.sort(Comparator.comparingInt(StoryTree.Node::x)
                .thenComparingInt(StoryTree.Node::depth)
                .thenComparingInt(StoryTree.Node::y)
                .thenComparing(StoryTree.Node::id));
        int column = 0;
        int columnLayer = 0;
        int lastLayer = -1;
        for (StoryTree.Node node : ordered) {
            if (entrances.isEmpty() || column != node.x()) {
                column = node.x();
                columnLayer = lastLayer + 1;
            }
            int layer = columnLayer;
            List<StoryTree.Node> sources = new ArrayList<>();
            for (StoryTree.Node neighbor : neighbors.get(node.id())) {
                Entrance previous = entrances.get(neighbor.id());
                if (previous != null) {
                    layer = Math.max(layer, previous.layer() + 1);
                    sources.add(neighbor);
                }
            }
            entrances.put(node.id(), new Entrance(layer, List.copyOf(sources)));
            lastLayer = Math.max(lastLayer, layer);
        }
    }

    public List<StoryTree.Node> sources(StoryTree.Node node) {
        return entrances.get(node.id()).sources();
    }

    public float opening(long elapsed) {
        return Mth.clamp(elapsed / (float) OPEN_DURATION, 0, 1);
    }

    public float headerOpacity(long elapsed) {
        return TerminalPanel.ease((elapsed - HEADER_START) / (float) HEADER_DURATION);
    }

    public long connectionStart(StoryTree.Node node) {
        return CONTENT_START + layer(node) * (CONNECTION_DURATION + NODE_DURATION);
    }

    public int layer(StoryTree.Node node) {
        return entrances.get(node.id()).layer();
    }

    public static float connectionProgress(long elapsed, long start) {
        return Mth.clamp((elapsed - start) / (float) CONNECTION_DURATION, 0, 1);
    }

    public static float nodeProgress(long elapsed, long start) {
        return TerminalPanel.ease((elapsed - start - CONNECTION_DURATION) / (float) NODE_DURATION);
    }

    public static float fadeOut(long elapsed, long duration) {
        return 1 - TerminalPanel.ease(elapsed / (float) Math.max(1, duration));
    }
}
