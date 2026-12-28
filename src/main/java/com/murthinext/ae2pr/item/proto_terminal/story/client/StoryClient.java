package com.murthinext.ae2pr.item.proto_terminal.story.client;

import com.murthinext.ae2pr.item.proto_terminal.story.model.Progress;
import com.murthinext.ae2pr.item.proto_terminal.story.model.StoryDigest;
import com.murthinext.ae2pr.item.proto_terminal.story.model.StoryPack;
import com.murthinext.ae2pr.item.proto_terminal.story.model.StoryTree;
import com.murthinext.ae2pr.item.proto_terminal.story.runtime.StoryFunctionCall;
import java.io.IOException;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.IEventBus;

// 客户端剧情子系统统一出口
@OnlyIn(Dist.CLIENT)
public final class StoryClient {

    public interface SyncListener {

        void onProgressSynced();

        void onUnlocksSynced();
    }

    private StoryClient() {}

    public static void registerEvents(IEventBus modBus) {
        modBus.addListener((RegisterClientReloadListenersEvent event) ->
                event.registerReloadListener((ResourceManagerReloadListener) resourceManager -> {
                    StoryPack reloaded = StoryPack.reloadClient(resourceManager);
                    StorySyncGuard.verifyAfterClientReload(reloaded);
                }));
    }

    public static void setSyncListener(@Nullable SyncListener listener) {
        ProgressCache.setSyncListener(listener);
    }

    public static void clearSyncListener(SyncListener listener) {
        ProgressCache.clearSyncListener(listener);
    }

    public static StoryTree loadTree() throws IOException {
        Minecraft minecraft = Minecraft.getInstance();
        StoryPack pack = StoryPack.clientOrLoad(minecraft.getResourceManager());
        StorySyncGuard.assertClientMatchesServer(pack);
        return StoryTree.fromPack(pack, minecraft.getLanguageManager().getSelected(), minecraft.getResourceManager());
    }

    public static Progress progress() {
        return ProgressCache.get();
    }

    public static boolean isSynced() {
        return ProgressCache.isSynced();
    }

    public static boolean areNodesSynced() {
        return ProgressCache.areNodesSynced();
    }

    public static boolean isRuntimeSynced() {
        return ProgressCache.isRuntimeSynced();
    }

    public static boolean isNodeRevealed(String nodeId) {
        return ProgressCache.isNodeRevealed(nodeId);
    }

    public static boolean isNodeUnlocked(String nodeId) {
        return ProgressCache.isNodeUnlocked(nodeId);
    }

    public static Optional<Object> runtimeValue(StoryFunctionCall call) {
        return ProgressCache.runtimeValue(call);
    }

    public static void requestDynamicFunction(StoryFunctionCall call) {
        ProgressCache.requestDynamicFunction(call);
    }

    public static void requestSync(String language, boolean needsRuntime) {
        ProgressCache.request(language, needsRuntime);
    }

    public static void stopWatching() {
        ProgressCache.stopWatching();
    }

    public static void recordProgress(Progress snapshot, @Nullable String nodeId) {
        ProgressCache.record(snapshot, nodeId);
    }

    public static void reset() {
        ProgressCache.reset();
    }

    public static void applyProgressSnapshot(byte[] snapshot) {
        ProgressCache.apply(snapshot);
    }

    public static void applyNodeLocks(Collection<String> revealed, Collection<String> unlocked) {
        ProgressCache.applyNodeLocks(revealed, unlocked);
    }

    public static void applyRuntimeValues(boolean incremental, Map<String, Object> values) {
        ProgressCache.applyRuntimeValues(incremental, values);
    }

    public static StoryDigest prepareHandshakeResponse(StoryDigest expectedServerDigest) {
        return StorySyncGuard.prepareHandshakeResponse(expectedServerDigest);
    }

    public static void verifyServerReload(StoryDigest newServerDigest) {
        StorySyncGuard.verifyServerReload(newServerDigest);
    }
}
