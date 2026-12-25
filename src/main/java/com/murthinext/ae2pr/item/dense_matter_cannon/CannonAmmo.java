package com.murthinext.ae2pr.item.dense_matter_cannon;

import appeng.api.stacks.AEItemKey;
import appeng.core.definitions.AEItems;
import com.murthinext.ae2pr.core.registry.ModItems;
import java.util.function.Supplier;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

enum CannonAmmo {
    SINGULARITY(() -> AEItems.SINGULARITY.asItem(), 32, 0.0F, Kind.STANDARD),
    HIGH_ENERGY_SINGULARITY(ModItems.HIGH_ENERGY_SINGULARITY, 128, 0.0F, Kind.STANDARD),
    HYPER_ENERGY_SINGULARITY(ModItems.HYPER_ENERGY_SINGULARITY, 512, 0.0F, Kind.STANDARD),
    STELLAR_ENERGY_SINGULARITY(ModItems.STELLAR_ENERGY_SINGULARITY, 2048, 0.0F, Kind.STANDARD),
    UNCHARGED_SINGULARITY(ModItems.UNCHARGED_SINGULARITY, 0, 0.0F, Kind.ZERO_DAMAGE),
    MAYBE_SINGULARITY(ModItems.MAYBE_SINGULARITY, 0, 20.0F, Kind.HEAL);

    enum Kind {
        STANDARD,
        ZERO_DAMAGE,
        HEAL
    }

    private final Supplier<? extends Item> itemSupplier;
    private final int baseDamage;
    private final float healAmount;
    private final Kind kind;

    CannonAmmo(Supplier<? extends Item> itemSupplier, int baseDamage, float healAmount, Kind kind) {
        this.itemSupplier = itemSupplier;
        this.baseDamage = baseDamage;
        this.healAmount = healAmount;
        this.kind = kind;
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
