package com.murthinext.ae2pr.item.proto_terminal.network;

import com.murthinext.ae2pr.api.ClientHooks;
import com.murthinext.ae2pr.item.proto_terminal.story.StoryPack;
import com.murthinext.ae2pr.item.proto_terminal.story.StorySyncGuard;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

// 服务端 -> 客户端：服务端数据包重载后同步最新剧情包摘要
public final class StoryDigestCheckPacket {

    private final StoryPack.Digest digest;

    public StoryDigestCheckPacket(StoryPack.Digest digest) {
        this.digest = digest;
    }

    public static void encode(StoryDigestCheckPacket packet, FriendlyByteBuf buffer) {
        packet.digest.write(buffer);
    }

    public static StoryDigestCheckPacket decode(FriendlyByteBuf buffer) {
        return new StoryDigestCheckPacket(StoryPack.Digest.read(buffer));
    }

    public static void handle(StoryDigestCheckPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> ClientHooks.run(() -> () -> StorySyncGuard.verifyServerReload(packet.digest)));
        context.setPacketHandled(true);
    }
}
