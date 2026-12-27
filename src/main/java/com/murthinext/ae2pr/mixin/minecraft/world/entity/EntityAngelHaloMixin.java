package com.murthinext.ae2pr.mixin.minecraft.world.entity;

import com.murthinext.ae2pr.item.angel_halo.AngelHaloProtection;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 为穿戴天使之环的玩家在 {@link Entity} 层拦截伤害、击杀、非法移除及着火、冰冻、缺氧、爆炸与雷击反馈。
 *
 * <ul>
 *     <li>{@code isInvulnerableTo}（HEAD）：受保护玩家直接返回免疫。</li>
 *     <li>{@code hurt}（HEAD）：受保护玩家直接返回 {@code false}。</li>
 *     <li>{@code kill}（HEAD）：取消受保护玩家的实体击杀。</li>
 *     <li>{@code remove}、{@code setRemoved}（HEAD）：拦截针对受保护玩家的击杀与非法丢弃移除。</li>
 *     <li>{@code fireImmune}（RETURN）：使受保护玩家完全防火。</li>
 *     <li>{@code setSecondsOnFire}（HEAD）：阻止点燃受保护玩家。</li>
 *     <li>{@code setRemainingFireTicks}、{@code setTicksFrozen}（ModifyVariable at HEAD）：将正向着火与冰冻刻数归零。</li>
 *     <li>{@code setAirSupply}（ModifyVariable at HEAD）：保持受保护玩家氧气值不低于上限。</li>
 *     <li>{@code ignoreExplosion}（RETURN）：使受保护玩家免疫爆炸伤害与击退。</li>
 *     <li>{@code onBelowWorld}、{@code thunderHit}（HEAD）：拦截虚空下坠与雷击处理。</li>
 * </ul>
 */
@Mixin(Entity.class)
abstract class EntityAngelHaloMixin {

    @Inject(method = "isInvulnerableTo", at = @At("HEAD"), cancellable = true)
    private void ae2pr$invulnerableTo(DamageSource source, CallbackInfoReturnable<Boolean> cir) {
        if (AngelHaloProtection.isProtectedEntity(this)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void ae2pr$cancelHurt(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (AngelHaloProtection.isProtectedEntity(this)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "kill", at = @At("HEAD"), cancellable = true)
    private void ae2pr$cancelKill(CallbackInfo ci) {
        if (AngelHaloProtection.isProtectedEntity(this)) {
            ci.cancel();
        }
    }

    @Inject(method = "remove", at = @At("HEAD"), cancellable = true)
    private void ae2pr$blockRemove(Entity.RemovalReason reason, CallbackInfo ci) {
        if ((Object) this instanceof Player player && AngelHaloProtection.shouldBlockRemoval(player, reason)) {
            ci.cancel();
        }
    }

    @Inject(method = "setRemoved", at = @At("HEAD"), cancellable = true)
    private void ae2pr$blockSetRemoved(Entity.RemovalReason reason, CallbackInfo ci) {
        if ((Object) this instanceof Player player && AngelHaloProtection.shouldBlockRemoval(player, reason)) {
            ci.cancel();
        }
    }

    @Inject(method = "fireImmune", at = @At("RETURN"), cancellable = true)
    private void ae2pr$fireImmune(CallbackInfoReturnable<Boolean> cir) {
        if (AngelHaloProtection.isProtectedEntity(this)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "setSecondsOnFire", at = @At("HEAD"), cancellable = true)
    private void ae2pr$blockSetSecondsOnFire(int seconds, CallbackInfo ci) {
        if (seconds > 0 && AngelHaloProtection.isProtectedEntity(this)) {
            ci.cancel();
        }
    }

    @ModifyVariable(method = "setRemainingFireTicks", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int ae2pr$clampFireTicks(int ticks) {
        return ticks > 0 && AngelHaloProtection.isProtectedEntity(this) ? 0 : ticks;
    }

    @ModifyVariable(method = "setTicksFrozen", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int ae2pr$clampFrozenTicks(int ticks) {
        return ticks > 0 && AngelHaloProtection.isProtectedEntity(this) ? 0 : ticks;
    }

    @ModifyVariable(method = "setAirSupply", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int ae2pr$clampAirSupply(int air) {
        if ((Object) this instanceof Player player && AngelHaloProtection.isProtected(player)) {
            return Math.max(air, player.getMaxAirSupply());
        }
        return air;
    }

    @Inject(method = "ignoreExplosion", at = @At("RETURN"), cancellable = true)
    private void ae2pr$ignoreExplosion(CallbackInfoReturnable<Boolean> cir) {
        if (AngelHaloProtection.isProtectedEntity(this)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "onBelowWorld", at = @At("HEAD"), cancellable = true)
    private void ae2pr$blockBelowWorld(CallbackInfo ci) {
        if (AngelHaloProtection.isProtectedEntity(this)) {
            ci.cancel();
        }
    }

    @Inject(method = "thunderHit", at = @At("HEAD"), cancellable = true)
    private void ae2pr$blockThunderHit(ServerLevel level, LightningBolt bolt, CallbackInfo ci) {
        if (AngelHaloProtection.isProtectedEntity(this)) {
            ci.cancel();
        }
    }
}
