package com.murthinext.ae2pr.item.proto_terminal.story.network;

import com.murthinext.ae2pr.item.proto_terminal.story.server.StoryServer;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

// 客户端 -> 服务端：请求本玩家在当前存档里的源始终端阅读进度
final class StoryRequestPacket {

    static final StoryRequestPacket INSTANCE = new StoryRequestPacket();

    private StoryRequestPacket() {}

    static void encode(StoryRequestPacket packet, FriendlyByteBuf buffer) {}

    static StoryRequestPacket decode(FriendlyByteBuf buffer) {
        return INSTANCE;
    }

    static void handle(StoryRequestPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player != null) {
                StoryServer.handleProgressRequest(player);
            }
        });
        context.setPacketHandled(true);
    }
}
