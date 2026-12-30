package com.murthinext.ae2pr.core.registry;

import com.murthinext.ae2pr.api.Ids;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public final class ModDamageTypes {

    public static final ResourceKey<DamageType> COLLAPSE =
            ResourceKey.create(Registries.DAMAGE_TYPE, Ids.of("collapse"));
    public static final ResourceKey<DamageType> SEEYOU = ResourceKey.create(Registries.DAMAGE_TYPE, Ids.of("seeyou"));
    public static final ResourceKey<DamageType> LASER_POINTER =
            ResourceKey.create(Registries.DAMAGE_TYPE, Ids.of("laser_pointer"));
    public static final ResourceKey<DamageType> DENSE_MATTER_CANNON =
            ResourceKey.create(Registries.DAMAGE_TYPE, Ids.of("dense_matter_cannon"));

    private ModDamageTypes() {}

    public static DamageSource collapse(Level level) {
        return create(level, COLLAPSE);
    }

    public static DamageSource seeyou(Level level) {
        return create(level, SEEYOU);
    }

    public static DamageSource laserPointer(Level level, @Nullable Entity attacker) {
        return create(level, LASER_POINTER, attacker);
    }

    public static DamageSource denseMatterCannon(Level level, @Nullable Entity attacker) {
        return create(level, DENSE_MATTER_CANNON, attacker);
    }

    private static DamageSource create(Level level, ResourceKey<DamageType> key) {
        return new DamageSource(
                level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(key));
    }

    private static DamageSource create(Level level, ResourceKey<DamageType> key, @Nullable Entity attacker) {
        return new DamageSource(
                level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(key), attacker);
    }
}
