package com.murthinext.ae2pr.item.proto_terminal.network;

import com.murthinext.ae2pr.api.ClientHooks;
import com.murthinext.ae2pr.item.proto_terminal.story.ProgressCache;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

// 服务端 -> 客户端：本玩家当前已锁存可见与已解锁的剧情节点集合
public class StoryUnlockPacket {

    private static final int MAX_NODES = 128;
    private static final int MAX_NODE_ID_LENGTH = 256;

    private final Set<String> revealedNodes;
    private final Set<String> unlockedNodes;

    public StoryUnlockPacket(Collection<String> revealedNodes, Collection<String> unlockedNodes) {
        this.revealedNodes = new LinkedHashSet<>(revealedNodes);
        this.unlockedNodes = new LinkedHashSet<>(unlockedNodes);
    }

    public static void encode(StoryUnlockPacket packet, FriendlyByteBuf buffer) {
        writeSet(buffer, packet.revealedNodes);
        writeSet(buffer, packet.unlockedNodes);
    }

    public static StoryUnlockPacket decode(FriendlyByteBuf buffer) {
        Set<String> revealed = readSet(buffer);
        Set<String> unlocked = readSet(buffer);
        return new StoryUnlockPacket(revealed, unlocked);
    }

    private static void writeSet(FriendlyByteBuf buffer, Set<String> nodes) {
        int count = Math.min(nodes.size(), MAX_NODES);
        buffer.writeVarInt(count);
        int written = 0;
        for (String nodeId : nodes) {
            if (written++ >= count) {
                break;
            }
            buffer.writeUtf(nodeId, MAX_NODE_ID_LENGTH);
        }
    }

    private static Set<String> readSet(FriendlyByteBuf buffer) {
        int count = Math.min(Math.max(buffer.readVarInt(), 0), MAX_NODES);
        Set<String> nodes = new LinkedHashSet<>(count);
        for (int i = 0; i < count; i++) {
            nodes.add(buffer.readUtf(MAX_NODE_ID_LENGTH));
        }
        return nodes;
    }

    public static void handle(StoryUnlockPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> ClientHooks.run(
                () -> () -> ProgressCache.applyNodeLocks(packet.revealedNodes, packet.unlockedNodes)));
        context.setPacketHandled(true);
    }
}
