package com.murthinext.ae2pr.mixin.minecraft.world.entity;

import com.murthinext.ae2pr.item.angel_halo.AngelHaloProtection;
import com.murthinext.ae2pr.mixin.minecraft.accessor.LivingEntityAccessor;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 按天使之环保护等级在 {@link LivingEntity} 层拦截伤害、击杀、死亡、异常治疗、直接改血与受击表现。
 *
 * <ul>
 *     <li>{@code hurt}、{@code handleDamageEvent}（HEAD）：1 级拦截常规伤害与受击事件，2 级及以上拦截全部伤害。</li>
 *     <li>{@code knockback}（HEAD）、{@code canFreeze}（RETURN）：1 级及以上屏蔽击退与细雪冰冻。</li>
 *     <li>{@code kill}、{@code actuallyHurt}、{@code heal}、{@code onBelowWorld}、{@code animateHurt}（HEAD）：2 级及以上拦截指令击杀、直接扣血、异常治疗、虚空下坠与受击动画。</li>
 *     <li>{@code die}、{@code tickDeath}、{@code handleEntityEvent}（HEAD）及 {@code setHealth}（ModifyVariable at HEAD）：3 级及以上拦截死亡流程并锁定生命值只增不减。</li>
 *     <li>{@code isDeadOrDying}、{@code isAlive}、{@code getMaxHealth}（RETURN）：4 级及以上强制存活判定并保护最大生命值下限。</li>
 *     <li>{@code getHealth}（RETURN）：5 级及以上在读取时检测并自愈反射篡改的生命值。</li>
 * </ul>
 */
@Mixin(LivingEntity.class)
abstract class LivingEntityAngelHaloMixin {

    @Shadow
    public int deathTime;

    @Shadow
    protected boolean dead;

    @Inject(method = "kill", at = @At("HEAD"), cancellable = true)
    private void ae2pr$cancelKill(CallbackInfo ci) {
        if (AngelHaloProtection.hasProtectionEntity(this, AngelHaloProtection.LEVEL_PIERCING)) {
            ci.cancel();
        }
    }

    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void ae2pr$cancelHurt(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (AngelHaloProtection.shouldBlockDamageEntity(this, source)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "actuallyHurt", at = @At("HEAD"), cancellable = true)
    private void ae2pr$cancelActuallyHurt(DamageSource source, float amount, CallbackInfo ci) {
        if (AngelHaloProtection.hasProtectionEntity(this, AngelHaloProtection.LEVEL_PIERCING)) {
            ci.cancel();
        }
    }

    @Inject(method = "die", at = @At("HEAD"), cancellable = true)
    private void ae2pr$cancelDie(DamageSource source, CallbackInfo ci) {
        if (AngelHaloProtection.hasProtectionEntity(this, AngelHaloProtection.LEVEL_HEALTH_LOCK)) {
            ci.cancel();
        }
    }

    @Inject(method = "tickDeath", at = @At("HEAD"), cancellable = true)
    private void ae2pr$cancelTickDeath(CallbackInfo ci) {
        if (AngelHaloProtection.hasProtectionEntity(this, AngelHaloProtection.LEVEL_HEALTH_LOCK)) {
            this.deathTime = 0;
            this.dead = false;
            ci.cancel();
        }
    }

    @Inject(method = "isDeadOrDying", at = @At("RETURN"), cancellable = true)
    private void ae2pr$neverDeadOrDying(CallbackInfoReturnable<Boolean> cir) {
        if (AngelHaloProtection.hasProtectionEntity(this, AngelHaloProtection.LEVEL_ENTITY_STATE)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "isAlive", at = @At("RETURN"), cancellable = true)
    private void ae2pr$alwaysAlive(CallbackInfoReturnable<Boolean> cir) {
        if (AngelHaloProtection.hasProtectionEntity(this, AngelHaloProtection.LEVEL_ENTITY_STATE)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "heal", at = @At("HEAD"), cancellable = true)
    private void ae2pr$blockInvalidHeal(float amount, CallbackInfo ci) {
        if (AngelHaloProtection.hasProtectionEntity(this, AngelHaloProtection.LEVEL_PIERCING)
                && AngelHaloProtection.shouldBlockHeal(amount)) {
            ci.cancel();
        }
    }

    @ModifyVariable(method = "setHealth", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private float ae2pr$sanitizeHealth(float health) {
        if ((Object) this instanceof Player player
                && AngelHaloProtection.hasProtection(player, AngelHaloProtection.LEVEL_HEALTH_LOCK)) {
            return AngelHaloProtection.sanitizeHealth(player, health);
        }
        return health;
    }

    @Inject(method = "getHealth", at = @At("RETURN"), cancellable = true)
    private void ae2pr$guardReadHealth(CallbackInfoReturnable<Float> cir) {
        if ((Object) this instanceof Player player
                && AngelHaloProtection.hasProtection(player, AngelHaloProtection.LEVEL_DEEP_DATA)) {
            float raw = cir.getReturnValueF();
            float safe = AngelHaloProtection.guardReadHealth(player, raw);
            if (Float.isNaN(raw) || safe != raw) {
                player.getEntityData().set(LivingEntityAccessor.ae2pr$getDataHealthId(), safe);
                cir.setReturnValue(safe);
            }
        }
    }

    @Inject(method = "getMaxHealth", at = @At("RETURN"), cancellable = true)
    private void ae2pr$guardMaxHealth(CallbackInfoReturnable<Float> cir) {
        if ((Object) this instanceof Player player
                && AngelHaloProtection.hasProtection(player, AngelHaloProtection.LEVEL_ENTITY_STATE)) {
            float raw = cir.getReturnValueF();
            float safe = AngelHaloProtection.guardMaxHealth(player, raw);
            if (Float.isNaN(raw) || safe != raw) {
                cir.setReturnValue(safe);
            }
        }
    }

    @Inject(method = "knockback", at = @At("HEAD"), cancellable = true)
    private void ae2pr$cancelKnockback(double strength, double x, double z, CallbackInfo ci) {
        if (AngelHaloProtection.hasProtectionEntity(this, AngelHaloProtection.LEVEL_BASIC)) {
            ci.cancel();
        }
    }

    @Inject(method = "onBelowWorld", at = @At("HEAD"), cancellable = true)
    private void ae2pr$cancelBelowWorld(CallbackInfo ci) {
        if (AngelHaloProtection.hasProtectionEntity(this, AngelHaloProtection.LEVEL_PIERCING)) {
            ci.cancel();
        }
    }

    @Inject(method = "canFreeze", at = @At("RETURN"), cancellable = true)
    private void ae2pr$preventFreeze(CallbackInfoReturnable<Boolean> cir) {
        if (AngelHaloProtection.hasProtectionEntity(this, AngelHaloProtection.LEVEL_BASIC)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "animateHurt", at = @At("HEAD"), cancellable = true)
    private void ae2pr$suppressAnimateHurt(float yaw, CallbackInfo ci) {
        if (AngelHaloProtection.hasProtectionEntity(this, AngelHaloProtection.LEVEL_PIERCING)) {
            ci.cancel();
        }
    }

    @Inject(method = "handleDamageEvent", at = @At("HEAD"), cancellable = true)
    private void ae2pr$suppressDamageEvent(DamageSource source, CallbackInfo ci) {
        if (AngelHaloProtection.shouldBlockDamageEntity(this, source)) {
            ci.cancel();
        }
    }

    @Inject(method = "handleEntityEvent", at = @At("HEAD"), cancellable = true)
    private void ae2pr$suppressHurtAndDeathEvents(byte id, CallbackInfo ci) {
        if ((id == 2 || id == 3)
                && AngelHaloProtection.hasProtectionEntity(this, AngelHaloProtection.LEVEL_HEALTH_LOCK)) {
            ci.cancel();
        }
    }
}
