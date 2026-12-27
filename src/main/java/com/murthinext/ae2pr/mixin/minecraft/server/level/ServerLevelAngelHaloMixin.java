package com.murthinext.ae2pr.mixin.minecraft.server.level;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.murthinext.ae2pr.item.angel_halo.AngelHaloProtection;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;

/**
 * 放行服务端经由 {@link ServerLevel#removePlayerImmediately} 执行的正常玩家移除（重生、登出、跨维等）。
 *
 * <ul>
 *     <li>{@code removePlayerImmediately}（WrapMethod）：在调用前后维护合法移除上下文，使天使之环仅拦截非法的直接丢弃与击杀移除。</li>
 * </ul>
 */
@Mixin(ServerLevel.class)
abstract class ServerLevelAngelHaloMixin {

    @WrapMethod(method = "removePlayerImmediately")
    private void ae2pr$allowLegitimatePlayerRemoval(
            ServerPlayer player, Entity.RemovalReason reason, Operation<Void> original) {
        AngelHaloProtection.beginLegitimateRemoval(player);
        try {
            original.call(player, reason);
        } finally {
            AngelHaloProtection.endLegitimateRemoval(player);
        }
    }
}
