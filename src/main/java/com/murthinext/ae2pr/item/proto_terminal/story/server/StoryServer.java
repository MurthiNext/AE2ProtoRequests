package com.murthinext.ae2pr.item.proto_terminal.story.server;

import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.item.proto_terminal.story.model.Progress;
import com.murthinext.ae2pr.item.proto_terminal.story.network.StoryNetwork;
import com.murthinext.ae2pr.item.proto_terminal.story.runtime.StoryFunctionCall;
import com.murthinext.ae2pr.item.proto_terminal.story.runtime.StoryFunctions;
import java.io.IOException;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;

// 服务端剧情子系统统一出口
public final class StoryServer {

    private StoryServer() {}

    public static void installRuntimeHooks() {
        StoryFunctions.installCompletedLookup(StoryServer::isNodeCompleted);
    }

    public static void registerEvents(IEventBus forgeBus) {
        forgeBus.addListener(ServerPackReloader::onAddReloadListeners);
        forgeBus.addListener(ServerPackReloader::onServerStopped);
        forgeBus.addListener(StoryTracker::onPlayerLoggedIn);
        forgeBus.addListener(StoryTracker::onPlayerLoggedOut);
        forgeBus.addListener(StoryTracker::onAdvancementEarned);
        forgeBus.addListener(StoryTracker::onBlockBroken);
        forgeBus.addListener(StoryTracker::onLivingDeath);
        forgeBus.addListener(StoryTracker::onDimensionChanged);
        forgeBus.addListener(StoryTracker::onTagsUpdated);
        forgeBus.addListener(StoryTracker::onServerTick);
        forgeBus.addListener(StoryTracker::onServerStopped);
        forgeBus.addListener(RuntimeFunctionSync::onServerTick);
        forgeBus.addListener(RuntimeFunctionSync::onServerStopped);
    }

    public static void onInventorySlotChanged(ServerPlayer player, ItemStack stack) {
        StoryTracker.onInventorySlotChanged(player, stack);
    }

    public static boolean isNodeCompleted(ServerPlayer player, String nodeId) {
        Progress progress = ProgressStore.get(player.server).get(player.getUUID());
        Progress.NodeProgress node = progress.nodes.get(nodeId);
        return node != null && node.finished;
    }

    public static void resetAll(ServerPlayer player) {
        ProgressStore store = ProgressStore.get(player.server);
        store.resetAll(player.getUUID());
        StoryTracker.onProgressReset(player);
        StoryNetwork.sendProgressSync(player, store.get(player.getUUID()));
    }

    public static boolean resetNode(ServerPlayer player, String nodeId) {
        ProgressStore store = ProgressStore.get(player.server);
        boolean reset = store.resetNode(player.getUUID(), nodeId);
        StoryTracker.onProgressReset(player);
        StoryNetwork.sendProgressSync(player, store.get(player.getUUID()));
        return reset;
    }

    public static void handleProgressRequest(ServerPlayer player) {
        StoryTracker.ensureInitialized(player);
        StoryNetwork.sendProgressSync(player, ProgressStore.get(player.server).get(player.getUUID()));
    }

    public static void handleProgressUpdate(ServerPlayer player, byte[] snapshot) {
        try {
            Progress progress = Progress.decompress(snapshot);
            ProgressStore store = ProgressStore.get(player.server);
            if (!store.update(player.getUUID(), progress)) {
                StoryNetwork.sendProgressSync(player, store.get(player.getUUID()));
            } else {
                StoryTracker.onProgressUpdated(player);
            }
        } catch (IOException | RuntimeException exception) {
            ae2pr.LOGGER.warn("Invalid proto terminal story snapshot from player {}", player.getUUID(), exception);
            player.sendSystemMessage(Component.translatable("gui.ae2pr.proto_terminal.save_failed"));
            StoryNetwork.sendProgressSync(
                    player, ProgressStore.get(player.server).get(player.getUUID()));
        }
    }

    public static void handleWatch(ServerPlayer player, boolean watching, String language) {
        if (watching) {
            RuntimeFunctionSync.watch(player, language);
        } else {
            RuntimeFunctionSync.unwatch(player);
        }
    }

    public static void handleFunctionQuery(ServerPlayer player, StoryFunctionCall call) {
        RuntimeFunctionSync.queryDynamicFunction(player, call);
    }
}
