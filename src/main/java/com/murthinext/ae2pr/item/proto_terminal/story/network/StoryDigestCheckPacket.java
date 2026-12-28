package com.murthinext.ae2pr.item.proto_terminal.story.network;

import com.murthinext.ae2pr.api.ClientHooks;
import com.murthinext.ae2pr.item.proto_terminal.story.client.StoryClient;
import com.murthinext.ae2pr.item.proto_terminal.story.model.StoryDigest;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

// 服务端 -> 客户端：服务端数据包重载后同步最新剧情包摘要
final class StoryDigestCheckPacket {

    private final StoryDigest digest;

    StoryDigestCheckPacket(StoryDigest digest) {
        this.digest = digest;
    }

    static void encode(StoryDigestCheckPacket packet, FriendlyByteBuf buffer) {
        packet.digest.write(buffer);
    }

    static StoryDigestCheckPacket decode(FriendlyByteBuf buffer) {
        return new StoryDigestCheckPacket(StoryDigest.read(buffer));
    }

    static void handle(StoryDigestCheckPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> ClientHooks.run(() -> () -> StoryClient.verifyServerReload(packet.digest)));
        context.setPacketHandled(true);
    }
}
