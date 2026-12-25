package com.murthinext.ae2pr.mixin.ae2.core.sync.packets;

import appeng.api.stacks.AEKey;
import appeng.core.sync.packets.CraftingJobStatusPacket;
import com.murthinext.ae2pr.integration.ae2.repeat_order.GenericRepeatOrders;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 捕获服务端构造 {@link CraftingJobStatusPacket} 时的参数，配合 {@code NetworkHandlerMixin} 供通用重复订单识别任务状态。
 *
 * <ul>
 *     <li>{@code <init>}（TAIL）：将 {@code jobId}、{@code what}、{@code requestedAmount} 与 {@code status} 记录到 {@link GenericRepeatOrders#observeConstruction}。</li>
 * </ul>
 */
@Mixin(value = CraftingJobStatusPacket.class, remap = false)
public abstract class CraftingJobStatusPacketMixin {

    @Inject(
            method =
                    "<init>(Ljava/util/UUID;Lappeng/api/stacks/AEKey;JJLappeng/core/sync/packets/CraftingJobStatusPacket$Status;)V",
            at = @At("TAIL"),
            remap = false)
    private void ae2pr$captureStatus(
            UUID jobId,
            AEKey what,
            long requestedAmount,
            long remainingAmount,
            CraftingJobStatusPacket.Status status,
            CallbackInfo ci) {
        GenericRepeatOrders.observeConstruction(jobId, what, requestedAmount, status);
    }
}
