package com.murthinext.ae2pr.item.proto_terminal.story.network;

import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.item.proto_terminal.story.model.StoryDigest;
import com.murthinext.ae2pr.item.proto_terminal.story.model.StoryPack;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraftforge.network.HandshakeHandler;
import net.minecraftforge.network.NetworkEvent;

// 客户端 -> 服务端（登录握手应答）：回传客户端剧情包摘要，不一致时拒绝连接
final class StoryHandshakeAckPacket implements IntSupplier {

    private int loginIndex;
    private final StoryDigest digest;

    StoryHandshakeAckPacket(StoryDigest digest) {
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

    static void encode(StoryHandshakeAckPacket packet, FriendlyByteBuf buffer) {
        packet.digest.write(buffer);
    }

    static StoryHandshakeAckPacket decode(FriendlyByteBuf buffer) {
        return new StoryHandshakeAckPacket(StoryDigest.read(buffer));
    }

    static void handle(
            HandshakeHandler handler, StoryHandshakeAckPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        StoryDigest expected = StoryPack.server().digest();
        StoryDigest actual = packet.digest;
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
