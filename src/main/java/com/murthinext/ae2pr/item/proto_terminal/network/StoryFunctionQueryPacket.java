package com.murthinext.ae2pr.item.proto_terminal.network;

import com.murthinext.ae2pr.item.proto_terminal.story.UnlockTracker;
import com.murthinext.ae2pr.item.proto_terminal.story.runtime.StoryFunctionCall;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

// 客户端 -> 服务端：按需请求动态参数的服务端外部函数求值
public final class StoryFunctionQueryPacket {

    private final StoryFunctionCall call;

    public StoryFunctionQueryPacket(StoryFunctionCall call) {
        this.call = call;
    }

    public static void encode(StoryFunctionQueryPacket packet, FriendlyByteBuf buffer) {
        packet.call.write(buffer);
    }

    public static StoryFunctionQueryPacket decode(FriendlyByteBuf buffer) {
        return new StoryFunctionQueryPacket(StoryFunctionCall.read(buffer));
    }

    public static void handle(StoryFunctionQueryPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player != null) {
                UnlockTracker.queryDynamicFunction(player, packet.call);
            }
        });
        context.setPacketHandled(true);
    }
}
