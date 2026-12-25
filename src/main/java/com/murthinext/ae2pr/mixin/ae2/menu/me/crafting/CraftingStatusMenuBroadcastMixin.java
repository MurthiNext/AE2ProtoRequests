package com.murthinext.ae2pr.mixin.ae2.menu.me.crafting;

import appeng.me.cluster.implementations.CraftingCPUCluster;
import appeng.menu.me.crafting.CraftingStatusMenu;
import com.murthinext.ae2pr.core.network.ModNetwork;
import com.murthinext.ae2pr.integration.ae2.repeat_order.CpuRoundInfo;
import com.murthinext.ae2pr.integration.ae2.repeat_order.GenericRepeatOrders;
import com.murthinext.ae2pr.integration.ae2.repeat_order.RepeatOrderHost;
import com.murthinext.ae2pr.integration.ae2.repeat_order.network.RepeatOrderStatusPacket;
import com.murthinext.ae2pr.mixin.ae2.accessor.CraftingStatusMenuAccessor;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 在合成状态菜单向玩家广播变更时同步各 CPU 正在执行的重复订单轮次。
 *
 * <ul>
 *     <li>{@code broadcastChanges}（RETURN）：遍历菜单当前的 CPU 集合，收集标准集群（{@link RepeatOrderHost}）与通用重复订单（{@link GenericRepeatOrders}）的轮次信息，变化时发送 {@link RepeatOrderStatusPacket}。</li>
 * </ul>
 */
@Mixin(CraftingStatusMenu.class)
public abstract class CraftingStatusMenuBroadcastMixin {

    @Unique
    private List<CpuRoundInfo> ae2pr$lastSentRounds;

    // broadcastChanges 是原版菜单方法重写，必须保留重映射
    @Inject(method = "broadcastChanges", at = @At("RETURN"))
    private void ae2pr$sendRepeatRounds(CallbackInfo ci) {
        var menu = (CraftingStatusMenu) (Object) this;
        if (!(menu.getPlayer() instanceof ServerPlayer serverPlayer)) {
            return;
        }

        var accessor = (CraftingStatusMenuAccessor) this;
        List<CpuRoundInfo> rounds = new ArrayList<>();
        for (var cpu : accessor.ae2pr$getLastCpuSet()) {
            Integer round = null;
            Integer total = null;
            if (cpu instanceof CraftingCPUCluster cluster) {
                var context = ((RepeatOrderHost) cluster.craftingLogic).ae2pr$getContext();
                if (context != null) {
                    round = context.currentRound();
                    total = context.totalRounds;
                }
            } else {
                // 通用（VCPU）订单按 CPU 实例查询轮次
                var info = GenericRepeatOrders.getRoundInfo(cpu);
                if (info != null) {
                    round = info.round();
                    total = info.total();
                }
            }
            if (total != null) {
                rounds.add(new CpuRoundInfo(accessor.ae2pr$getOrAssignCpuSerial(cpu), round, total));
            }
        }

        if (rounds.equals(this.ae2pr$lastSentRounds)) {
            return;
        }
        this.ae2pr$lastSentRounds = rounds;
        ModNetwork.sendToPlayer(serverPlayer, new RepeatOrderStatusPacket(menu.containerId, rounds));
    }
}
