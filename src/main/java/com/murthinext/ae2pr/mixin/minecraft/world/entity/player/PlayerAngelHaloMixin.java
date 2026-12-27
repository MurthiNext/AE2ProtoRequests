package com.murthinext.ae2pr.mixin.minecraft.world.entity.player;

import com.murthinext.ae2pr.item.angel_halo.AngelHaloProtection;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 在 {@link Player} 上维护天使之环保护状态，并按保护等级拦截玩家层的伤害、扣血、死亡、护甲损耗及异常吸收值写入。
 *
 * <ul>
 *     <li>实现 {@link AngelHaloProtection.State}：保存当前玩家实例的强制死亡标志、死亡结算标记与血量下限。</li>
 *     <li>{@code isInvulnerableTo}、{@code hurt}、{@code hurtArmor}、{@code hurtHelmet}（HEAD）：1 级拦截常规伤害与对应护甲损耗，2 级及以上拦截全部伤害。</li>
 *     <li>{@code actuallyHurt}（HEAD）及 {@code setAbsorptionAmount}（ModifyVariable at HEAD）：2 级及以上拦截直接扣血与非有限伤害吸收值。</li>
 *     <li>{@code die}（HEAD）：3 级及以上阻断死亡逻辑。</li>
 * </ul>
 */
@Mixin(Player.class)
abstract class PlayerAngelHaloMixin implements AngelHaloProtection.State {

    @Unique
    private boolean ae2pr$forcedDeath;

    @Unique
    private boolean ae2pr$deathProcessed;

    @Unique
    private float ae2pr$healthFloor;

    @Override
    public boolean ae2pr$isForcedDeath() {
        return this.ae2pr$forcedDeath;
    }

    @Override
    public void ae2pr$setForcedDeath(boolean forcedDeath) {
        this.ae2pr$forcedDeath = forcedDeath;
    }

    @Override
    public boolean ae2pr$isDeathProcessed() {
        return this.ae2pr$deathProcessed;
    }

    @Override
    public void ae2pr$setDeathProcessed(boolean deathProcessed) {
        this.ae2pr$deathProcessed = deathProcessed;
    }

    @Override
    public float ae2pr$getHealthFloor() {
        return this.ae2pr$healthFloor;
    }

    @Override
    public void ae2pr$setHealthFloor(float healthFloor) {
        this.ae2pr$healthFloor = healthFloor;
    }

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

    @Inject(method = "hurtArmor", at = @At("HEAD"), cancellable = true)
    private void ae2pr$cancelHurtArmor(DamageSource source, float amount, CallbackInfo ci) {
        if (AngelHaloProtection.shouldBlockDamageEntity(this, source)) {
            ci.cancel();
        }
    }

    @Inject(method = "hurtHelmet", at = @At("HEAD"), cancellable = true)
    private void ae2pr$cancelHurtHelmet(DamageSource source, float amount, CallbackInfo ci) {
        if (AngelHaloProtection.shouldBlockDamageEntity(this, source)) {
            ci.cancel();
        }
    }

    @ModifyVariable(method = "setAbsorptionAmount", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private float ae2pr$sanitizeAbsorption(float amount) {
        if (!Float.isFinite(amount)
                && AngelHaloProtection.hasProtectionEntity(this, AngelHaloProtection.LEVEL_PIERCING)) {
            return 0.0F;
        }
        return amount;
    }
}
