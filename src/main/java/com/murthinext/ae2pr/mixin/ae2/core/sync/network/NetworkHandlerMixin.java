package com.murthinext.ae2pr.mixin.ae2.core.sync.network;

import appeng.core.sync.BasePacket;
import appeng.core.sync.network.NetworkHandler;
import appeng.core.sync.packets.CraftingJobStatusPacket;
import com.murthinext.ae2pr.integration.ae2.repeat_order.GenericRepeatOrders;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 观察服务端发往玩家的合成状态同步包，驱动通用（非标准集群 / VCPU）重复订单的轮次推进。
 *
 * <ul>
 *     <li>{@code sendTo}（HEAD）：检测到 {@link CraftingJobStatusPacket} 时消费构造阶段捕获的参数，并安全转交 {@link GenericRepeatOrders#onJobStatus}。</li>
 * </ul>
 */
@Mixin(value = NetworkHandler.class, remap = false)
public abstract class NetworkHandlerMixin {

    @Inject(method = "sendTo", at = @At("HEAD"), remap = false)
    private void ae2pr$observeCraftingJobStatus(BasePacket message, ServerPlayer player, CallbackInfo ci) {
        if (!(message instanceof CraftingJobStatusPacket)) {
            return;
        }
        var pending = GenericRepeatOrders.pollConstruction();
        if (pending == null) {
            return;
        }
        try {
            GenericRepeatOrders.onJobStatus(
                    player, pending.jobId(), pending.what(), pending.requestedAmount(), pending.status());
        } catch (Throwable t) {
            GenericRepeatOrders.logObserverFailure(t);
        }
    }
}
