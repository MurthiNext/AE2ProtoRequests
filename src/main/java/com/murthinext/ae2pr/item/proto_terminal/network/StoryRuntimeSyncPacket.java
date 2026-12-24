package com.murthinext.ae2pr.item.proto_terminal.network;

import com.murthinext.ae2pr.api.ClientHooks;
import com.murthinext.ae2pr.item.proto_terminal.story.ProgressCache;
import com.murthinext.ae2pr.item.proto_terminal.story.runtime.StoryFunctionCall;
import com.murthinext.ae2pr.item.proto_terminal.story.runtime.StoryValue;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

// 服务端 -> 客户端：推送剧情外部函数的服务端求值结果快照
public final class StoryRuntimeSyncPacket {

    private static final int MAX_ENTRIES = 256;

    private final boolean incremental;
    private final Map<String, Object> values;

    public StoryRuntimeSyncPacket(boolean incremental, Map<String, Object> values) {
        this.incremental = incremental;
        this.values = new LinkedHashMap<>(values);
    }

    public static void encode(StoryRuntimeSyncPacket packet, FriendlyByteBuf buffer) {
        buffer.writeBoolean(packet.incremental);
        int count = Math.min(packet.values.size(), MAX_ENTRIES);
        buffer.writeVarInt(count);
        int written = 0;
        for (Map.Entry<String, Object> entry : packet.values.entrySet()) {
            if (written++ >= count) {
                break;
            }
            buffer.writeUtf(entry.getKey(), StoryFunctionCall.MAX_KEY_LENGTH);
            StoryValue.write(buffer, entry.getValue());
        }
    }

    public static StoryRuntimeSyncPacket decode(FriendlyByteBuf buffer) {
        boolean incremental = buffer.readBoolean();
        int count = Math.min(Math.max(buffer.readVarInt(), 0), MAX_ENTRIES);
        Map<String, Object> values = new LinkedHashMap<>(count);
        for (int i = 0; i < count; i++) {
            String key = buffer.readUtf(StoryFunctionCall.MAX_KEY_LENGTH);
            Object value = StoryValue.read(buffer);
            values.put(key, value);
        }
        return new StoryRuntimeSyncPacket(incremental, values);
    }

    public static void handle(StoryRuntimeSyncPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(
                () -> ClientHooks.run(() -> () -> ProgressCache.applyRuntimeValues(packet.incremental, packet.values)));
        context.setPacketHandled(true);
    }
}
