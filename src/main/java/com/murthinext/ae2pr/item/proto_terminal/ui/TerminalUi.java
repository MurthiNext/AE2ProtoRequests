package com.murthinext.ae2pr.item.proto_terminal.ui;

import com.murthinext.ae2pr.item.proto_terminal.ui.graphics.ShapeRenderer;
import com.murthinext.ae2pr.item.proto_terminal.ui.graphics.TerminalFramebuffer;
import com.murthinext.ae2pr.item.proto_terminal.ui.graphics.TerminalIconRenderer;
import com.murthinext.ae2pr.item.proto_terminal.ui.graphics.TerminalSvg;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.IEventBus;

// 终端客户端 UI 子域统一出口
@OnlyIn(Dist.CLIENT)
public final class TerminalUi {

    private TerminalUi() {}

    public static void registerEvents(IEventBus modBus, IEventBus forgeBus) {
        modBus.addListener(ShapeRenderer::registerShaders);
        modBus.addListener(TerminalIconRenderer::registerShaders);
        modBus.addListener((RegisterClientReloadListenersEvent event) ->
                event.registerReloadListener(TerminalSvg.createReloadListener()));
        forgeBus.addListener(FadeOut::onRenderGui);
        forgeBus.addListener(FadeOut::onClientTick);
    }

    public static void open() {
        TerminalScreen.open();
    }

    public static void reset() {
        FadeOut.clear();
        TerminalScreen.clearSavedView();
        TerminalFramebuffer.release();
        TerminalSvg.release();
    }
}
