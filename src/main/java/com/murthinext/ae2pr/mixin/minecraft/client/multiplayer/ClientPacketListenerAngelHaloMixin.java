package com.murthinext.ae2pr.mixin.minecraft.client.multiplayer;

import com.murthinext.ae2pr.item.angel_halo.AngelHaloProtection;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ClientboundPlayerCombatKillPacket;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 在天使之环 4 级及以上保护生效时，拦截针对本地玩家的非授权死亡界面数据包。
 *
 * <ul>
 *     <li>{@code handlePlayerCombatKill}（主线程 {@code ClientLevel#getEntity} 调用前）：当本地玩家处于 4 级及以上保护且未处于强制死亡状态时取消死亡界面弹出。</li>
 * </ul>
 */
@Mixin(ClientPacketListener.class)
abstract class ClientPacketListenerAngelHaloMixin {

    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(
            method = "handlePlayerCombatKill",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/multiplayer/ClientLevel;getEntity(I)Lnet/minecraft/world/entity/Entity;"),
            cancellable = true)
    private void ae2pr$blockProtectedCombatKill(ClientboundPlayerCombatKillPacket packet, CallbackInfo ci) {
        LocalPlayer player = this.minecraft.player;
        if (player != null
                && packet.getPlayerId() == player.getId()
                && AngelHaloProtection.hasProtection(player, AngelHaloProtection.LEVEL_ENTITY_STATE)) {
            ci.cancel();
        }
    }
}
