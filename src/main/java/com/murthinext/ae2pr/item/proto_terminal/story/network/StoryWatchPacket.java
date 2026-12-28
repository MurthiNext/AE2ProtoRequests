package com.murthinext.ae2pr.item.proto_terminal.story.network;

import com.murthinext.ae2pr.item.proto_terminal.story.server.StoryServer;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

// 客户端 -> 服务端：开始或停止同步终端打开期间的服务端外部函数
final class StoryWatchPacket {

    private final boolean watching;
    private final String language;

    private StoryWatchPacket(boolean watching, String language) {
        this.watching = watching;
        this.language = language == null ? "" : language;
    }

    static StoryWatchPacket start(String language) {
        return new StoryWatchPacket(true, language);
    }

    static StoryWatchPacket stop() {
        return new StoryWatchPacket(false, "");
    }

    static void encode(StoryWatchPacket packet, FriendlyByteBuf buffer) {
        buffer.writeBoolean(packet.watching);
        buffer.writeUtf(packet.language, 64);
    }

    static StoryWatchPacket decode(FriendlyByteBuf buffer) {
        boolean watching = buffer.readBoolean();
        String language = buffer.readUtf(64);
        return new StoryWatchPacket(watching, language);
    }

    static void handle(StoryWatchPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player != null) {
                StoryServer.handleWatch(player, packet.watching, packet.language);
            }
        });
        context.setPacketHandled(true);
    }
}
