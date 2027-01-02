package com.murthinext.ae2pr.api.machine.client;

import com.murthinext.ae2pr.api.machine.RedstoneMode;
import com.murthinext.nextui.client.GuiTooltips;
import com.murthinext.nextui.client.IconButton;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

public final class RedstoneControlButton extends IconButton {

    private final Supplier<RedstoneMode> mode;

    public RedstoneControlButton(int x, int y, Supplier<RedstoneMode> mode, Runnable onPress) {
        super(
                x,
                y,
                Component.translatable("gui.ae2pr.redstone.title"),
                GuiTextures.BUTTON_SKIN,
                () -> GuiTextures.redstoneIcon(mode.get()),
                () -> false,
                onPress);
        this.mode = mode;
    }

    public boolean renderTooltipIfTarget(GuiGraphics graphics, Font font, int mouseX, int mouseY) {
        if (!GuiTooltips.isTooltipTarget(this)) {
            return false;
        }
        List<Component> lines = List.of(
                Component.translatable("gui.ae2pr.redstone.title"),
                Component.translatable(mode.get().translationKey()));
        GuiTooltips.render(graphics, font, lines, mouseX, mouseY);
        return true;
    }
}
