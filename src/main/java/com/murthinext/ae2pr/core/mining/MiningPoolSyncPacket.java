package com.murthinext.ae2pr.core.mining;

import com.murthinext.ae2pr.api.ClientHooks;
import com.murthinext.ae2pr.api.mining.MiningPoolSnapshot;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

public record MiningPoolSyncPacket(MiningPoolSnapshot snapshot) {

    public static void encode(MiningPoolSyncPacket packet, FriendlyByteBuf buffer) {
        packet.snapshot().writeToStream(buffer);
    }

    public static MiningPoolSyncPacket decode(FriendlyByteBuf buffer) {
        return new MiningPoolSyncPacket(MiningPoolSnapshot.readFromStream(buffer));
    }

    public static void handle(MiningPoolSyncPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(
                () -> ClientHooks.run(() -> () -> MiningPoolManager.applyClientSnapshot(packet.snapshot())));
        context.setPacketHandled(true);
    }
}
