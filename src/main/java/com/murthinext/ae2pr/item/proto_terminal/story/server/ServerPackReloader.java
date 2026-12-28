package com.murthinext.ae2pr.item.proto_terminal.story.server;

import com.murthinext.ae2pr.item.proto_terminal.story.model.StoryPack;
import com.murthinext.ae2pr.item.proto_terminal.story.network.StoryNetwork;
import java.io.IOException;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.server.ServerLifecycleHooks;

final class ServerPackReloader {

    private ServerPackReloader() {}

    static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new SimplePreparableReloadListener<StoryPack>() {
            @Override
            protected StoryPack prepare(ResourceManager resourceManager, ProfilerFiller profiler) {
                try {
                    return StoryPack.loadServer(resourceManager);
                } catch (IOException exception) {
                    throw new IllegalStateException("Failed to load server story pack", exception);
                }
            }

            @Override
            protected void apply(StoryPack prepared, ResourceManager resourceManager, ProfilerFiller profiler) {
                StoryPack.installServer(prepared);
                MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
                StoryTracker.onServerPackReloaded(server);
                if (server != null && !server.getPlayerList().getPlayers().isEmpty()) {
                    StoryNetwork.broadcastDigest(prepared.digest());
                }
            }
        });
    }

    static void onServerStopped(ServerStoppedEvent event) {
        StoryPack.clearServer();
    }
}
