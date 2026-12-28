package com.murthinext.ae2pr.third_party.merequester.platform;

import com.murthinext.ae2pr.core.config.ServerConfig;
import com.murthinext.ae2pr.core.network.ModNetwork;
import com.murthinext.ae2pr.third_party.merequester.network.DragAndDropPacket;
import com.murthinext.ae2pr.third_party.merequester.network.RequestUpdatePacket;
import com.murthinext.ae2pr.third_party.merequester.network.RequesterSyncPacket;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class RequesterPlatform {

    private RequesterPlatform() {}

    // 单个请求器可标记的物品数量上限（可配置）
    public static int getRequestLimit() {
        return ServerConfig.REDSTONE_REQUESTER_SLOTS.get();
    }

    public static double getIdleEnergy() {
        return ServerConfig.REDSTONE_REQUESTER_IDLE_ENERGY.get();
    }

    public static boolean requireChannel() {
        return ServerConfig.REDSTONE_REQUESTER_REQUIRE_CHANNEL.get();
    }

    public static void sendRequestState(long requesterId, int requestIndex, boolean state) {
        ModNetwork.sendToServer(new RequestUpdatePacket(requesterId, requestIndex, state));
    }

    public static void sendRequestAmount(long requesterId, int requestIndex, long amount) {
        ModNetwork.sendToServer(new RequestUpdatePacket(requesterId, requestIndex, amount));
    }

    public static void sendDragAndDrop(long requesterId, int requestIndex, ItemStack item) {
        ModNetwork.sendToServer(new DragAndDropPacket(requesterId, requestIndex, item));
    }

    public static void sendClearData(Player player) {
        if (player instanceof ServerPlayer serverPlayer) {
            ModNetwork.sendToPlayer(serverPlayer, RequesterSyncPacket.clearData());
        }
    }

    public static void sendInventoryData(Player player, long requesterId, CompoundTag data) {
        if (player instanceof ServerPlayer serverPlayer) {
            ModNetwork.sendToPlayer(serverPlayer, RequesterSyncPacket.inventory(requesterId, data));
        }
    }
}
