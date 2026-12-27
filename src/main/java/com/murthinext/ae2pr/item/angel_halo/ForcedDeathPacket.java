package com.murthinext.ae2pr.item.angel_halo;

import com.murthinext.ae2pr.api.ClientHooks;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

record ForcedDeathPacket(int entityId) {

    static void encode(ForcedDeathPacket packet, FriendlyByteBuf buffer) {
        buffer.writeVarInt(packet.entityId);
    }

    static ForcedDeathPacket decode(FriendlyByteBuf buffer) {
        return new ForcedDeathPacket(buffer.readVarInt());
    }

    static void handle(ForcedDeathPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> ClientHooks.run(() -> () -> AngelHaloClient.markForcedDeath(packet.entityId)));
        context.setPacketHandled(true);
    }
}
