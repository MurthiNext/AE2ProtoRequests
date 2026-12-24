package com.murthinext.ae2pr.item.proto_terminal.network;

import com.murthinext.ae2pr.item.proto_terminal.story.UnlockTracker;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

/**
 * 客户端 -> 服务端：通知服务端按指定语言开始或停止跟踪终端解锁条件与服务端外部函数。
 * 具体监听集合完全由服务端从权威 {@code StoryPack} 派生，不信任客户端上传的任意条件。
 */
public final class StoryWatchPacket {

    private final boolean watching;
    private final String language;

    private StoryWatchPacket(boolean watching, String language) {
        this.watching = watching;
        this.language = language == null ? "" : language;
    }

    public static StoryWatchPacket start(String language) {
        return new StoryWatchPacket(true, language);
    }

    public static StoryWatchPacket stop() {
        return new StoryWatchPacket(false, "");
    }

    public static void encode(StoryWatchPacket packet, FriendlyByteBuf buffer) {
        buffer.writeBoolean(packet.watching);
        buffer.writeUtf(packet.language, 64);
    }

    public static StoryWatchPacket decode(FriendlyByteBuf buffer) {
        boolean watching = buffer.readBoolean();
        String language = buffer.readUtf(64);
        return new StoryWatchPacket(watching, language);
    }

    public static void handle(StoryWatchPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null) {
                return;
            }
            if (packet.watching) {
                UnlockTracker.watch(player, packet.language);
            } else {
                UnlockTracker.unwatch(player);
            }
        });
        context.setPacketHandled(true);
    }
}
