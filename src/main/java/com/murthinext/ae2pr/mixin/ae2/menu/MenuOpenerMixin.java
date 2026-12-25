package com.murthinext.ae2pr.mixin.ae2.menu;

import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocator;
import appeng.menu.me.crafting.CraftAmountMenu;
import appeng.menu.me.crafting.CraftConfirmMenu;
import com.murthinext.ae2pr.integration.ae2.repeat_order.RepeatRoundsHolder;
import com.murthinext.ae2pr.integration.ae2.repeat_order.ServerRepeatRegistry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 在打开合成确认菜单前统一登记重复下单轮数，兼容 AE2 原生路径与第三方（如 GTLCore）下单路径。
 *
 * <ul>
 *     <li>{@code open}（HEAD）：服务端打开 {@link CraftConfirmMenu} 时清理旧恢复记录；若当前菜单为 {@link CraftAmountMenu} 则把大于 1 的轮数写入 {@link ServerRepeatRegistry}，否则清理残留记录。</li>
 * </ul>
 */
@Mixin(value = MenuOpener.class, remap = false)
public abstract class MenuOpenerMixin {

    @Inject(
            method =
                    "open(Lnet/minecraft/world/inventory/MenuType;Lnet/minecraft/world/entity/player/Player;Lappeng/menu/locator/MenuLocator;Z)Z",
            at = @At("HEAD"),
            remap = false)
    private static void ae2pr$captureRepeatRounds(
            MenuType<?> type,
            Player player,
            MenuLocator locator,
            boolean fromSubMenu,
            CallbackInfoReturnable<Boolean> cir) {
        if (type != CraftConfirmMenu.TYPE || !(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        var playerId = serverPlayer.getUUID();
        ServerRepeatRegistry.clearRestore(playerId);
        // 仅从数量选择界面进入确认界面时登记，避免误用残留轮数
        if (player.containerMenu instanceof CraftAmountMenu
                && player.containerMenu instanceof RepeatRoundsHolder holder) {
            var rounds = Math.max(1, holder.ae2pr$getRepeatRounds());
            if (rounds > 1) {
                ServerRepeatRegistry.put(playerId, rounds);
            } else {
                ServerRepeatRegistry.clear(playerId);
            }
        } else {
            ServerRepeatRegistry.clear(playerId);
        }
    }
}
