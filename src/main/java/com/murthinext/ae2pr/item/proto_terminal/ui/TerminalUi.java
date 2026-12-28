package com.murthinext.ae2pr.item.proto_terminal.ui;

import com.murthinext.ae2pr.item.proto_terminal.ui.graphics.ShapeRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.eventbus.api.IEventBus;

// 终端客户端 UI 子域统一出口
@OnlyIn(Dist.CLIENT)
public final class TerminalUi {

    private TerminalUi() {}

    public static void registerEvents(IEventBus modBus, IEventBus forgeBus) {
        modBus.addListener(ShapeRenderer::registerShaders);
        forgeBus.addListener(FadeOut::onRenderGui);
        forgeBus.addListener(FadeOut::onClientTick);
    }

    public static void open() {
        TerminalScreen.open();
    }

    public static void clearFadeOut() {
        FadeOut.clear();
    }
}
