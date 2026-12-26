package com.murthinext.ae2pr.item.dense_matter_cannon;

import java.util.function.Supplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

@FunctionalInterface
interface AmmoHitEffect {

    int TICKS_PER_SECOND = 20;

    void apply(ServerLevel level, @Nullable Player shooter, LivingEntity target, AmmoBehavior.ShotContext context);

    static AmmoHitEffect none() {
        return (level, shooter, target, context) -> {};
    }

    static AmmoHitEffect mobEffect(Supplier<? extends MobEffect> effect, int level, int durationSeconds) {
        int amplifier = level - 1;
        int durationTicks = durationSeconds * TICKS_PER_SECOND;
        if (amplifier < 0 || durationTicks <= 0) {
            return none();
        }
        return (serverLevel, shooter, target, context) -> target.addEffect(
                new MobEffectInstance(effect.get(), durationTicks, amplifier, false, true, true));
    }

    static AmmoHitEffect composite(AmmoHitEffect... effects) {
        if (effects.length == 0) {
            return none();
        }
        if (effects.length == 1) {
            return effects[0];
        }
        AmmoHitEffect[] snapshot = effects.clone();
        return (level, shooter, target, context) -> {
            for (AmmoHitEffect effect : snapshot) {
                effect.apply(level, shooter, target, context);
            }
        };
    }
}
