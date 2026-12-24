package com.murthinext.ae2pr.effect.echo;

import com.murthinext.ae2pr.core.config.ServerConfig;
import com.murthinext.ae2pr.core.registry.ModEffects;
import java.util.ArrayDeque;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.gameevent.GameEvent;

public final class EchoVibrations {
    private static final ThreadLocal<ArrayDeque<Boolean>> ECHO_SOURCES = ThreadLocal.withInitial(ArrayDeque::new);

    private EchoVibrations() {}

    public static void begin(GameEvent.Context context) {
        Entity source = context.sourceEntity();
        ECHO_SOURCES.get().push(source instanceof LivingEntity living && living.hasEffect(ModEffects.ECHO.get()));
    }

    public static void end() {
        ArrayDeque<Boolean> sources = ECHO_SOURCES.get();
        if (!sources.isEmpty()) {
            sources.pop();
        }
    }

    public static int expandRadius(int radius) {
        if (!Boolean.TRUE.equals(ECHO_SOURCES.get().peek())) {
            return radius;
        }
        return Math.round(
                radius * ServerConfig.ECHO_LISTENER_RADIUS_MULTIPLIER.get().floatValue());
    }
}
