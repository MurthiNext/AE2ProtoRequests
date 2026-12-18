package com.murthinext.ae2pr.api.machine.multiblock.client;

import com.murthinext.ae2pr.api.machine.client.GuiTextures;
import com.murthinext.nextui.client.GuiTooltips;
import com.murthinext.nextui.client.IconButton;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class MultiblockWorkSwitchButton extends IconButton {

    private final BooleanSupplier workPaused;
    private final BooleanSupplier pauseAfterRound;
    private final Consumer<Boolean> onPress;

    public MultiblockWorkSwitchButton(
            int x, int y, BooleanSupplier workPaused, BooleanSupplier pauseAfterRound, Consumer<Boolean> onPress) {
        super(
                x,
                y,
                Component.translatable("gui.ae2pr.multiblock.switch"),
                GuiTextures.BUTTON_SKIN,
                () -> workPaused.getAsBoolean() ? GuiTextures.WORK_SWITCH_OFF : GuiTextures.WORK_SWITCH_ON,
                () -> false,
                () -> {});
        this.workPaused = workPaused;
        this.pauseAfterRound = pauseAfterRound;
        this.onPress = onPress;
    }

    @Override
    public void onPress() {
        onPress.accept(Screen.hasShiftDown());
    }

    public boolean renderTooltipIfTarget(GuiGraphics graphics, Font font, int mouseX, int mouseY) {
        if (!GuiTooltips.isTooltipTarget(this)) {
            return false;
        }
        boolean paused = workPaused.getAsBoolean();
        List<Component> lines = new ArrayList<>(3);
        lines.add(Component.translatable(
                paused ? "gui.ae2pr.multiblock.switch.paused" : "gui.ae2pr.multiblock.switch.resumed"));
        if (paused && pauseAfterRound.getAsBoolean()) {
            lines.add(Component.translatable("gui.ae2pr.multiblock.switch.pending"));
        }
        lines.add(Component.translatable("gui.ae2pr.multiblock.switch.hint"));
        GuiTooltips.render(graphics, font, lines, mouseX, mouseY);
        return true;
    }
}
