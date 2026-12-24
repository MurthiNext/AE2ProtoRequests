package com.murthinext.ae2pr.item.proto_terminal.network;

import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.api.ClientHooks;
import com.murthinext.ae2pr.core.network.ModNetwork;
import com.murthinext.ae2pr.item.proto_terminal.story.StoryPack;
import com.murthinext.ae2pr.item.proto_terminal.story.StorySyncGuard;
import java.util.List;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;
import org.apache.commons.lang3.tuple.Pair;

// 服务端 -> 客户端（登录握手）：下发服务端剧情包摘要，要求客户端回传自身摘要校验
public final class StoryHandshakePacket implements IntSupplier {

    private int loginIndex;
    private final StoryPack.Digest digest;

    public StoryHandshakePacket(StoryPack.Digest digest) {
        this.digest = digest;
    }

    public int getLoginIndex() {
        return loginIndex;
    }

    public void setLoginIndex(int loginIndex) {
        this.loginIndex = loginIndex;
    }

    @Override
    public int getAsInt() {
        return loginIndex;
    }

    public StoryPack.Digest digest() {
        return digest;
    }

    public static List<Pair<String, StoryHandshakePacket>> buildLoginPacketList(boolean isLocal) {
        StoryPack.Digest serverDigest = StoryPack.server().digest();
        return List.of(Pair.of(ae2pr.MODID + ":story_digest", new StoryHandshakePacket(serverDigest)));
    }

    public static void encode(StoryHandshakePacket packet, FriendlyByteBuf buffer) {
        packet.digest.write(buffer);
    }

    public static StoryHandshakePacket decode(FriendlyByteBuf buffer) {
        return new StoryHandshakePacket(StoryPack.Digest.read(buffer));
    }

    public static void handle(StoryHandshakePacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        ClientHooks.run(() -> () -> {
            StoryPack.Digest clientDigest = StorySyncGuard.prepareHandshakeResponse(packet.digest);
            ModNetwork.CHANNEL.reply(new StoryHandshakeAckPacket(clientDigest), context);
        });
        context.setPacketHandled(true);
    }
}
