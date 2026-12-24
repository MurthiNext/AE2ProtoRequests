package com.murthinext.ae2pr.item.proto_terminal.network;

import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.item.proto_terminal.story.StoryPack;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraftforge.network.HandshakeHandler;
import net.minecraftforge.network.NetworkEvent;

// 客户端 -> 服务端（登录握手应答）：回传客户端剧情包摘要，不一致时拒绝连接
public final class StoryHandshakeAckPacket implements IntSupplier {

    private int loginIndex;
    private final StoryPack.Digest digest;

    public StoryHandshakeAckPacket(StoryPack.Digest digest) {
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

    public static void encode(StoryHandshakeAckPacket packet, FriendlyByteBuf buffer) {
        packet.digest.write(buffer);
    }

    public static StoryHandshakeAckPacket decode(FriendlyByteBuf buffer) {
        return new StoryHandshakeAckPacket(StoryPack.Digest.read(buffer));
    }

    public static void handle(
            HandshakeHandler handler, StoryHandshakeAckPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        StoryPack.Digest expected = StoryPack.server().digest();
        StoryPack.Digest actual = packet.digest;
        if (!expected.matches(actual)) {
            ae2pr.LOGGER.warn(
                    "Rejected client connection due to story pack mismatch ({}): server={}, client={}",
                    expected.describeDifference(actual),
                    expected.shortHash(),
                    actual.shortHash());
            context.getNetworkManager()
                    .disconnect(Component.translatable(
                            "disconnect.ae2pr.story_mismatch", expected.shortHash(), actual.shortHash()));
        } else {
            ae2pr.LOGGER.debug("Verified client story pack digest {}", actual.shortHash());
        }
        context.setPacketHandled(true);
    }
}
