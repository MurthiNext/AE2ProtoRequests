package com.murthinext.ae2pr.item.proto_terminal.story.network;

import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.api.ClientHooks;
import com.murthinext.ae2pr.core.network.ModNetwork;
import com.murthinext.ae2pr.item.proto_terminal.story.client.StoryClient;
import com.murthinext.ae2pr.item.proto_terminal.story.model.StoryDigest;
import com.murthinext.ae2pr.item.proto_terminal.story.model.StoryPack;
import java.util.List;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;
import org.apache.commons.lang3.tuple.Pair;

// 服务端 -> 客户端（登录握手）：下发服务端剧情包摘要，要求客户端回传自身摘要校验
final class StoryHandshakePacket implements IntSupplier {

    private int loginIndex;
    private final StoryDigest digest;

    StoryHandshakePacket(StoryDigest digest) {
        this.digest = digest;
    }

    int getLoginIndex() {
        return loginIndex;
    }

    void setLoginIndex(int loginIndex) {
        this.loginIndex = loginIndex;
    }

    @Override
    public int getAsInt() {
        return loginIndex;
    }

    static List<Pair<String, StoryHandshakePacket>> buildLoginPacketList(boolean isLocal) {
        StoryDigest serverDigest = StoryPack.server().digest();
        return List.of(Pair.of(ae2pr.MODID + ":story_digest", new StoryHandshakePacket(serverDigest)));
    }

    static void encode(StoryHandshakePacket packet, FriendlyByteBuf buffer) {
        packet.digest.write(buffer);
    }

    static StoryHandshakePacket decode(FriendlyByteBuf buffer) {
        return new StoryHandshakePacket(StoryDigest.read(buffer));
    }

    static void handle(StoryHandshakePacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        ClientHooks.run(() -> () -> {
            StoryDigest clientDigest = StoryClient.prepareHandshakeResponse(packet.digest);
            ModNetwork.CHANNEL.reply(new StoryHandshakeAckPacket(clientDigest), context);
        });
        context.setPacketHandled(true);
    }
}
