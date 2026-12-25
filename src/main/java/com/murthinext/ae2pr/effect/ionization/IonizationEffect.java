package com.murthinext.ae2pr.effect.ionization;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

public final class IonizationEffect extends MobEffect {

    private static final int COLOR = 0x4FD8FF;
    private static final double LEVEL_TO_FRACTION_DIVISOR = 2000.0D;
    private static final int SPARK_CHANCE_DENOMINATOR = 3;

    public IonizationEffect() {
        super(MobEffectCategory.HARMFUL, COLOR);
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) {
        return true;
    }

    @Override
    public void applyEffectTick(LivingEntity entity, int amplifier) {
        if (!(entity instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator()) {
            return;
        }
        int effectLevel = amplifier + 1;
        double fraction = effectLevel / LEVEL_TO_FRACTION_DIVISOR;
        if (!InventoryEnergyDrainer.drainRandom(player, fraction)) {
            return;
        }
        player.getInventory().setChanged();
        spawnSparks(player);
    }

    private static void spawnSparks(ServerPlayer player) {
        RandomSource random = player.getRandom();
        if (random.nextInt(SPARK_CHANCE_DENOMINATOR) != 0) {
            return;
        }
        ServerLevel level = player.serverLevel();
        double x = player.getX();
        double y = player.getY() + player.getBbHeight() * 0.55D;
        double z = player.getZ();
        double dx = player.getBbWidth() * 0.55D;
        double dy = player.getBbHeight() * 0.35D;
        int count = 1 + random.nextInt(2);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z, count, dx, dy, dx, 0.06D);
    }
}
