package com.murthinext.ae2pr.integration.ae2.repeat_order.network;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import com.murthinext.ae2pr.api.ClientHooks;
import com.murthinext.ae2pr.integration.ae2.repeat_order.client.ClientRepeatOrderRounds;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

// 服务端 -> 客户端：当前轮次通知
public class RepeatOrderRoundPacket {
    private final AEKey what;
    private final int remainingRounds;
    private final int totalRounds;

    public RepeatOrderRoundPacket(AEKey what, int remainingRounds, int totalRounds) {
        this.what = what;
        this.remainingRounds = remainingRounds;
        this.totalRounds = totalRounds;
    }

    public static void encode(RepeatOrderRoundPacket packet, FriendlyByteBuf buffer) {
        GenericStack.writeBuffer(new GenericStack(packet.what, packet.remainingRounds), buffer);
        buffer.writeVarInt(packet.totalRounds);
    }

    public static RepeatOrderRoundPacket decode(FriendlyByteBuf buffer) {
        var stack = GenericStack.readBuffer(buffer);
        var what = stack != null ? stack.what() : null;
        var remaining = stack != null ? (int) Math.min(stack.amount(), Integer.MAX_VALUE) : 0;
        var total = buffer.readVarInt();
        return new RepeatOrderRoundPacket(what, remaining, total);
    }

    public static void handle(RepeatOrderRoundPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        var context = contextSupplier.get();
        context.enqueueWork(() -> ClientHooks.run(
                () -> () -> ClientRepeatOrderRounds.update(packet.what, packet.remainingRounds, packet.totalRounds)));
        context.setPacketHandled(true);
    }
}
