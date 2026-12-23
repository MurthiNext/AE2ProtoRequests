package com.murthinext.ae2pr.api.text;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

public final class CommonTooltips {

    private CommonTooltips() {}

    public static Component disabledByServer() {
        return Component.translatable("tooltip.ae2pr.item_disabled").withStyle(ChatFormatting.RED);
    }
}
