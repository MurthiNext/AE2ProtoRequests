package com.murthinext.ae2pr.device.computation_controller;

import com.murthinext.ae2pr.api.machine.client.AbstractMachineScreen;
import com.murthinext.ae2pr.api.text.AmountText;
import com.murthinext.ae2pr.core.registry.ModGuide;
import com.murthinext.nextui.client.GuiTheme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public class ComputationControllerScreen extends AbstractMachineScreen<ComputationControllerMenu> {

    private static final String LANG = "gui.ae2pr.computation_controller.";
    private static final GuiTheme THEME = new GuiTheme(0xFFE0D0FF, 0xFFD1A6FF, 0x80634C8B);

    private static final int TEXT_X = 7;
    private static final int ENDPOINTS_Y = 30;
    private static final int ROLES_Y = 43;

    private static final int COLOR_LABEL = 0xAAB8C6;
    private static final int COLOR_VALUE = 0xACE9FF;

    public ComputationControllerScreen(
            ComputationControllerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected ResourceLocation guidePage() {
        return ModGuide.INDEX_PAGE;
    }

    @Override
    protected GuiTheme theme() {
        return THEME;
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        drawRow(
                graphics,
                ENDPOINTS_Y,
                "data_endpoints",
                Component.literal(
                        AmountText.exact(menu.usedDataEndpoints) + " / " + AmountText.exact(menu.totalDataEndpoints)));
        drawRow(
                graphics,
                ROLES_Y,
                "endpoint_roles",
                Component.translatable(
                        LANG + "endpoint_roles_value",
                        AmountText.exact(menu.activeSenders),
                        AmountText.exact(menu.activeReceivers)));
    }

    private void drawRow(GuiGraphics graphics, int y, String labelKey, Component value) {
        Component label = Component.translatable(LANG + labelKey);
        graphics.drawString(font, label, TEXT_X, y, COLOR_LABEL, false);
        graphics.drawString(font, value, imageWidth - TEXT_X - font.width(value), y, COLOR_VALUE, false);
    }
}
