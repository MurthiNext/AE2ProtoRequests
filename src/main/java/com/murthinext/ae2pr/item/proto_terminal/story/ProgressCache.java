package com.murthinext.ae2pr.item.proto_terminal.story;

import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.core.network.ModNetwork;
import com.murthinext.ae2pr.item.proto_terminal.network.StoryFunctionQueryPacket;
import com.murthinext.ae2pr.item.proto_terminal.network.StoryRequestPacket;
import com.murthinext.ae2pr.item.proto_terminal.network.StoryUpdatePacket;
import com.murthinext.ae2pr.item.proto_terminal.network.StoryWatchPacket;
import com.murthinext.ae2pr.item.proto_terminal.screen.TerminalScreen;
import com.murthinext.ae2pr.item.proto_terminal.story.runtime.StoryFunctionCall;
import java.io.IOException;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

// 终端剧情进度缓存
public final class ProgressCache {

    private static final int SUMMARY_LOG_LINES = 64;
    private static final Set<String> revealedNodes = new LinkedHashSet<>();
    private static final Set<String> unlockedNodes = new LinkedHashSet<>();
    private static final Map<String, Object> runtimeValues = new HashMap<>();
    private static final Set<String> queriedDynamicCalls = new HashSet<>();
    private static Progress progress = new Progress();
    private static boolean synced;
    private static boolean nodesSynced;
    private static boolean runtimeSynced;
    private static boolean saveErrorReported;

    private ProgressCache() {}

    public static Progress get() {
        return progress;
    }

    public static boolean isNodeRevealed(String nodeId) {
        return revealedNodes.contains(nodeId) || unlockedNodes.contains(nodeId);
    }

    public static boolean isNodeUnlocked(String nodeId) {
        return unlockedNodes.contains(nodeId);
    }

    public static Optional<Object> runtimeValue(StoryFunctionCall call) {
        if (!runtimeValues.containsKey(call.key())) {
            return Optional.empty();
        }
        return Optional.ofNullable(runtimeValues.get(call.key()));
    }

    public static void requestDynamicFunction(StoryFunctionCall call) {
        if (Minecraft.getInstance().getConnection() == null) {
            return;
        }
        if (queriedDynamicCalls.add(call.key())) {
            ModNetwork.sendToServer(new StoryFunctionQueryPacket(call));
        }
    }

    public static boolean isSynced() {
        return synced;
    }

    public static boolean areNodesSynced() {
        return nodesSynced;
    }

    public static boolean isRuntimeSynced() {
        return runtimeSynced;
    }

    public static void reset() {
        progress = new Progress();
        revealedNodes.clear();
        unlockedNodes.clear();
        runtimeValues.clear();
        queriedDynamicCalls.clear();
        synced = false;
        nodesSynced = false;
        runtimeSynced = false;
        saveErrorReported = false;
        StorySyncGuard.reset();
    }

    public static void request(String language, boolean needsRuntime) {
        synced = false;
        runtimeSynced = !needsRuntime;
        runtimeValues.clear();
        queriedDynamicCalls.clear();
        if (Minecraft.getInstance().getConnection() != null) {
            ModNetwork.sendToServer(StoryRequestPacket.INSTANCE);
            ModNetwork.sendToServer(StoryWatchPacket.start(language));
        }
    }

    public static void stopWatching() {
        if (Minecraft.getInstance().getConnection() != null) {
            ModNetwork.sendToServer(StoryWatchPacket.stop());
        }
    }

    public static void applyNodeLocks(Collection<String> revealed, Collection<String> unlocked) {
        nodesSynced = true;
        revealedNodes.clear();
        revealedNodes.addAll(revealed);
        unlockedNodes.clear();
        unlockedNodes.addAll(unlocked);
        revealedNodes.addAll(unlocked);
        if (Minecraft.getInstance().screen instanceof TerminalScreen screen) {
            screen.onUnlocksSynced();
        }
    }

    public static void applyRuntimeValues(boolean incremental, Map<String, Object> values) {
        runtimeSynced = true;
        if (!incremental) {
            runtimeValues.clear();
            queriedDynamicCalls.clear();
        }
        runtimeValues.putAll(values);
        if (Minecraft.getInstance().screen instanceof TerminalScreen screen) {
            screen.onUnlocksSynced();
        }
    }

    public static void apply(byte[] snapshot) {
        try {
            progress = Progress.decompress(snapshot);
            nodesSynced = true;
            revealedNodes.clear();
            revealedNodes.addAll(progress.revealedNodes);
            unlockedNodes.clear();
            unlockedNodes.addAll(progress.unlockedNodes);
            revealedNodes.addAll(progress.unlockedNodes);
            synced = true;
            saveErrorReported = false;
            TerminalScreen.onProgressSynced();
        } catch (IOException | RuntimeException exception) {
            ae2pr.LOGGER.error("Failed to sync proto terminal story progress", exception);
            if (Minecraft.getInstance().player != null) {
                Minecraft.getInstance()
                        .player
                        .sendSystemMessage(Component.translatable("gui.ae2pr.proto_terminal.load_failed"));
            }
        }
    }

    public static void record(Progress snapshot, String nodeId) {
        progress = snapshot;
        if (!synced || Minecraft.getInstance().getConnection() == null) {
            return;
        }
        try {
            byte[] bytes = upload(snapshot, nodeId, false).compress();
            if (bytes.length > Progress.MAX_UPDATE_BYTES) {
                // 超限时退化为只带权威态：对话与访问记录在下次载入时由回放重建
                bytes = upload(snapshot, nodeId, true).compress();
            }
            if (bytes.length > Progress.MAX_UPDATE_BYTES) {
                throw new IOException("Story node and shared Ink state exceed the upload limit");
            }
            ModNetwork.sendToServer(new StoryUpdatePacket(bytes));
        } catch (IOException exception) {
            if (!saveErrorReported) {
                ae2pr.LOGGER.error("Failed to save proto terminal reading progress", exception);
                if (Minecraft.getInstance().player != null) {
                    Minecraft.getInstance()
                            .player
                            .sendSystemMessage(Component.translatable("gui.ae2pr.proto_terminal.save_failed"));
                }
                saveErrorReported = true;
            }
        }
    }

    private static Progress upload(Progress snapshot, String nodeId, boolean summaryOnly) {
        Progress update = new Progress();
        update.epoch = snapshot.epoch;
        update.programId = snapshot.programId;
        update.variables.putAll(snapshot.variables);
        if (summaryOnly) {
            // 不带执行位置快照；服务端会保留同一编译产物下上一次的合法快照
            if (nodeId != null) {
                update.nodes.put(nodeId, summary(snapshot.nodes.get(nodeId)));
            } else {
                snapshot.nodes.forEach((id, node) -> update.nodes.put(id, summary(node)));
            }
            return update;
        }
        update.inkState = snapshot.inkState;
        if (nodeId != null) {
            update.nodes.put(nodeId, snapshot.nodes.get(nodeId));
        } else {
            update.nodes.putAll(snapshot.nodes);
        }
        return update;
    }

    private static Progress.NodeProgress summary(Progress.NodeProgress node) {
        Progress.NodeProgress copy = new Progress.NodeProgress();
        copy.entry = node.entry;
        copy.decisions = List.copyOf(node.decisions);
        copy.finished = node.finished;
        int from = Math.max(0, node.log.size() - SUMMARY_LOG_LINES);
        copy.log = List.copyOf(node.log.subList(from, node.log.size()));
        return copy;
    }
}
