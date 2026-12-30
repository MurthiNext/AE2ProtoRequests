package com.murthinext.ae2pr.api.machine.side;

import com.murthinext.ae2pr.api.util.EnumUtils;
import com.murthinext.ae2pr.api.util.TextUtils;
import net.minecraft.network.chat.Component;

public enum SideMode {
    NONE(0),
    INPUT(1),
    OUTPUT(2),
    BOTH(3);

    private static final EnumUtils.IdTable<SideMode> BY_ID = EnumUtils.IdTable.of(values(), SideMode::id, INPUT);

    private final int id;

    SideMode(int id) {
        this.id = id;
    }

    public int id() {
        return id;
    }

    public static SideMode byId(int id) {
        return BY_ID.byId(id);
    }

    public boolean allowsInsert() {
        return this == INPUT || this == BOTH;
    }

    public boolean allowsExtract() {
        return this == OUTPUT || this == BOTH;
    }

    public SideMode next() {
        return BY_ID.byId((id + 1) % BY_ID.size());
    }

    public Component displayName() {
        return Component.translatable("gui.ae2pr.side_config.mode." + TextUtils.lowerName(this));
    }
}
