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
 * 为穿戴天使之环的玩家在 {@link LivingEntity} 层拦截伤害、击杀、死亡、负数或非法治疗、直接改血与受击表现。
 *
 * <ul>
 *     <li>{@code kill}、{@code hurt}、{@code actuallyHurt}、{@code die}、{@code onBelowWorld}（HEAD）：拦截伤害、直接扣血与死亡结算。</li>
 *     <li>{@code tickDeath}（HEAD）：阻止死亡计时推进并复位死亡状态字段。</li>
 *     <li>{@code isDeadOrDying}、{@code isAlive}（RETURN）：保证受保护玩家始终处于存活判定。</li>
 *     <li>{@code heal}（HEAD）：拦截负数、零与 {@code NaN} 等异常治疗量。</li>
 *     <li>{@code setHealth}（ModifyVariable at HEAD）：钳制生命值只增不减且保底为正有限值。</li>
 *     <li>{@code getHealth}、{@code getMaxHealth}（RETURN）：兜底修复生命值与最大生命值的非法或反射篡改。</li>
 *     <li>{@code knockback}、{@code animateHurt}、{@code handleDamageEvent}、{@code handleEntityEvent}（HEAD）及 {@code canFreeze}（RETURN）：屏蔽击退、受击红闪、死亡事件与细雪冰冻。</li>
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
        if (AngelHaloProtection.isProtectedEntity(this)) {
            ci.cancel();
        }
    }

    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void ae2pr$cancelHurt(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (AngelHaloProtection.isProtectedEntity(this)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "actuallyHurt", at = @At("HEAD"), cancellable = true)
    private void ae2pr$cancelActuallyHurt(DamageSource source, float amount, CallbackInfo ci) {
        if (AngelHaloProtection.isProtectedEntity(this)) {
            ci.cancel();
        }
    }

    @Inject(method = "die", at = @At("HEAD"), cancellable = true)
    private void ae2pr$cancelDie(DamageSource source, CallbackInfo ci) {
        if (AngelHaloProtection.isProtectedEntity(this)) {
            ci.cancel();
        }
    }

    @Inject(method = "tickDeath", at = @At("HEAD"), cancellable = true)
    private void ae2pr$cancelTickDeath(CallbackInfo ci) {
        if (AngelHaloProtection.isProtectedEntity(this)) {
            this.deathTime = 0;
            this.dead = false;
            ci.cancel();
        }
    }

    @Inject(method = "isDeadOrDying", at = @At("RETURN"), cancellable = true)
    private void ae2pr$neverDeadOrDying(CallbackInfoReturnable<Boolean> cir) {
        if (AngelHaloProtection.isProtectedEntity(this)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "isAlive", at = @At("RETURN"), cancellable = true)
    private void ae2pr$alwaysAlive(CallbackInfoReturnable<Boolean> cir) {
        if (AngelHaloProtection.isProtectedEntity(this)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "heal", at = @At("HEAD"), cancellable = true)
    private void ae2pr$blockInvalidHeal(float amount, CallbackInfo ci) {
        if (AngelHaloProtection.isProtectedEntity(this) && AngelHaloProtection.shouldBlockHeal(amount)) {
            ci.cancel();
        }
    }

    @ModifyVariable(method = "setHealth", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private float ae2pr$sanitizeHealth(float health) {
        if ((Object) this instanceof Player player && AngelHaloProtection.isProtected(player)) {
            return AngelHaloProtection.sanitizeHealth(player, health);
        }
        return health;
    }

    @Inject(method = "getHealth", at = @At("RETURN"), cancellable = true)
    private void ae2pr$guardReadHealth(CallbackInfoReturnable<Float> cir) {
        if ((Object) this instanceof Player player && AngelHaloProtection.isProtected(player)) {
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
        if ((Object) this instanceof Player player && AngelHaloProtection.isProtected(player)) {
            float raw = cir.getReturnValueF();
            float safe = AngelHaloProtection.guardMaxHealth(player, raw);
            if (Float.isNaN(raw) || safe != raw) {
                cir.setReturnValue(safe);
            }
        }
    }

    @Inject(method = "knockback", at = @At("HEAD"), cancellable = true)
    private void ae2pr$cancelKnockback(double strength, double x, double z, CallbackInfo ci) {
        if (AngelHaloProtection.isProtectedEntity(this)) {
            ci.cancel();
        }
    }

    @Inject(method = "onBelowWorld", at = @At("HEAD"), cancellable = true)
    private void ae2pr$cancelBelowWorld(CallbackInfo ci) {
        if (AngelHaloProtection.isProtectedEntity(this)) {
            ci.cancel();
        }
    }

    @Inject(method = "canFreeze", at = @At("RETURN"), cancellable = true)
    private void ae2pr$preventFreeze(CallbackInfoReturnable<Boolean> cir) {
        if (AngelHaloProtection.isProtectedEntity(this)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "animateHurt", at = @At("HEAD"), cancellable = true)
    private void ae2pr$suppressAnimateHurt(float yaw, CallbackInfo ci) {
        if (AngelHaloProtection.isProtectedEntity(this)) {
            ci.cancel();
        }
    }

    @Inject(method = "handleDamageEvent", at = @At("HEAD"), cancellable = true)
    private void ae2pr$suppressDamageEvent(DamageSource source, CallbackInfo ci) {
        if (AngelHaloProtection.isProtectedEntity(this)) {
            ci.cancel();
        }
    }

    @Inject(method = "handleEntityEvent", at = @At("HEAD"), cancellable = true)
    private void ae2pr$suppressHurtAndDeathEvents(byte id, CallbackInfo ci) {
        if ((id == 2 || id == 3) && AngelHaloProtection.isProtectedEntity(this)) {
            ci.cancel();
        }
    }
}
