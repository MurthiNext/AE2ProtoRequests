package com.murthinext.ae2pr.machine.naming_factory;

import com.murthinext.ae2pr.api.wrench.WrenchTags;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent;
import org.jetbrains.annotations.Nullable;

// 客户端 -> 服务端：写入名称压印工厂的自定义名称
record RenamePacket(BlockPos pos, String name) {

    private static final int MAX_NAME_LENGTH = 64;

    static void encode(RenamePacket packet, FriendlyByteBuf buffer) {
        buffer.writeBlockPos(packet.pos);
        buffer.writeUtf(packet.name, MAX_NAME_LENGTH);
    }

    static RenamePacket decode(FriendlyByteBuf buffer) {
        return new RenamePacket(buffer.readBlockPos(), buffer.readUtf(MAX_NAME_LENGTH));
    }

    static void handle(RenamePacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        var context = contextSupplier.get();
        context.enqueueWork(() -> apply(packet, context.getSender()));
        context.setPacketHandled(true);
    }

    private static void apply(RenamePacket packet, @Nullable ServerPlayer player) {
        if (player == null || !holdsKnife(player)) {
            return;
        }
        if (player.distanceToSqr(Vec3.atCenterOf(packet.pos)) > 64.0) {
            return;
        }
        if (player.level().getBlockEntity(packet.pos) instanceof Controller factory) {
            factory.setName(packet.name);
            factory.setChanged();
            factory.markForUpdate();
        }
    }

    private static boolean holdsKnife(ServerPlayer player) {
        return player.getItemInHand(InteractionHand.MAIN_HAND).is(WrenchTags.KNIFE)
                || player.getItemInHand(InteractionHand.OFF_HAND).is(WrenchTags.KNIFE);
    }
}
