package com.murthinext.ae2pr.item.proto_terminal.story.network;

import com.murthinext.ae2pr.core.network.ModNetwork;
import com.murthinext.ae2pr.item.proto_terminal.story.model.Progress;
import com.murthinext.ae2pr.item.proto_terminal.story.model.StoryDigest;
import com.murthinext.ae2pr.item.proto_terminal.story.runtime.StoryFunctionCall;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.HandshakeHandler;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

// 剧情网络层统一出口：集中注册并封装全部剧情数据包的收发
public final class StoryNetwork {

    private StoryNetwork() {}

    public static int registerPackets(SimpleChannel channel, int startId) {
        int id = startId;
        channel.registerMessage(
                id++,
                StoryRequestPacket.class,
                StoryRequestPacket::encode,
                StoryRequestPacket::decode,
                StoryRequestPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        channel.registerMessage(
                id++,
                StoryUpdatePacket.class,
                StoryUpdatePacket::encode,
                StoryUpdatePacket::decode,
                StoryUpdatePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        channel.registerMessage(
                id++,
                StoryWatchPacket.class,
                StoryWatchPacket::encode,
                StoryWatchPacket::decode,
                StoryWatchPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        channel.registerMessage(
                id++,
                StorySyncPacket.class,
                StorySyncPacket::encode,
                StorySyncPacket::decode,
                StorySyncPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        channel.registerMessage(
                id++,
                StoryUnlockPacket.class,
                StoryUnlockPacket::encode,
                StoryUnlockPacket::decode,
                StoryUnlockPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        channel.messageBuilder(StoryHandshakePacket.class, id++, NetworkDirection.LOGIN_TO_CLIENT)
                .loginIndex(StoryHandshakePacket::getLoginIndex, StoryHandshakePacket::setLoginIndex)
                .encoder(StoryHandshakePacket::encode)
                .decoder(StoryHandshakePacket::decode)
                .consumerNetworkThread(StoryHandshakePacket::handle)
                .buildLoginPacketList(StoryHandshakePacket::buildLoginPacketList)
                .add();
        channel.messageBuilder(StoryHandshakeAckPacket.class, id++, NetworkDirection.LOGIN_TO_SERVER)
                .loginIndex(StoryHandshakeAckPacket::getLoginIndex, StoryHandshakeAckPacket::setLoginIndex)
                .encoder(StoryHandshakeAckPacket::encode)
                .decoder(StoryHandshakeAckPacket::decode)
                .consumerNetworkThread(HandshakeHandler.indexFirst(StoryHandshakeAckPacket::handle))
                .add();
        channel.registerMessage(
                id++,
                StoryDigestCheckPacket.class,
                StoryDigestCheckPacket::encode,
                StoryDigestCheckPacket::decode,
                StoryDigestCheckPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        channel.registerMessage(
                id++,
                StoryRuntimeSyncPacket.class,
                StoryRuntimeSyncPacket::encode,
                StoryRuntimeSyncPacket::decode,
                StoryRuntimeSyncPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        channel.registerMessage(
                id++,
                StoryFunctionQueryPacket.class,
                StoryFunctionQueryPacket::encode,
                StoryFunctionQueryPacket::decode,
                StoryFunctionQueryPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        return id;
    }

    public static void sendProgressSync(ServerPlayer player, Progress progress) {
        ModNetwork.sendToPlayer(player, new StorySyncPacket(progress));
    }

    public static void sendNodeLocks(
            ServerPlayer player, Collection<String> revealedNodes, Collection<String> unlockedNodes) {
        ModNetwork.sendToPlayer(player, new StoryUnlockPacket(revealedNodes, unlockedNodes));
    }

    public static void sendRuntimeValues(ServerPlayer player, boolean incremental, Map<String, Object> values) {
        ModNetwork.sendToPlayer(player, new StoryRuntimeSyncPacket(incremental, values));
    }

    public static void broadcastDigest(StoryDigest digest) {
        ModNetwork.CHANNEL.send(PacketDistributor.ALL.noArg(), new StoryDigestCheckPacket(digest));
    }

    public static void sendProgressRequest() {
        ModNetwork.sendToServer(StoryRequestPacket.INSTANCE);
    }

    public static void sendProgressUpdate(byte[] snapshot) {
        ModNetwork.sendToServer(new StoryUpdatePacket(snapshot));
    }

    public static void sendStartWatch(String language) {
        ModNetwork.sendToServer(StoryWatchPacket.start(language));
    }

    public static void sendStopWatch() {
        ModNetwork.sendToServer(StoryWatchPacket.stop());
    }

    public static void sendFunctionQuery(StoryFunctionCall call) {
        ModNetwork.sendToServer(new StoryFunctionQueryPacket(call));
    }
}
