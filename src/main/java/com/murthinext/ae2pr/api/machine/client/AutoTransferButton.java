package com.murthinext.ae2pr.api.machine.client;

import com.murthinext.ae2pr.api.machine.side.AutoTransfer;
import com.murthinext.nextui.client.IconButton;
import java.util.function.BooleanSupplier;
import net.minecraft.network.chat.Component;

public class AutoTransferButton extends IconButton {

    public AutoTransferButton(int x, int y, AutoTransfer transfer, BooleanSupplier state, Runnable onPress) {
        super(
                x,
                y,
                Component.translatable(transfer.buttonTitleKey()),
                GuiTextures.BUTTON_SKIN,
                () -> GuiTextures.autoTransferIcon(transfer, state.getAsBoolean()),
                () -> false,
                onPress);
    }
}
