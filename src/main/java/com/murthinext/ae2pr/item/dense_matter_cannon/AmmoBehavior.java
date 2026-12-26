package com.murthinext.ae2pr.item.dense_matter_cannon;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

@FunctionalInterface
interface AmmoBehavior {

    void fire(ShotContext context);

    record ShotContext(
            ServerLevel level,
            Player shooter,
            Vec3 rayFrom,
            Vec3 rayTo,
            Vec3 direction,
            int shotPower,
            float timeMultiplier,
            float chargeProgress,
            int shooterId,
            boolean allowBlockDamage) {

        HitResult raycast() {
            return DenseMatterCannonItem.raycast(level, shooter, rayFrom, rayTo);
        }

        DamageSource damageSource() {
            return DenseMatterCannonItem.createDamageSource(level, shooter);
        }

        void broadcast(int waveLength) {
            DenseMatterCannonItem.broadcastShot(level, rayFrom, direction, waveLength, chargeProgress, shooterId);
        }
    }

    static AmmoBehavior standard(int baseDamage, AmmoHitEffect... hitEffects) {
        AmmoHitEffect hitEffect = AmmoHitEffect.composite(hitEffects);
        return context -> {
            float penetration =
                    baseDamage * DenseMatterCannonItem.PENETRATION_PER_DAMAGE * context.shotPower() * context.timeMultiplier();
            boolean hasDestroyed = true;
            int maxWaveLength = 2;
            DamageSource dmgSrc = context.damageSource();

            while (penetration > 0.0F && hasDestroyed) {
                hasDestroyed = false;

                HitResult hit = context.raycast();
                maxWaveLength = Math.max(maxWaveLength, DenseMatterCannonItem.computeWaveLength(context.rayFrom(), hit));

                if (hit instanceof EntityHitResult entityResult) {
                    Entity target = entityResult.getEntity();
                    int dmg = DenseMatterCannonItem.getDamageFromPenetration(penetration);
                    if (target instanceof LivingEntity living) {
                        penetration -= dmg;
                        boolean hurt = living.hurt(dmgSrc, dmg);
                        if (hurt) {
                            living.knockback(0, -context.direction().x, -context.direction().z);
                        }
                        if (living.isAlive() && DenseMatterCannonItem.canApplyHitEffect(context.shooter(), living)) {
                            hitEffect.apply(context.level(), context.shooter(), living, context);
                        }
                        if (hurt && !living.isAlive()) {
                            hasDestroyed = true;
                        }
                    } else if (target.hurt(dmgSrc, dmg)) {
                        hasDestroyed = !target.isAlive();
                    }
                } else if (hit instanceof BlockHitResult blockResult) {
                    if (context.allowBlockDamage()) {
                        float remainingPower = penetration / DenseMatterCannonItem.PENETRATION_PER_DAMAGE;
                        TunnelExcavator.enqueue(
                                context.level(),
                                context.shooter(),
                                blockResult.getBlockPos(),
                                context.direction(),
                                remainingPower,
                                penetration);
                    }
                    penetration = 0.0F;
                }
            }

            context.broadcast(maxWaveLength);
        };
    }

    static AmmoBehavior zeroDamage() {
        return context -> {
            HitResult hit = context.raycast();
            if (hit instanceof EntityHitResult entityResult) {
                entityResult.getEntity().hurt(context.damageSource(), 0.0F);
            }
            context.broadcast(DenseMatterCannonItem.computeWaveLength(context.rayFrom(), hit));
        };
    }

    static AmmoBehavior heal(float healAmount) {
        return context -> {
            HitResult hit = context.raycast();
            if (hit instanceof EntityHitResult entityResult && entityResult.getEntity() instanceof LivingEntity living) {
                living.heal(healAmount);
                context.level()
                        .sendParticles(
                                ParticleTypes.HEART,
                                living.getX(),
                                living.getY() + living.getBbHeight() * 0.6D,
                                living.getZ(),
                                8,
                                living.getBbWidth() * 0.5D,
                                living.getBbHeight() * 0.3D,
                                living.getBbWidth() * 0.5D,
                                0.02D);
                context.level()
                        .playSound(
                                null,
                                living.getX(),
                                living.getY(),
                                living.getZ(),
                                SoundEvents.AMETHYST_BLOCK_CHIME,
                                SoundSource.PLAYERS,
                                0.9F,
                                1.2F);
            }
            context.broadcast(DenseMatterCannonItem.computeWaveLength(context.rayFrom(), hit));
        };
    }
}
