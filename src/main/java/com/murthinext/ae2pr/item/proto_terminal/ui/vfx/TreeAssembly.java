package com.murthinext.ae2pr.item.proto_terminal.ui.vfx;

import com.murthinext.ae2pr.api.util.MathUtils;
import com.murthinext.ae2pr.item.proto_terminal.story.model.StoryTree;
import com.murthinext.ae2pr.item.proto_terminal.ui.graphics.TerminalPanel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * 剧情树打开时的碎片碎裂布局、从左侧上下向右侧中间汇聚时序与缓动计算。
 */
@OnlyIn(Dist.CLIENT)
public final class TreeAssembly {

    public static final long SHARD_DURATION = 230;
    public static final long SEGMENT_DURATION = 220;
    public static final long LOCK_FLASH_DURATION = 140;
    public static final long SEGMENT_FLASH_DURATION = 110;

    private static final int SHARD_COLUMNS = 5;
    private static final int COMPACT_SHARD_COLUMNS = 3;
    private static final int SPARKS_PER_NODE = 10;
    private static final int COMPACT_SPARKS_PER_NODE = 6;
    private static final long NODE_INTERNAL_SPREAD = 75;
    private static final long MAX_WAVE_SPREAD = 240;
    private static final float STEP_DELAY = 70.0F;
    private static final float COLUMN_STEP = 168.0F;
    private static final long NODE_JITTER_MAX = 12;
    private static final long SHARD_JITTER_MAX = 10;
    private static final long SEGMENT_JITTER_MAX = 10;
    private static final float FADE_IN_FRACTION = 0.48F;

    private final long startTime;
    private final long endTime;
    private final float originX;
    private final Map<String, NodePlan> nodePlans;

    public record Shard(
            float u0,
            float u1,
            float v0,
            float v1,
            boolean upper,
            float dx,
            float dy,
            float angle,
            long start,
            int hash) {}

    public record Spark(
            float targetX, float targetY, float dx, float dy, float width, float height, long start, boolean bright) {}

    public record NodePlan(
            List<Shard> shards,
            List<Spark> sparks,
            long firstStart,
            long lockTime,
            long finishTime,
            float minDx,
            float minDy,
            float maxDy,
            int hash) {}

    public record SegmentFragment(float dx, float dy, float angle, long start, boolean upper) {}

    private TreeAssembly(long startTime, long endTime, float originX, Map<String, NodePlan> nodePlans) {
        this.startTime = startTime;
        this.endTime = endTime;
        this.originX = originX;
        this.nodePlans = nodePlans;
    }

    public static TreeAssembly empty() {
        return new TreeAssembly(0, 0, 0, Map.of());
    }

    public static TreeAssembly forNodes(
            List<StoryTree.Node> visibleNodes,
            ToIntFunction<StoryTree.Node> nodeWidthOf,
            ToIntFunction<StoryTree.Node> nodeHeightOf,
            long startTime) {
        if (visibleNodes.isEmpty()) {
            return empty();
        }
        List<StoryTree.Node> ordered = new ArrayList<>(visibleNodes);
        ordered.sort(Comparator.comparingInt(StoryTree.Node::x)
                .thenComparingInt(StoryTree.Node::y)
                .thenComparing(StoryTree.Node::id));
        float minX = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY;
        float minY = Float.POSITIVE_INFINITY;
        float maxY = Float.NEGATIVE_INFINITY;
        for (StoryTree.Node node : ordered) {
            int width = nodeWidthOf.applyAsInt(node);
            int height = nodeHeightOf.applyAsInt(node);
            float cx = node.x() + width * 0.5F;
            float cy = node.y() + height * 0.5F;
            minX = Math.min(minX, cx);
            maxX = Math.max(maxX, cx);
            minY = Math.min(minY, cy);
            maxY = Math.max(maxY, cy);
        }
        float centerY = (minY + maxY) * 0.5F;
        Map<String, NodePlan> plans = new HashMap<>(ordered.size());
        long maxEnd = startTime + SHARD_DURATION + LOCK_FLASH_DURATION;
        for (StoryTree.Node node : ordered) {
            int nodeWidth = nodeWidthOf.applyAsInt(node);
            int nodeHeight = nodeHeightOf.applyAsInt(node);
            float slant = TerminalPanel.slant(nodeHeight);
            float span = nodeWidth - slant;
            int nodeHash = MathUtils.mix32(node.id().hashCode());
            long wave = waveDelay(node.x() + nodeWidth * 0.5F, minX);
            long jitter = wave == 0 ? 0 : Math.round(MathUtils.hashUnit(nodeHash, 1) * NODE_JITTER_MAX);
            long nodeBase = startTime + wave + jitter;
            float branchBias = Mth.clamp((node.y() + nodeHeight * 0.5F - centerY) / 70.0F, -1.0F, 1.0F) * 8.0F;
            NodePlan plan = buildNodePlan(nodeHash, span, nodeHeight, slant, nodeBase, branchBias);
            plans.put(node.id(), plan);
            maxEnd = Math.max(maxEnd, plan.finishTime());
        }
        long maxSegmentEnd =
                startTime + waveDelay(maxX, minX) + SEGMENT_JITTER_MAX + SEGMENT_DURATION + SEGMENT_FLASH_DURATION;
        return new TreeAssembly(startTime, Math.max(maxEnd, maxSegmentEnd), minX, Map.copyOf(plans));
    }

    private static NodePlan buildNodePlan(
            int nodeHash, float span, int nodeHeight, float slant, long nodeBase, float branchBias) {
        boolean compact = span < 84.0F;
        int columns = compact ? COMPACT_SHARD_COLUMNS : SHARD_COLUMNS;
        int sparkCount = compact ? COMPACT_SPARKS_PER_NODE : SPARKS_PER_NODE;
        float[] cuts = new float[columns + 1];
        cuts[0] = 0.0F;
        cuts[columns] = span;
        for (int c = 1; c < columns; c++) {
            float offset = (MathUtils.hashUnit(nodeHash, 10 + c) - 0.5F) * 0.085F;
            cuts[c] = span * (c / (float) columns + offset);
        }

        List<Shard> shards = new ArrayList<>(columns * 2 + 2);
        long firstStart = Long.MAX_VALUE;
        long lockTime = nodeBase + SHARD_DURATION;
        float minDx = 0.0F;
        float minDy = 0.0F;
        float maxDy = 0.0F;
        int shardId = 0;

        for (int c = 0; c < columns; c++) {
            float u0 = cuts[c];
            float u1 = cuts[c + 1];
            float splitV = nodeHeight * (0.5F + (MathUtils.hashUnit(nodeHash, 20 + c) - 0.5F) * 0.24F);
            boolean subSplit = compact ? c == 1 : (c == 1 || c == 3);
            if (subSplit && splitV >= nodeHeight * 0.5F) {
                float upperSub = splitV * Mth.lerp(MathUtils.hashUnit(nodeHash, 30 + c), 0.34F, 0.44F);
                shardId = addShard(
                        shards,
                        nodeHash,
                        shardId,
                        u0,
                        u1,
                        0.0F,
                        upperSub,
                        true,
                        span,
                        nodeHeight,
                        nodeBase,
                        branchBias);
                shardId = addShard(
                        shards,
                        nodeHash,
                        shardId,
                        u0,
                        u1,
                        upperSub,
                        splitV,
                        true,
                        span,
                        nodeHeight,
                        nodeBase,
                        branchBias);
                shardId = addShard(
                        shards,
                        nodeHash,
                        shardId,
                        u0,
                        u1,
                        splitV,
                        nodeHeight,
                        false,
                        span,
                        nodeHeight,
                        nodeBase,
                        branchBias);
            } else if (subSplit) {
                float lowerSub =
                        splitV + (nodeHeight - splitV) * Mth.lerp(MathUtils.hashUnit(nodeHash, 30 + c), 0.56F, 0.66F);
                shardId = addShard(
                        shards, nodeHash, shardId, u0, u1, 0.0F, splitV, true, span, nodeHeight, nodeBase, branchBias);
                shardId = addShard(
                        shards,
                        nodeHash,
                        shardId,
                        u0,
                        u1,
                        splitV,
                        lowerSub,
                        false,
                        span,
                        nodeHeight,
                        nodeBase,
                        branchBias);
                shardId = addShard(
                        shards,
                        nodeHash,
                        shardId,
                        u0,
                        u1,
                        lowerSub,
                        nodeHeight,
                        false,
                        span,
                        nodeHeight,
                        nodeBase,
                        branchBias);
            } else {
                shardId = addShard(
                        shards, nodeHash, shardId, u0, u1, 0.0F, splitV, true, span, nodeHeight, nodeBase, branchBias);
                shardId = addShard(
                        shards,
                        nodeHash,
                        shardId,
                        u0,
                        u1,
                        splitV,
                        nodeHeight,
                        false,
                        span,
                        nodeHeight,
                        nodeBase,
                        branchBias);
            }
        }

        for (Shard shard : shards) {
            firstStart = Math.min(firstStart, shard.start());
            lockTime = Math.max(lockTime, shard.start() + SHARD_DURATION);
            minDx = Math.min(minDx, shard.dx());
            minDy = Math.min(minDy, shard.dy());
            maxDy = Math.max(maxDy, shard.dy());
        }

        List<Spark> sparks = new ArrayList<>(sparkCount);
        for (int i = 0; i < sparkCount; i++) {
            int sparkHash = MathUtils.mix32(nodeHash ^ ((i + 1) * 0x9E3779B9));
            boolean upper = (i & 1) == 0;
            float uNorm = MathUtils.hashUnit(sparkHash, 1);
            float u = uNorm * span;
            float v = upper
                    ? MathUtils.hashUnit(sparkHash, 2) * (nodeHeight * 0.45F)
                    : nodeHeight * (0.55F + MathUtils.hashUnit(sparkHash, 2) * 0.45F);
            float targetX = slant + u - TerminalPanel.EDGE_SLOPE * v;
            float dx = -(52.0F + uNorm * 34.0F + MathUtils.hashUnit(sparkHash, 3) * 28.0F);
            float dyMag = 32.0F + MathUtils.hashUnit(sparkHash, 4) * 42.0F;
            float dy = (upper ? -dyMag : dyMag) + branchBias * 0.8F;
            float width = Mth.lerp(MathUtils.hashUnit(sparkHash, 5), 2.6F, 6.4F);
            float height = Mth.lerp(MathUtils.hashUnit(sparkHash, 6), 1.1F, 2.2F);
            long sparkStart = nodeBase
                    + Math.round(uNorm * NODE_INTERNAL_SPREAD)
                    + Math.round(MathUtils.hashUnit(sparkHash, 7) * 14);
            sparks.add(
                    new Spark(targetX, v, dx, dy, width, height, sparkStart, MathUtils.hashUnit(sparkHash, 8) > 0.45F));
            minDx = Math.min(minDx, dx);
            minDy = Math.min(minDy, dy);
            maxDy = Math.max(maxDy, dy);
        }

        return new NodePlan(
                List.copyOf(shards),
                List.copyOf(sparks),
                firstStart,
                lockTime,
                lockTime + LOCK_FLASH_DURATION,
                minDx,
                minDy,
                maxDy,
                nodeHash);
    }

    private static int addShard(
            List<Shard> shards,
            int nodeHash,
            int shardId,
            float u0,
            float u1,
            float v0,
            float v1,
            boolean upper,
            float span,
            int nodeHeight,
            long nodeBase,
            float branchBias) {
        int hash = MathUtils.mix32(nodeHash ^ ((shardId + 1) * 0x517CC1B7));
        float uNorm = ((u0 + u1) * 0.5F) / span;
        float vNorm = ((v0 + v1) * 0.5F) / nodeHeight;
        // 外缘碎片从更靠上/下的左侧弧线切入，内层碎片从较近处收拢
        float outerWeight = upper ? (1.0F - vNorm) : vNorm;
        float dx = -(44.0F + uNorm * 28.0F + MathUtils.hashUnit(hash, 1) * 22.0F);
        float dyMag = 24.0F + outerWeight * 28.0F + MathUtils.hashUnit(hash, 2) * 16.0F;
        float dy = (upper ? -dyMag : dyMag) + branchBias;
        float angleMag = Mth.lerp(MathUtils.hashUnit(hash, 4), 0.24F, 0.62F);
        float angleSign = MathUtils.hashUnit(hash, 5) > 0.22F ? (upper ? 1.0F : -1.0F) : (upper ? -0.65F : 0.65F);
        float angle = angleMag * angleSign;
        long internalDelay = Math.round(uNorm * NODE_INTERNAL_SPREAD);
        long jitter = u0 <= 0.01F ? 0 : Math.round(MathUtils.hashUnit(hash, 3) * SHARD_JITTER_MAX);
        shards.add(new Shard(u0, u1, v0, v1, upper, dx, dy, angle, nodeBase + internalDelay + jitter, hash));
        return shardId + 1;
    }

    public NodePlan nodePlan(StoryTree.Node node) {
        return nodePlans.get(node.id());
    }

    public SegmentFragment segmentFragment(String sourceId, String targetId, int pieceIndex, float midTreeX) {
        int edgeHash = MathUtils.mix32(sourceId.hashCode() * 31 ^ targetId.hashCode());
        int segmentHash = MathUtils.mix32(edgeHash ^ ((pieceIndex + 1) * 0x9E3779B9));
        boolean baseUpper = (edgeHash & 1) == 0;
        boolean upper = (pieceIndex & 1) == 0 ? baseUpper : !baseUpper;
        float dx = -Mth.lerp(MathUtils.hashUnit(segmentHash, 1), 32.0F, 68.0F);
        float dyMag = Mth.lerp(MathUtils.hashUnit(segmentHash, 2), 22.0F, 46.0F);
        float angleMag = Mth.lerp(MathUtils.hashUnit(segmentHash, 4), 0.22F, 0.52F);
        float angle = upper ? angleMag : -angleMag;
        long wave = waveDelay(midTreeX, originX);
        long jitter = Math.round(MathUtils.hashUnit(segmentHash, 3) * SEGMENT_JITTER_MAX);
        return new SegmentFragment(dx, upper ? -dyMag : dyMag, angle, startTime + wave + jitter, upper);
    }

    public long endTime() {
        return endTime;
    }

    public static float progress(long elapsed, long start, long duration) {
        return Mth.clamp((elapsed - start) / (float) duration, 0, 1);
    }

    public static float motion(float progress) {
        return MathUtils.easeInCubic(progress);
    }

    public static float speed(float progress) {
        float value = Mth.clamp(progress, 0, 1);
        return value * value;
    }

    public static float opacity(float progress) {
        return MathUtils.smoothstep(progress / FADE_IN_FRACTION);
    }

    private static long waveDelay(float x, float originX) {
        float distance = Math.max(0.0F, x - originX);
        return Math.min(MAX_WAVE_SPREAD, Math.round(distance * STEP_DELAY / COLUMN_STEP));
    }
}
