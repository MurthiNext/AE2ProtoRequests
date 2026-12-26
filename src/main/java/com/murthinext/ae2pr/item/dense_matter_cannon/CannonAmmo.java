package com.murthinext.ae2pr.item.dense_matter_cannon;

import appeng.api.stacks.AEItemKey;
import appeng.core.definitions.AEItems;
import com.murthinext.ae2pr.core.registry.ModEffects;
import com.murthinext.ae2pr.core.registry.ModItems;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

enum CannonAmmo {
    SINGULARITY(AEItems.SINGULARITY::asItem, true, AmmoBehavior.standard(32)),
    HIGH_ENERGY_SINGULARITY(
            ModItems.HIGH_ENERGY_SINGULARITY,
            true,
            AmmoBehavior.standard(128, AmmoHitEffect.mobEffect(ModEffects.IONIZATION, 5, 10))),
    HYPER_ENERGY_SINGULARITY(
            ModItems.HYPER_ENERGY_SINGULARITY,
            true,
            AmmoBehavior.standard(512, AmmoHitEffect.mobEffect(ModEffects.IONIZATION, 15, 20))),
    STELLAR_ENERGY_SINGULARITY(
            ModItems.STELLAR_ENERGY_SINGULARITY,
            true,
            AmmoBehavior.standard(2048, AmmoHitEffect.mobEffect(ModEffects.IONIZATION, 30, 30))),
    UNCHARGED_SINGULARITY(ModItems.UNCHARGED_SINGULARITY, false, AmmoBehavior.zeroDamage()),
    MAYBE_SINGULARITY(ModItems.MAYBE_SINGULARITY, false, AmmoBehavior.heal(20.0F));

    @Nullable
    private static volatile Map<Item, CannonAmmo> itemIndex;

    private final Supplier<? extends Item> itemSupplier;
    private final boolean scalesWithSpeedCard;
    private final AmmoBehavior behavior;

    CannonAmmo(Supplier<? extends Item> itemSupplier, boolean scalesWithSpeedCard, AmmoBehavior behavior) {
        this.itemSupplier = itemSupplier;
        this.scalesWithSpeedCard = scalesWithSpeedCard;
        this.behavior = behavior;
    }

    boolean scalesWithSpeedCard() {
        return scalesWithSpeedCard;
    }

    void fire(AmmoBehavior.ShotContext context) {
        behavior.fire(context);
    }

    @Nullable
    static CannonAmmo resolve(AEItemKey key) {
        return getItemIndex().get(key.getItem());
    }

    private static Map<Item, CannonAmmo> getItemIndex() {
        Map<Item, CannonAmmo> index = itemIndex;
        if (index == null) {
            synchronized (CannonAmmo.class) {
                index = itemIndex;
                if (index == null) {
                    Map<Item, CannonAmmo> built = new IdentityHashMap<>(values().length);
                    for (CannonAmmo ammo : values()) {
                        built.put(ammo.itemSupplier.get(), ammo);
                    }
                    itemIndex = built;
                    index = built;
                }
            }
        }
        return index;
    }
}
