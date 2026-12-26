package com.murthinext.ae2pr.item.proto_terminal.story;

import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.core.network.ModNetwork;
import com.murthinext.ae2pr.item.proto_terminal.network.StoryDigestCheckPacket;
import java.io.IOException;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.server.ServerLifecycleHooks;

public final class StoryPackEvents {

    private StoryPackEvents() {}

    @Mod.EventBusSubscriber(modid = ae2pr.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
    public static final class ServerEvents {

        private ServerEvents() {}

        @SubscribeEvent
        public static void onAddReloadListeners(AddReloadListenerEvent event) {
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
                        ModNetwork.CHANNEL.send(
                                PacketDistributor.ALL.noArg(), new StoryDigestCheckPacket(prepared.digest()));
                    }
                }
            });
        }

        @SubscribeEvent
        public static void onServerStopped(ServerStoppedEvent event) {
            StoryPack.clearServer();
        }
    }

    @Mod.EventBusSubscriber(modid = ae2pr.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ClientEvents {

        private ClientEvents() {}

        @SubscribeEvent
        public static void onRegisterClientReloadListeners(RegisterClientReloadListenersEvent event) {
            event.registerReloadListener((ResourceManagerReloadListener) resourceManager -> {
                StoryPack reloaded = StoryPack.reloadClient(resourceManager);
                StorySyncGuard.verifyAfterClientReload(reloaded);
            });
        }
    }
}
