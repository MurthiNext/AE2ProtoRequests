package com.murthinext.ae2pr.api.machine.multiblock.port;

import net.minecraft.network.chat.Component;

public enum HatchSharePolicy {
    ALLOWED("tooltip.ae2pr.hatch.share.allowed"),
    FORBIDDEN("tooltip.ae2pr.hatch.share.denied");

    private final String tooltipKey;

    HatchSharePolicy(String tooltipKey) {
        this.tooltipKey = tooltipKey;
    }

    public String tooltipKey() {
        return tooltipKey;
    }

    public Component text() {
        return Component.translatable(tooltipKey);
    }
}
