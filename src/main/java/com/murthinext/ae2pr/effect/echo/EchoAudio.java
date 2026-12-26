package com.murthinext.ae2pr.effect.echo;

import com.murthinext.ae2pr.api.util.ThreadLocalScope;
import com.murthinext.ae2pr.core.config.ClientConfig;
import com.murthinext.ae2pr.core.registry.ModEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

public final class EchoAudio {
    private static final float MAX_ECHO_STEP_VOLUME = 1.5F;
    private static final ThreadLocalScope<Boolean> STEPPING = new ThreadLocalScope<>();

    private EchoAudio() {}

    public static void beginStep() {
        STEPPING.push(Boolean.TRUE);
    }

    public static void endStep() {
        STEPPING.pop();
    }

    public static float amplifyStep(Entity entity, float volume) {
        if (!STEPPING.isActive() || !(entity instanceof LivingEntity living) || !living.hasEffect(ModEffects.ECHO.get())) {
            return volume;
        }
        float amplified =
                volume * ClientConfig.ECHO_STEP_VOLUME_MULTIPLIER.get().floatValue();
        return Math.min(amplified, Math.max(volume, MAX_ECHO_STEP_VOLUME));
    }
}
