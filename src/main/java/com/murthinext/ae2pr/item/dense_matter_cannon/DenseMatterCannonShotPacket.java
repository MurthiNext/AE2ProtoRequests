package com.murthinext.ae2pr.item.dense_matter_cannon;

import com.murthinext.ae2pr.api.ClientHooks;
import com.murthinext.ae2pr.api.util.MathUtils;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

public final class DenseMatterCannonShotPacket {

    private final double x;
    private final double y;
    private final double z;
    private final float dx;
    private final float dy;
    private final float dz;
    private final int length;
    private final float chargeProgress;
    private final int shooterId;

    public DenseMatterCannonShotPacket(
            double x,
            double y,
            double z,
            float dx,
            float dy,
            float dz,
            int length,
            float chargeProgress,
            int shooterId) {
        float lenSq = dx * dx + dy * dy + dz * dz;
        float invLen = lenSq > 1.0E-6F ? (float) (1.0D / Math.sqrt(lenSq)) : 1.0F;
        this.x = x;
        this.y = y;
        this.z = z;
        this.dx = dx * invLen;
        this.dy = dy * invLen;
        this.dz = dz * invLen;
        this.length = MathUtils.clamp(length, 1, 64);
        this.chargeProgress = MathUtils.clamp(chargeProgress, 0.0F, 1.0F);
        this.shooterId = shooterId;
    }

    public static void encode(DenseMatterCannonShotPacket packet, FriendlyByteBuf buf) {
        buf.writeDouble(packet.x);
        buf.writeDouble(packet.y);
        buf.writeDouble(packet.z);
        buf.writeFloat(packet.dx);
        buf.writeFloat(packet.dy);
        buf.writeFloat(packet.dz);
        buf.writeVarInt(packet.length);
        buf.writeFloat(packet.chargeProgress);
        buf.writeVarInt(packet.shooterId);
    }

    public static DenseMatterCannonShotPacket decode(FriendlyByteBuf buf) {
        return new DenseMatterCannonShotPacket(
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readVarInt(),
                buf.readFloat(),
                buf.readVarInt());
    }

    public static void handle(DenseMatterCannonShotPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> ClientHooks.run(() -> () -> DenseMatterCannonClient.handleShot(packet)));
        context.setPacketHandled(true);
    }

    double x() {
        return x;
    }

    double y() {
        return y;
    }

    double z() {
        return z;
    }

    float dx() {
        return dx;
    }

    float dy() {
        return dy;
    }

    float dz() {
        return dz;
    }

    int length() {
        return length;
    }

    float chargeProgress() {
        return chargeProgress;
    }

    int shooterId() {
        return shooterId;
    }
}
