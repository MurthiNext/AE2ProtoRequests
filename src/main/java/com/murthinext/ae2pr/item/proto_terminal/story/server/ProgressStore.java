package com.murthinext.ae2pr.item.proto_terminal.story.server;

import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.item.proto_terminal.story.model.Progress;
import com.murthinext.ae2pr.item.proto_terminal.story.model.StoryPack;
import java.io.IOException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

final class ProgressStore extends SavedData {

    private static final String DATA_NAME = "ae2pr_terminal_ink";
    private final Map<UUID, Progress> players = new HashMap<>();

    static ProgressStore get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(ProgressStore::load, ProgressStore::new, DATA_NAME);
    }

    Progress get(UUID player) {
        Progress progress = players.get(player);
        if (progress == null) {
            return new Progress();
        }
        pruneStaleNodes(player, progress);
        return progress;
    }

    Progress getOrCreate(UUID player) {
        Progress progress = players.computeIfAbsent(player, key -> new Progress());
        pruneStaleNodes(player, progress);
        return progress;
    }

    boolean update(UUID player, Progress progress) throws IOException {
        StoryPack serverPack = StoryPack.server();
        if (!serverPack.isValidProgramId(progress.programId)) {
            throw new IOException("Story snapshot programId does not match server story pack: " + progress.programId);
        }
        for (Map.Entry<String, Progress.NodeProgress> entry : progress.nodes.entrySet()) {
            String nodeId = entry.getKey();
            StoryPack.NodeDefinition def = serverPack.node(nodeId);
            if (def == null) {
                throw new IOException("Story snapshot references unknown node: " + nodeId);
            }
            Progress.NodeProgress node = entry.getValue();
            if (def.isDocument()) {
                if (!node.finished || !node.entry.isEmpty() || !node.decisions.isEmpty() || !node.log.isEmpty()) {
                    throw new IOException("Invalid document node progress: " + nodeId);
                }
            } else if (node.entry.isBlank()) {
                throw new IOException("Story node progress is missing entry: " + nodeId);
            }
        }
        Progress current = players.get(player);
        if (progress.epoch != (current == null ? 0 : current.epoch)) {
            return false;
        }
        // 上传只带当前块，其余块与服务端锁存态均沿用存档
        if (current != null) {
            pruneStaleNodes(player, current);
            Map<String, Progress.NodeProgress> nodes = new LinkedHashMap<>(current.nodes);
            nodes.putAll(progress.nodes);
            progress.nodes = nodes;
            progress.revealedNodes = new LinkedHashSet<>(current.revealedNodes);
            progress.unlockedNodes = new LinkedHashSet<>(current.unlockedNodes);
            if (progress.inkState.isEmpty() && progress.programId.equals(current.programId)) {
                progress.inkState = current.inkState;
            }
        } else {
            progress.revealedNodes = new LinkedHashSet<>();
            progress.unlockedNodes = new LinkedHashSet<>();
        }
        if (progress.nodes.size() > 128) {
            throw new IOException("Story node save data exceeds the size limit");
        }
        players.put(player, progress);
        setDirty();
        return true;
    }

    boolean recordLatchedNodes(UUID player, Set<String> newRevealed, Set<String> newUnlocked) {
        if (newRevealed.isEmpty() && newUnlocked.isEmpty()) {
            return false;
        }
        Progress progress = getOrCreate(player);
        boolean changed = progress.revealedNodes.addAll(newRevealed);
        changed |= progress.unlockedNodes.addAll(newUnlocked);
        changed |= progress.revealedNodes.addAll(newUnlocked);
        if (changed) {
            setDirty();
        }
        return changed;
    }

    private void pruneStaleNodes(UUID player, Progress progress) {
        StoryPack serverPack = StoryPack.server();
        List<String> stale = progress.nodes.keySet().stream()
                .filter(nodeId -> !serverPack.hasNode(nodeId))
                .toList();
        boolean prunedLocks = progress.revealedNodes.removeIf(nodeId -> !serverPack.hasNode(nodeId));
        prunedLocks |= progress.unlockedNodes.removeIf(nodeId -> !serverPack.hasNode(nodeId));
        if (stale.isEmpty() && !prunedLocks) {
            return;
        }
        if (!stale.isEmpty()) {
            stale.forEach(progress.nodes::remove);
            progress.inkState = "";
            ae2pr.LOGGER.info("Pruned {} obsolete story node(s) from player {}: {}", stale.size(), player, stale);
        }
        setDirty();
    }

    void resetAll(UUID player) {
        Progress previous = players.get(player);
        Progress progress = new Progress();
        progress.epoch = previous == null ? 1 : previous.epoch + 1;
        players.put(player, progress);
        setDirty();
    }

    boolean resetNode(UUID player, String nodeId) {
        Progress progress = players.get(player);
        if (progress == null || !progress.resetNode(nodeId)) {
            return false;
        }
        progress.epoch++;
        setDirty();
        return true;
    }

    private static ProgressStore load(CompoundTag tag) {
        ProgressStore data = new ProgressStore();
        CompoundTag players = tag.getCompound("players");
        for (String key : players.getAllKeys()) {
            try {
                Progress progress = Progress.decompress(players.getByteArray(key));
                data.players.put(UUID.fromString(key), progress);
            } catch (IOException | RuntimeException exception) {
                ae2pr.LOGGER.warn(
                        "Invalid proto terminal story save data, ignored record of player {}", key, exception);
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        CompoundTag playersTag = new CompoundTag();
        players.forEach((player, progress) -> {
            try {
                playersTag.putByteArray(player.toString(), progress.compress());
            } catch (IOException exception) {
                throw new IllegalStateException("Failed to save player story snapshot: " + player, exception);
            }
        });
        tag.put("players", playersTag);
        return tag;
    }
}
