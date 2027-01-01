package com.murthinext.ae2pr.item.proto_terminal.ui;

import com.murthinext.ae2pr.item.proto_terminal.ui.graphics.TerminalFramebuffer;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.event.TickEvent;

@OnlyIn(Dist.CLIENT)
final class FadeOut {

    private static TerminalScreen fadingScreen;

    private FadeOut() {}

    static void begin(TerminalScreen screen) {
        fadingScreen = screen;
    }

    static void clear() {
        if (fadingScreen != null) {
            fadingScreen = null;
            TerminalFramebuffer.release();
        }
    }

    static void onRenderGui(RenderGuiEvent.Post event) {
        if (fadingScreen == null) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.screen != null || fadingScreen.isFadeOutFinished()) {
            clear();
            return;
        }
        fadingScreen.renderFadeOut(event.getGuiGraphics(), event.getPartialTick());
    }

    static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END && fadingScreen != null && fadingScreen.isFadeOutFinished()) {
            clear();
        }
    }
}
