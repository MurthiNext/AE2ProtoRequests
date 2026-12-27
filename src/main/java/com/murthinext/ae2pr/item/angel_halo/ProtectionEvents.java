package com.murthinext.ae2pr.item.angel_halo;

import com.murthinext.ae2pr.core.registry.ModItems;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingBreatheEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDrownEvent;
import net.minecraftforge.event.entity.living.LivingEquipmentChangeEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.event.level.ExplosionEvent;

final class ProtectionEvents {

    private ProtectionEvents() {}

    static void onLivingAttack(LivingAttackEvent event) {
        if (AngelHaloProtection.shouldBlockDamageEntity(event.getEntity(), event.getSource())) {
            event.setCanceled(true);
        }
    }

    static void onLivingHurt(LivingHurtEvent event) {
        if (AngelHaloProtection.shouldBlockDamageEntity(event.getEntity(), event.getSource())) {
            event.setAmount(0.0F);
            event.setCanceled(true);
        }
    }

    static void onLivingDamage(LivingDamageEvent event) {
        if (AngelHaloProtection.shouldBlockDamageEntity(event.getEntity(), event.getSource())) {
            event.setAmount(0.0F);
            event.setCanceled(true);
        }
    }

    static void onLivingDeath(LivingDeathEvent event) {
        if (AngelHaloProtection.hasProtectionEntity(event.getEntity(), AngelHaloProtection.LEVEL_HEALTH_LOCK)) {
            event.setCanceled(true);
        }
    }

    static void onLivingDeathFinal(LivingDeathEvent event) {
        if (event.getEntity() instanceof Player player && AngelHaloProtection.isForcedDeath(player)) {
            event.setCanceled(false);
        }
    }

    static void onLivingKnockBack(LivingKnockBackEvent event) {
        if (AngelHaloProtection.hasProtectionEntity(event.getEntity(), AngelHaloProtection.LEVEL_BASIC)) {
            event.setStrength(0.0F);
            event.setCanceled(true);
        }
    }

    static void onLivingFall(LivingFallEvent event) {
        if (AngelHaloProtection.hasProtectionEntity(event.getEntity(), AngelHaloProtection.LEVEL_BASIC)) {
            event.setDistance(0.0F);
            event.setDamageMultiplier(0.0F);
            event.setCanceled(true);
        }
    }

    static void onLivingHeal(LivingHealEvent event) {
        if (AngelHaloProtection.hasProtectionEntity(event.getEntity(), AngelHaloProtection.LEVEL_PIERCING)
                && AngelHaloProtection.shouldBlockHeal(event.getAmount())) {
            event.setAmount(0.0F);
            event.setCanceled(true);
        }
    }

    static void onLivingBreathe(LivingBreatheEvent event) {
        if (AngelHaloProtection.hasProtectionEntity(event.getEntity(), AngelHaloProtection.LEVEL_BASIC)) {
            event.setCanBreathe(true);
            event.setCanRefillAir(true);
            event.setConsumeAirAmount(0);
        }
    }

    static void onLivingDrown(LivingDrownEvent event) {
        if (AngelHaloProtection.hasProtectionEntity(event.getEntity(), AngelHaloProtection.LEVEL_BASIC)) {
            event.setDrowning(false);
            event.setDamageAmount(0.0F);
            event.setCanceled(true);
        }
    }

    static void onExplosionDetonate(ExplosionEvent.Detonate event) {
        event.getAffectedEntities()
                .removeIf(entity -> AngelHaloProtection.hasProtectionEntity(entity, AngelHaloProtection.LEVEL_BASIC));
    }

    static void onEquipmentChange(LivingEquipmentChangeEvent event) {
        if (event.getSlot() != EquipmentSlot.HEAD || !(event.getEntity() instanceof Player player)) {
            return;
        }
        boolean wasHalo = event.getFrom().is(ModItems.ANGEL_HALO.get());
        boolean isHalo = event.getTo().is(ModItems.ANGEL_HALO.get());
        if (wasHalo && !isHalo) {
            AngelHaloProtection.resetHealthFloor(player);
        } else if (!wasHalo && isHalo) {
            AngelHaloProtection.relatchHealthFloor(player);
        }
    }

    static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        AngelHaloProtection.maintain(event.player);
    }
}
