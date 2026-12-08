package com.murthinext.ae2pr.core.registry;

import com.murthinext.ae2pr.api.Ids;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.level.Level;

public final class ModDamageTypes {

    public static final ResourceKey<DamageType> COLLAPSE =
            ResourceKey.create(Registries.DAMAGE_TYPE, Ids.of("collapse"));

    private ModDamageTypes() {}

    public static DamageSource collapse(Level level) {
        return new DamageSource(
                level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(COLLAPSE));
    }
}
