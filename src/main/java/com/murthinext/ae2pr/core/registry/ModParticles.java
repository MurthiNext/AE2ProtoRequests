package com.murthinext.ae2pr.core.registry;

import com.murthinext.ae2pr.ae2pr;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModParticles {

    public static final DeferredRegister<ParticleType<?>> PARTICLE_TYPES =
            DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, ae2pr.MODID);

    public static final RegistryObject<SimpleParticleType> DENSE_MATTER_CANNON_FX =
            PARTICLE_TYPES.register("dense_matter_cannon_fx", () -> new SimpleParticleType(true));

    public static final RegistryObject<SimpleParticleType> DENSE_MATTER_CANNON_CHARGE_FX =
            PARTICLE_TYPES.register("dense_matter_cannon_charge_fx", () -> new SimpleParticleType(false));

    private ModParticles() {}
}
