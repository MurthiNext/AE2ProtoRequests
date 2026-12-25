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

/**
 * 在客户端抑制重复订单执行期间触发的 AE2 原生合成完成 Toast，避免每轮结束重复弹窗。
 *
 * <ul>
 *     <li>{@code jobStatus}（WrapWithCondition on {@code ToastComponent#addToast}）：当状态为 {@code FINISHED} 且客户端存在该物品的重复订单记录时跳过原生 Toast。</li>
 * </ul>
 */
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
