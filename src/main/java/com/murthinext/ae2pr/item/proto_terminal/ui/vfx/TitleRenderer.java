package com.murthinext.ae2pr.item.proto_terminal.ui.vfx;

import com.murthinext.ae2pr.item.proto_terminal.ui.graphics.TerminalSvg;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

// 终端仿签名 SVG 标题渲染器
@OnlyIn(Dist.CLIENT)
public final class TitleRenderer {

    public static final String TEXT = "Proto Terminal";
    private static final float PAD_X = 9.0F;
    private static final float PAD_Y = 2.5F;

    private TitleRenderer() {}

    public static void render(
            GuiGraphics graphics, float x, float y, int width, int height, float slant, float opacity, long elapsed) {
        TerminalSvg.TITLE.renderFit(
                graphics,
                x + slant * 0.5F + PAD_X,
                y + PAD_Y,
                width - slant - PAD_X * 2.0F,
                height - PAD_Y * 2.0F,
                opacity,
                elapsed);
    }
}
