package com.murthinext.ae2pr.core;

import com.murthinext.ae2pr.core.config.ServerConfig;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.level.ExplosionEvent;

public final class ModExplosions {

    private static final ThreadLocal<Integer> MANAGED_DEPTH = ThreadLocal.withInitial(() -> 0);

    private ModExplosions() {}

    public static Level.ExplosionInteraction interaction() {
        return ServerConfig.ENABLE_EXPLODE_DESTROY.get()
                ? Level.ExplosionInteraction.TNT
                : Level.ExplosionInteraction.NONE;
    }

    public static void explode(Level level, double x, double y, double z, float radius) {
        int depth = MANAGED_DEPTH.get();
        MANAGED_DEPTH.set(depth + 1);
        try {
            level.explode(null, x, y, z, radius, interaction());
        } finally {
            if (depth == 0) {
                MANAGED_DEPTH.remove();
            } else {
                MANAGED_DEPTH.set(depth);
            }
        }
    }

    public static void onExplosionDetonate(ExplosionEvent.Detonate event) {
        if (MANAGED_DEPTH.get() > 0 && !ServerConfig.ENABLE_EXPLODE_HURT.get()) {
            event.getAffectedEntities().clear();
        }
    }
}
