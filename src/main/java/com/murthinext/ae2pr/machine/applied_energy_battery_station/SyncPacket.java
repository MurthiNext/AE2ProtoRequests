package com.murthinext.ae2pr.machine.applied_energy_battery_station;

import com.murthinext.ae2pr.api.ClientHooks;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

record SyncPacket(
        int containerId,
        double storedPower,
        double maxPower,
        int cellCount,
        int layers,
        double[] inputPeaks,
        double[] outputPeaks) {

    static void encode(SyncPacket packet, FriendlyByteBuf buffer) {
        buffer.writeVarInt(packet.containerId);
        buffer.writeDouble(packet.storedPower);
        buffer.writeDouble(packet.maxPower);
        buffer.writeVarInt(packet.cellCount);
        buffer.writeVarInt(packet.layers);
        for (int i = 0; i < Controller.HISTORY_SECONDS; i++) {
            buffer.writeDouble(i < packet.inputPeaks.length ? packet.inputPeaks[i] : 0.0);
        }
        for (int i = 0; i < Controller.HISTORY_SECONDS; i++) {
            buffer.writeDouble(i < packet.outputPeaks.length ? packet.outputPeaks[i] : 0.0);
        }
    }

    static SyncPacket decode(FriendlyByteBuf buffer) {
        int containerId = buffer.readVarInt();
        double storedPower = buffer.readDouble();
        double maxPower = buffer.readDouble();
        int cellCount = buffer.readVarInt();
        int layers = buffer.readVarInt();
        double[] inputPeaks = new double[Controller.HISTORY_SECONDS];
        double[] outputPeaks = new double[Controller.HISTORY_SECONDS];
        for (int i = 0; i < Controller.HISTORY_SECONDS; i++) {
            inputPeaks[i] = buffer.readDouble();
        }
        for (int i = 0; i < Controller.HISTORY_SECONDS; i++) {
            outputPeaks[i] = buffer.readDouble();
        }
        return new SyncPacket(containerId, storedPower, maxPower, cellCount, layers, inputPeaks, outputPeaks);
    }

    static void handle(SyncPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> ClientHooks.run(() -> () -> {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player != null
                    && player.containerMenu.containerId == packet.containerId()
                    && player.containerMenu instanceof Menu menu) {
                menu.applySync(packet);
            }
        }));
        context.setPacketHandled(true);
    }
}
