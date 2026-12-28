package com.murthinext.ae2pr.item.proto_terminal.story.network;

import com.murthinext.ae2pr.item.proto_terminal.story.model.Progress;
import com.murthinext.ae2pr.item.proto_terminal.story.server.StoryServer;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

// 客户端 -> 服务端：上报压缩后的剧情快照
final class StoryUpdatePacket {

    private final byte[] snapshot;

    StoryUpdatePacket(byte[] snapshot) {
        this.snapshot = snapshot;
    }

    static void encode(StoryUpdatePacket packet, FriendlyByteBuf buffer) {
        buffer.writeByteArray(packet.snapshot);
    }

    static StoryUpdatePacket decode(FriendlyByteBuf buffer) {
        return new StoryUpdatePacket(buffer.readByteArray(Progress.MAX_UPDATE_BYTES));
    }

    static void handle(StoryUpdatePacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player != null) {
                StoryServer.handleProgressUpdate(player, packet.snapshot);
            }
        });
        context.setPacketHandled(true);
    }
}
