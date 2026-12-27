package com.murthinext.ae2pr.mixin.minecraft.server.level;

import com.murthinext.ae2pr.item.angel_halo.AngelHaloProtection;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 按天使之环保护等级在 {@link ServerPlayer} 层拦截服务端伤害与死亡，并记录强制死亡流程中 {@code die} 是否已执行完成。
 *
 * <ul>
 *     <li>{@code isInvulnerableTo}、{@code hurt}（HEAD）：1 级拦截常规伤害，2 级及以上拦截全部伤害。</li>
 *     <li>{@code die}（HEAD）：3 级及以上阻断服务端死亡结算。</li>
 *     <li>{@code die}（TAIL）：标记服务端死亡结算已完成，供 {@code /ae2pr seeyou} 兜底检查避免重复结算。</li>
 * </ul>
 */
@Mixin(ServerPlayer.class)
abstract class ServerPlayerAngelHaloMixin {

    @Inject(method = "isInvulnerableTo", at = @At("HEAD"), cancellable = true)
    private void ae2pr$invulnerableTo(DamageSource source, CallbackInfoReturnable<Boolean> cir) {
        if (AngelHaloProtection.shouldBlockDamageEntity(this, source)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void ae2pr$cancelHurt(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (AngelHaloProtection.shouldBlockDamageEntity(this, source)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "die", at = @At("HEAD"), cancellable = true)
    private void ae2pr$cancelDie(DamageSource source, CallbackInfo ci) {
        if (AngelHaloProtection.hasProtectionEntity(this, AngelHaloProtection.LEVEL_HEALTH_LOCK)) {
            ci.cancel();
        }
    }

    @Inject(method = "die", at = @At("TAIL"))
    private void ae2pr$markDeathProcessed(DamageSource source, CallbackInfo ci) {
        if ((Object) this instanceof AngelHaloProtection.State state) {
            state.ae2pr$setDeathProcessed(true);
        }
    }
}
