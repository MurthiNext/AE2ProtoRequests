package com.murthinext.ae2pr.effect.echo;

import com.murthinext.ae2pr.core.config.ClientConfig;
import com.murthinext.ae2pr.core.registry.ModEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

public final class EchoAudio {
    private static final float MAX_ECHO_STEP_VOLUME = 1.5F;
    private static final ThreadLocal<Boolean> STEPPING = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private EchoAudio() {}

    public static void beginStep() {
        STEPPING.set(Boolean.TRUE);
    }

    public static void endStep() {
        STEPPING.set(Boolean.FALSE);
    }

    public static float amplifyStep(Entity entity, float volume) {
        if (!STEPPING.get() || !(entity instanceof LivingEntity living) || !living.hasEffect(ModEffects.ECHO.get())) {
            return volume;
        }
        float amplified =
                volume * ClientConfig.ECHO_STEP_VOLUME_MULTIPLIER.get().floatValue();
        return Math.min(amplified, Math.max(volume, MAX_ECHO_STEP_VOLUME));
    }
}
