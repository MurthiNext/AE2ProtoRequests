package com.murthinext.ae2pr.item.dense_matter_cannon;

import appeng.api.stacks.AEItemKey;
import appeng.core.definitions.AEItems;
import com.murthinext.ae2pr.core.registry.ModEffects;
import com.murthinext.ae2pr.core.registry.ModItems;
import java.util.function.Supplier;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

enum CannonAmmo {
    SINGULARITY(AEItems.SINGULARITY::asItem, 32, 0.0F, Kind.STANDARD, 0, 0),
    HIGH_ENERGY_SINGULARITY(ModItems.HIGH_ENERGY_SINGULARITY, 128, 0.0F, Kind.STANDARD, 5, 10),
    HYPER_ENERGY_SINGULARITY(ModItems.HYPER_ENERGY_SINGULARITY, 512, 0.0F, Kind.STANDARD, 15, 20),
    STELLAR_ENERGY_SINGULARITY(ModItems.STELLAR_ENERGY_SINGULARITY, 2048, 0.0F, Kind.STANDARD, 30, 30),
    UNCHARGED_SINGULARITY(ModItems.UNCHARGED_SINGULARITY, 0, 0.0F, Kind.ZERO_DAMAGE, 0, 0),
    MAYBE_SINGULARITY(ModItems.MAYBE_SINGULARITY, 0, 20.0F, Kind.HEAL, 0, 0);

    private static final int TICKS_PER_SECOND = 20;

    enum Kind {
        STANDARD,
        ZERO_DAMAGE,
        HEAL
    }

    private final Supplier<? extends Item> itemSupplier;
    private final int baseDamage;
    private final float healAmount;
    private final Kind kind;
    private final int ionizationAmplifier;
    private final int ionizationDurationTicks;

    CannonAmmo(
            Supplier<? extends Item> itemSupplier,
            int baseDamage,
            float healAmount,
            Kind kind,
            int ionizationLevel,
            int ionizationDurationSeconds) {
        this.itemSupplier = itemSupplier;
        this.baseDamage = baseDamage;
        this.healAmount = healAmount;
        this.kind = kind;
        this.ionizationAmplifier = ionizationLevel - 1;
        this.ionizationDurationTicks = ionizationDurationSeconds * TICKS_PER_SECOND;
    }

    int baseDamage() {
        return baseDamage;
    }

    float healAmount() {
        return healAmount;
    }

    Kind kind() {
        return kind;
    }

    boolean isStandard() {
        return kind == Kind.STANDARD;
    }

    void applyHitEffect(LivingEntity target) {
        if (ionizationAmplifier >= 0 && ionizationDurationTicks > 0) {
            target.addEffect(new MobEffectInstance(
                    ModEffects.IONIZATION.get(),
                    ionizationDurationTicks,
                    ionizationAmplifier,
                    false,
                    true,
                    true));
        }
    }

    @Nullable
    static CannonAmmo resolve(AEItemKey key) {
        Item item = key.getItem();
        for (CannonAmmo ammo : values()) {
            if (ammo.itemSupplier.get() == item) {
                return ammo;
            }
        }
        return null;
    }
}
