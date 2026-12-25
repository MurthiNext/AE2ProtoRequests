package com.murthinext.ae2pr.api.machine.multiblock.client;

import com.murthinext.ae2pr.api.machine.client.MachineStyleHook;
import com.murthinext.ae2pr.api.machine.multiblock.AbstractMultiblockControllerMenu;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMode;
import com.murthinext.nextui.client.GuiSidebar;
import com.murthinext.nextui.client.GuiTooltips;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class MultiblockControllerScreen<M extends AbstractMultiblockControllerMenu<?>>
        extends AbstractMultiblockControllerScreen<M> {

    private MultiblockModeButton modeButton;

    public MultiblockControllerScreen(M menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected int toolbarButtons() {
        return menu.hasModeSwitch() ? 2 : 1;
    }

    @Override
    protected void init() {
        super.init();
        MultiblockMode mode = menu.getMode();
        if (mode != null && menu.modeSwitchButtonId() >= 0) {
            GuiSidebar toolbar = toolbar();
            Map<MultiblockMode, MultiblockModeButton.Icon> icons =
                    MachineStyleHook.of(menu.definition()) instanceof MultiblockMachineStyle style
                            ? style.modeIcons()
                            : Map.of();
            modeButton = new MultiblockModeButton(toolbar.cellX(), toolbar.cellY(1), mode, icons, () -> {
                if (minecraft != null && minecraft.gameMode != null) {
                    minecraft.gameMode.handleInventoryButtonClick(menu.containerId, menu.modeSwitchButtonId());
                }
            });
            addRenderableWidget(modeButton);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        MultiblockMode mode = menu.getMode();
        if (modeButton != null && mode != null) {
            modeButton.setMode(mode);
            modeButton.active = !menu.isBusy();
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    protected void renderExtraLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        Component label = modeLabel();
        if (label != null) {
            graphics.drawString(font, label, TEXT_X, EXTRA_Y, theme().titleColor(), false);
        }
    }

    @Override
    protected boolean renderToolbarTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (super.renderToolbarTooltip(graphics, mouseX, mouseY)) {
            return true;
        }
        Component label = modeLabel();
        if (modeButton == null || !GuiTooltips.isTooltipTarget(modeButton) || label == null) {
            return false;
        }
        GuiTooltips.render(
                graphics,
                font,
                List.of(
                        label,
                        Component.translatable(
                                menu.isBusy()
                                        ? "gui.ae2pr.multiblock.mode.locked"
                                        : "gui.ae2pr.multiblock.mode.switch")),
                mouseX,
                mouseY);
        return true;
    }

    private Component modeLabel() {
        MultiblockMode mode = menu.getMode();
        return mode != null ? Component.translatable("gui.ae2pr.multiblock.mode", mode.displayName()) : null;
    }
}
