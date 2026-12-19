package com.murthinext.ae2pr.api.machine.multiblock.port;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public record ChannelStatus(int required, int allocated, int capacity, Supply supply) {

    public static final ChannelStatus NONE = new ChannelStatus(0, 0, 0, Supply.HOST_MISSING);

    public enum Supply {
        HOST_MISSING(0, "gui.ae2pr.multiblock.channels.host_missing", ChatFormatting.RED),
        INSUFFICIENT(1, "gui.ae2pr.multiblock.channels.insufficient", ChatFormatting.GOLD),
        NORMAL(2, "gui.ae2pr.multiblock.channels.normal", ChatFormatting.GREEN);

        private static final Supply[] BY_ID = buildById();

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
            return id >= 0 && id < BY_ID.length && BY_ID[id] != null ? BY_ID[id] : HOST_MISSING;
        }

        private static Supply[] buildById() {
            int max = 0;
            for (Supply supply : values()) {
                max = Math.max(max, supply.id);
            }
            Supply[] byId = new Supply[max + 1];
            for (Supply supply : values()) {
                byId[supply.id] = supply;
            }
            return byId;
        }

        public MutableComponent text() {
            return Component.translatable(translationKey);
        }

        public Component coloredText() {
            return text().withStyle(color);
        }
    }
}
