package com.murthinext.ae2pr.effect;

import com.murthinext.ae2pr.core.registry.ModEffects;
import com.murthinext.ae2pr.core.registry.ModItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;

public final class ItemEffect {
    private static final int TICKS_PER_SECOND = 20;
    private static final int PULSE_INTERVAL_MIN_SECONDS = 60;
    private static final int PULSE_INTERVAL_MAX_SECONDS = 120;
    private static final String NEXT_PULSE_TAG = "ae2pr.echo.next_pulse";

    private ItemEffect() {}

    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        if (!player.isAlive() || player.isSpectator()) {
            return;
        }
        long gameTime = player.serverLevel().getGameTime();
        CompoundTag data = player.getPersistentData();
        long nextPulse = data.getLong(NEXT_PULSE_TAG);
        boolean due = nextPulse > 0L && gameTime >= nextPulse;
        if (!due && gameTime % TICKS_PER_SECOND != 0L) {
            return;
        }
        boolean deepDark = holds(player, ModItems.DEEP_DARK_SCULK_CRYSTAL.get());
        if (!deepDark && !holds(player, ModItems.SCULK_CRYSTAL.get())) {
            data.remove(NEXT_PULSE_TAG);
            return;
        }
        RandomSource random = player.getRandom();
        if (!due) {
            if (nextPulse == 0L) {
                data.putLong(NEXT_PULSE_TAG, gameTime + pulseDelay(random));
            }
            return;
        }
        if (player.hasEffect(ModEffects.ECHO.get())) {
            return;
        }
        int echoSeconds = deepDark ? randomSeconds(random, 20, 30) : randomSeconds(random, 5, 10);
        player.addEffect(
                new MobEffectInstance(ModEffects.ECHO.get(), echoSeconds * TICKS_PER_SECOND, 0, false, true, true));
        if (deepDark) {
            int darknessSeconds = randomSeconds(random, 1, 3);
            player.addEffect(new MobEffectInstance(
                    MobEffects.DARKNESS, darknessSeconds * TICKS_PER_SECOND, 0, false, true, true));
        }
        data.putLong(NEXT_PULSE_TAG, gameTime + pulseDelay(random));
    }

    private static boolean holds(ServerPlayer player, Item item) {
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(item)) {
                return true;
            }
        }
        for (ItemStack stack : player.getInventory().offhand) {
            if (stack.is(item)) {
                return true;
            }
        }
        return false;
    }

    private static long pulseDelay(RandomSource random) {
        return (long) TICKS_PER_SECOND * randomSeconds(random, PULSE_INTERVAL_MIN_SECONDS, PULSE_INTERVAL_MAX_SECONDS);
    }

    private static int randomSeconds(RandomSource random, int min, int max) {
        int upper = Math.max(min, max);
        return min + random.nextInt(upper - min + 1);
    }
}
