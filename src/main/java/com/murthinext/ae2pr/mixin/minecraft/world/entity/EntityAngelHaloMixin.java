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
 * 按天使之环保护等级在 {@link Entity} 层拦截伤害、击杀、非法移除及着火、冰冻、缺氧、爆炸与雷击反馈。
 *
 * <ul>
 *     <li>{@code isInvulnerableTo}、{@code hurt}（HEAD）：1 级拦截常规伤害，2 级及以上拦截全部伤害。</li>
 *     <li>{@code kill}、{@code onBelowWorld}（HEAD）：2 级及以上拦截实体击杀与虚空下坠。</li>
 *     <li>{@code remove}、{@code setRemoved}（HEAD）：4 级及以上拦截击杀与服务端非法丢弃移除。</li>
 *     <li>{@code fireImmune}、{@code ignoreExplosion}（RETURN）及 {@code setSecondsOnFire}、{@code setRemainingFireTicks}、{@code setTicksFrozen}、{@code setAirSupply}、{@code thunderHit}：1 级及以上屏蔽对应环境伤害与负面反馈。</li>
 * </ul>
 */
@Mixin(Entity.class)
abstract class EntityAngelHaloMixin {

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

    @Inject(method = "kill", at = @At("HEAD"), cancellable = true)
    private void ae2pr$cancelKill(CallbackInfo ci) {
        if (AngelHaloProtection.hasProtectionEntity(this, AngelHaloProtection.LEVEL_PIERCING)) {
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
        if (AngelHaloProtection.hasProtectionEntity(this, AngelHaloProtection.LEVEL_BASIC)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "setSecondsOnFire", at = @At("HEAD"), cancellable = true)
    private void ae2pr$blockSetSecondsOnFire(int seconds, CallbackInfo ci) {
        if (seconds > 0 && AngelHaloProtection.hasProtectionEntity(this, AngelHaloProtection.LEVEL_BASIC)) {
            ci.cancel();
        }
    }

    @ModifyVariable(method = "setRemainingFireTicks", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int ae2pr$clampFireTicks(int ticks) {
        return ticks > 0 && AngelHaloProtection.hasProtectionEntity(this, AngelHaloProtection.LEVEL_BASIC) ? 0 : ticks;
    }

    @ModifyVariable(method = "setTicksFrozen", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int ae2pr$clampFrozenTicks(int ticks) {
        return ticks > 0 && AngelHaloProtection.hasProtectionEntity(this, AngelHaloProtection.LEVEL_BASIC) ? 0 : ticks;
    }

    @ModifyVariable(method = "setAirSupply", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int ae2pr$clampAirSupply(int air) {
        if ((Object) this instanceof Player player
                && AngelHaloProtection.hasProtection(player, AngelHaloProtection.LEVEL_BASIC)) {
            return Math.max(air, player.getMaxAirSupply());
        }
        return air;
    }

    @Inject(method = "ignoreExplosion", at = @At("RETURN"), cancellable = true)
    private void ae2pr$ignoreExplosion(CallbackInfoReturnable<Boolean> cir) {
        if (AngelHaloProtection.hasProtectionEntity(this, AngelHaloProtection.LEVEL_BASIC)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "onBelowWorld", at = @At("HEAD"), cancellable = true)
    private void ae2pr$blockBelowWorld(CallbackInfo ci) {
        if (AngelHaloProtection.hasProtectionEntity(this, AngelHaloProtection.LEVEL_PIERCING)) {
            ci.cancel();
        }
    }

    @Inject(method = "thunderHit", at = @At("HEAD"), cancellable = true)
    private void ae2pr$blockThunderHit(ServerLevel level, LightningBolt bolt, CallbackInfo ci) {
        if (AngelHaloProtection.hasProtectionEntity(this, AngelHaloProtection.LEVEL_BASIC)) {
            ci.cancel();
        }
    }
}
