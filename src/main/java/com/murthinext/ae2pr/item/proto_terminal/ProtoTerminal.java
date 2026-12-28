package com.murthinext.ae2pr.item.proto_terminal;

import com.murthinext.ae2pr.item.proto_terminal.story.model.StoryPack;
import com.murthinext.ae2pr.item.proto_terminal.story.network.StoryNetwork;
import com.murthinext.ae2pr.item.proto_terminal.story.runtime.StoryFunctions;
import com.murthinext.ae2pr.item.proto_terminal.story.server.StoryServer;
import java.io.IOException;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.network.simple.SimpleChannel;

// 源始终端通用与服务端对外统一入口
public final class ProtoTerminal {

    private ProtoTerminal() {}

    public static int registerPackets(SimpleChannel channel, int startId) {
        return StoryNetwork.registerPackets(channel, startId);
    }

    public static void registerEvents(IEventBus forgeBus) {
        StoryServer.installRuntimeHooks();
        StoryServer.registerEvents(forgeBus);
    }

    public static void onInventorySlotChanged(ServerPlayer player, ItemStack stack) {
        StoryServer.onInventorySlotChanged(player, stack);
    }

    public static void resetAllStory(ServerPlayer player) {
        StoryServer.resetAll(player);
    }

    public static boolean resetStoryNode(ServerPlayer player, String nodeId) {
        return StoryServer.resetNode(player, nodeId);
    }

    public static void runSelfCheck(List<String> missing) {
        StoryFunctions.ensureBuiltins();
        if (StoryFunctions.all().isEmpty()) {
            missing.add("StoryFunctions");
        }
        try {
            StoryPack builtIn = StoryPack.loadBuiltIn();
            if (!builtIn.digest().isValid()) {
                missing.add("StoryPack built-in digest");
            }
        } catch (IOException | RuntimeException exception) {
            missing.add("StoryPack built-in: " + exception.getMessage());
        }
    }
}
