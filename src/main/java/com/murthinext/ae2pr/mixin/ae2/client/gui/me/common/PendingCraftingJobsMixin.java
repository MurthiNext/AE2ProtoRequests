package com.murthinext.ae2pr.mixin.ae2.client.gui.me.common;

import appeng.api.stacks.AEKey;
import appeng.client.gui.me.common.PendingCraftingJobs;
import appeng.core.sync.packets.CraftingJobStatusPacket;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import com.murthinext.ae2pr.integration.ae2.repeat_order.client.ClientRepeatOrderRounds;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// 客户端：抑制重复订单物品的 AE2 原生完成 Toast，无记录时保留原生提示
@Mixin(PendingCraftingJobs.class)
public abstract class PendingCraftingJobsMixin {

    @WrapWithCondition(
            method = "jobStatus",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/components/toasts/ToastComponent;addToast(Lnet/minecraft/client/gui/components/toasts/Toast;)V"))
    private static boolean ae2pr$allowFinishedToast(
            ToastComponent instance,
            Toast toast,
            @Local(argsOnly = true) AEKey what,
            @Local(argsOnly = true) CraftingJobStatusPacket.Status status) {
        return status != CraftingJobStatusPacket.Status.FINISHED || ClientRepeatOrderRounds.get(what) == null;
    }
}
