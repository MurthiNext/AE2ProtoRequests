package com.murthinext.ae2pr.effect.echo;

import com.murthinext.ae2pr.api.util.ThreadLocalScope;
import com.murthinext.ae2pr.core.config.ServerConfig;
import com.murthinext.ae2pr.core.registry.ModEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.gameevent.GameEvent;

public final class EchoVibrations {
    private static final ThreadLocalScope<Boolean> ECHO_SOURCES = new ThreadLocalScope<>();

    private EchoVibrations() {}

    public static void begin(GameEvent.Context context) {
        Entity source = context.sourceEntity();
        ECHO_SOURCES.push(source instanceof LivingEntity living && living.hasEffect(ModEffects.ECHO.get()));
    }

    public static void end() {
        ECHO_SOURCES.pop();
    }

    public static int expandRadius(int radius) {
        if (!Boolean.TRUE.equals(ECHO_SOURCES.current())) {
            return radius;
        }
        return Math.round(
                radius * ServerConfig.ECHO_LISTENER_RADIUS_MULTIPLIER.get().floatValue());
    }
}
