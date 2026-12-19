package com.murthinext.ae2pr.api.machine.side;

import java.util.Locale;
import net.minecraft.network.chat.Component;

public enum SideMode {
    NONE(0),
    INPUT(1),
    OUTPUT(2),
    BOTH(3);

    private static final SideMode[] BY_ID = buildById();

    private final int id;

    SideMode(int id) {
        this.id = id;
    }

    public int id() {
        return id;
    }

    public static SideMode byId(int id) {
        return id >= 0 && id < BY_ID.length && BY_ID[id] != null ? BY_ID[id] : INPUT;
    }

    public boolean allowsInsert() {
        return this == INPUT || this == BOTH;
    }

    public boolean allowsExtract() {
        return this == OUTPUT || this == BOTH;
    }

    public SideMode next() {
        SideMode next = BY_ID[(id + 1) % BY_ID.length];
        return next != null ? next : INPUT;
    }

    public Component displayName() {
        return Component.translatable("gui.ae2pr.side_config.mode." + name().toLowerCase(Locale.ROOT));
    }

    private static SideMode[] buildById() {
        int max = 0;
        for (SideMode mode : values()) {
            max = Math.max(max, mode.id);
        }
        SideMode[] byId = new SideMode[max + 1];
        for (SideMode mode : values()) {
            byId[mode.id] = mode;
        }
        return byId;
    }
}
