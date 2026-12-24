package com.murthinext.ae2pr.integration.ae2.item_feat.matter_cannon;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

public final class MatterCannonShotPacket {

    private final double x;
    private final double y;
    private final double z;
    private final float dx;
    private final float dy;
    private final float dz;
    private final int length;
    private final int shooterId;
    private final boolean mainHand;

    public MatterCannonShotPacket(
            double x, double y, double z, float dx, float dy, float dz, int length, int shooterId, boolean mainHand) {
        float lenSq = dx * dx + dy * dy + dz * dz;
        float invLen = lenSq > 1.0E-6F ? (float) (1.0D / Math.sqrt(lenSq)) : 1.0F;
        this.x = x;
        this.y = y;
        this.z = z;
        this.dx = dx * invLen;
        this.dy = dy * invLen;
        this.dz = dz * invLen;
        this.length = Math.max(1, Math.min(64, length));
        this.shooterId = shooterId;
        this.mainHand = mainHand;
    }

    public static void encode(MatterCannonShotPacket packet, FriendlyByteBuf buf) {
        buf.writeDouble(packet.x);
        buf.writeDouble(packet.y);
        buf.writeDouble(packet.z);
        buf.writeFloat(packet.dx);
        buf.writeFloat(packet.dy);
        buf.writeFloat(packet.dz);
        buf.writeVarInt(packet.length);
        buf.writeVarInt(packet.shooterId);
        buf.writeBoolean(packet.mainHand);
    }

    public static MatterCannonShotPacket decode(FriendlyByteBuf buf) {
        return new MatterCannonShotPacket(
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readBoolean());
    }

    public static void handle(MatterCannonShotPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> BetterMatterCannonClient.handleShot(packet)));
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

    int shooterId() {
        return shooterId;
    }

    boolean mainHand() {
        return mainHand;
    }
}
