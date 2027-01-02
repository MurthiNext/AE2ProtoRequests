package com.murthinext.ae2pr.api.machine;

import java.util.Locale;

public enum RedstoneMode {
    IGNORE,
    HIGH,
    LOW;

    public RedstoneMode next() {
        RedstoneMode[] all = values();
        return all[(ordinal() + 1) % all.length];
    }

    public boolean isAllowed(boolean powered) {
        return switch (this) {
            case IGNORE -> true;
            case HIGH -> powered;
            case LOW -> !powered;
        };
    }

    public String translationKey() {
        return "gui.ae2pr.redstone." + name().toLowerCase(Locale.ROOT);
    }
}
