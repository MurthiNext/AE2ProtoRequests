package com.murthinext.ae2pr.third_party.merequester.network;

import java.util.Optional;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.simple.SimpleChannel;

// 外部模块：ME Requester
public final class RequesterNetwork {

    private RequesterNetwork() {}

    public static int registerPackets(SimpleChannel channel, int startId) {
        int packetId = startId;
        packetId = register(
                channel, packetId, RequesterSyncPacket.class, new RequesterSyncPacket(), NetworkDirection.PLAY_TO_CLIENT);
        packetId = register(
                channel, packetId, RequestUpdatePacket.class, new RequestUpdatePacket(), NetworkDirection.PLAY_TO_SERVER);
        packetId = register(
                channel, packetId, DragAndDropPacket.class, new DragAndDropPacket(), NetworkDirection.PLAY_TO_SERVER);
        return packetId;
    }

    private static <T> int register(
            SimpleChannel channel, int packetId, Class<T> clazz, Packet<T> packet, NetworkDirection direction) {
        channel.registerMessage(packetId, clazz, packet::encode, packet::decode, packet::handle, Optional.of(direction));
        return packetId + 1;
    }
}
