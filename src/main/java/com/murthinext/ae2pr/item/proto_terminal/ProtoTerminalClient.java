package com.murthinext.ae2pr.item.proto_terminal;

import com.murthinext.ae2pr.item.proto_terminal.multiblock.MultiblockSupport;
import com.murthinext.ae2pr.item.proto_terminal.story.client.StoryClient;
import com.murthinext.ae2pr.item.proto_terminal.ui.TerminalUi;
import net.minecraft.core.BlockPos;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.eventbus.api.IEventBus;

// 源始终端客户端对外统一入口
@OnlyIn(Dist.CLIENT)
public final class ProtoTerminalClient {

    private ProtoTerminalClient() {}

    public static void registerEvents(IEventBus modBus, IEventBus forgeBus) {
        StoryClient.registerEvents(modBus);
        TerminalUi.registerEvents(modBus, forgeBus);
        MultiblockSupport.registerClientEvents(forgeBus);
    }

    public static void openTerminal() {
        TerminalUi.open();
    }

    public static void toggleInspector(BlockPos pos) {
        MultiblockSupport.toggleInspector(pos);
    }

    public static void refreshInspector(BlockPos pos) {
        MultiblockSupport.refreshInspector(pos);
    }

    public static void onLogout() {
        StoryClient.reset();
        MultiblockSupport.clearInspector();
        TerminalUi.clearFadeOut();
    }

    public static void onBakingCompleted() {
        MultiblockSupport.invalidateInspectorMesh();
    }
}
