package com.murthinext.ae2pr.item.angel_halo;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

final class AngelHaloClient {

    private AngelHaloClient() {}

    static void markForcedDeath(int entityId) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        Entity entity = level.getEntity(entityId);
        if (entity instanceof Player player && player instanceof AngelHaloProtection.State state) {
            state.ae2pr$setForcedDeath(true);
            state.ae2pr$setHealthFloor(0.0F);
        }
    }
}
