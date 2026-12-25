package com.murthinext.ae2pr.mixin.ae2.client.gui.me.common;

import appeng.client.gui.me.common.MEStorageScreen;
import appeng.client.gui.me.common.RepoSlot;
import appeng.client.gui.style.ScreenStyle;
import appeng.menu.me.common.MEStorageMenu;
import com.murthinext.ae2pr.integration.ae2.repeat_order.client.ClientRepeatOrderFailures;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 在 ME 终端界面中展示重复订单失败物品的提示标记，并在重新打开终端时清理旧标记。
 *
 * <ul>
 *     <li>{@code <init>}（TAIL）：当并非从子界面返回时，通知 {@link ClientRepeatOrderFailures} 清除已确认的失败高亮。</li>
 *     <li>{@code renderSlot}（HEAD）：在渲染 {@link RepoSlot} 前为失败的重复订单物品绘制红闪或常亮标记。</li>
 * </ul>
 */
@Mixin(MEStorageScreen.class)
public abstract class MEStorageScreenMixin {

    @Inject(method = "<init>", at = @At("TAIL"))
    private void ae2pr$onTerminalOpened(
            MEStorageMenu menu, Inventory playerInventory, Component title, ScreenStyle style, CallbackInfo ci) {
        if (!menu.isReturnedFromSubScreen()) {
            ClientRepeatOrderFailures.onTerminalOpenedFresh();
        }
    }

    // renderSlot 是原版方法重写，保留重映射
    @Inject(method = "renderSlot", at = @At("HEAD"))
    private void ae2pr$renderFailedRepeatMark(GuiGraphics guiGraphics, Slot slot, CallbackInfo ci) {
        if (!(slot instanceof RepoSlot repoSlot)) {
            return;
        }
        var entry = repoSlot.getEntry();
        if (entry == null || entry.getWhat() == null) {
            return;
        }
        ClientRepeatOrderFailures.renderMark(guiGraphics, slot.x, slot.y, entry.getWhat());
    }
}
