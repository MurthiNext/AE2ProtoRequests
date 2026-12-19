package com.murthinext.ae2pr.api.machine.client;

import com.murthinext.ae2pr.api.machine.side.AutoTransfer;
import com.murthinext.nextui.client.IconButton;
import java.util.function.BooleanSupplier;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public class AutoTransferButton extends IconButton {

    public AutoTransferButton(int x, int y, AutoTransfer transfer, BooleanSupplier state, Runnable onPress) {
        super(
                x,
                y,
                Component.translatable(transfer.buttonTitleKey()),
                GuiTextures.BUTTON_SKIN,
                () -> icon(transfer, state.getAsBoolean()),
                () -> false,
                onPress);
    }

    static ResourceLocation icon(AutoTransfer transfer, boolean enabled) {
        return switch (transfer) {
            case PULL -> enabled ? GuiTextures.PULL_ON : GuiTextures.PULL_OFF;
            case PUSH -> enabled ? GuiTextures.PUSH_ON : GuiTextures.PUSH_OFF;
        };
    }
}
