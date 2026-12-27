package com.murthinext.ae2pr.mixin.minecraft.client.player;

import com.murthinext.ae2pr.item.angel_halo.AngelHaloProtection;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 按天使之环保护等级屏蔽本地玩家客户端直接扣血与血量同步触发的受击红闪反馈。
 *
 * <ul>
 *     <li>{@code actuallyHurt}（HEAD）：2 级及以上取消受保护本地玩家的客户端扣血。</li>
 *     <li>{@code hurtTo}（HEAD）：3 级及以上安全更新血量且不触发受击抖动与红闪计时。</li>
 * </ul>
 */
@Mixin(LocalPlayer.class)
abstract class LocalPlayerAngelHaloMixin {

    @Shadow
    private boolean flashOnSetHealth;

    @Inject(method = "actuallyHurt", at = @At("HEAD"), cancellable = true)
    private void ae2pr$cancelActuallyHurt(DamageSource source, float amount, CallbackInfo ci) {
        if (AngelHaloProtection.hasProtectionEntity(this, AngelHaloProtection.LEVEL_PIERCING)) {
            ci.cancel();
        }
    }

    @Inject(method = "hurtTo", at = @At("HEAD"), cancellable = true)
    private void ae2pr$suppressHurtToFlash(float health, CallbackInfo ci) {
        LocalPlayer self = (LocalPlayer) (Object) this;
        if (AngelHaloProtection.hasProtection(self, AngelHaloProtection.LEVEL_HEALTH_LOCK)) {
            self.setHealth(AngelHaloProtection.sanitizeHealth(self, health));
            this.flashOnSetHealth = true;
            ci.cancel();
        }
    }
}
