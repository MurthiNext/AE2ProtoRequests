package com.murthinext.ae2pr.api.machine.multiblock.port;

import com.murthinext.ae2pr.api.util.EnumUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public record ChannelStatus(int required, int allocated, int capacity, Supply supply) {

    public static final ChannelStatus NONE = new ChannelStatus(0, 0, 0, Supply.HOST_MISSING);

    public enum Supply {
        HOST_MISSING(0, "gui.ae2pr.multiblock.channels.host_missing", ChatFormatting.RED),
        INSUFFICIENT(1, "gui.ae2pr.multiblock.channels.insufficient", ChatFormatting.GOLD),
        NORMAL(2, "gui.ae2pr.multiblock.channels.normal", ChatFormatting.GREEN);

        private static final EnumUtils.IdTable<Supply> BY_ID = EnumUtils.IdTable.of(values(), Supply::id, HOST_MISSING);

        private final int id;
        private final String translationKey;
        private final ChatFormatting color;

        Supply(int id, String translationKey, ChatFormatting color) {
            this.id = id;
            this.translationKey = translationKey;
            this.color = color;
        }

        public int id() {
            return id;
        }

        public static Supply byId(int id) {
            return BY_ID.byId(id);
        }

        public MutableComponent text() {
            return Component.translatable(translationKey);
        }

        public Component coloredText() {
            return text().withStyle(color);
        }
    }
}
