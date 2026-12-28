package com.murthinext.ae2pr.mixin.minecraft.advancements;

import com.murthinext.ae2pr.item.proto_terminal.ProtoTerminal;
import net.minecraft.advancements.critereon.InventoryChangeTrigger;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 复用原版背包槽位变更检测钩子，通知剧情持久跟踪器进行 O(1) 过滤与标脏。
 *
 * <ul>
 *     <li>{@code trigger(ServerPlayer, Inventory, ItemStack)}（HEAD）：转发变更槽位物品给 {@link ProtoTerminal#onInventorySlotChanged}。</li>
 * </ul>
 */
@Mixin(InventoryChangeTrigger.class)
public abstract class InventoryChangeTriggerMixin {

    @Inject(
            method =
                    "trigger(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/item/ItemStack;)V",
            at = @At("HEAD"))
    private void ae2pr$onInventoryChanged(ServerPlayer player, Inventory inventory, ItemStack stack, CallbackInfo ci) {
        ProtoTerminal.onInventorySlotChanged(player, stack);
    }
}
