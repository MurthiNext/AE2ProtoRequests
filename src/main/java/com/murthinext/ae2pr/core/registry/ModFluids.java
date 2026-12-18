package com.murthinext.ae2pr.core.registry;

import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.api.def.FluidRegistry;
import com.murthinext.ae2pr.api.def.FluidSet;
import com.murthinext.ae2pr.block.fluid.alien_lava.AlienLavaFluid;
import com.murthinext.ae2pr.block.fluid.alien_lava.AlienLavaFluidType;
import com.murthinext.ae2pr.block.fluid.AEEnergyFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fluids.ForgeFlowingFluid;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModFluids {

    private ModFluids() {}

    public static final DeferredRegister<FluidType> FLUID_TYPES =
            DeferredRegister.create(ForgeRegistries.Keys.FLUID_TYPES, ae2pr.MODID);

    public static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(ForgeRegistries.FLUIDS, ae2pr.MODID);

    public static final DeferredRegister<FluidType> AE2_FLUID_TYPES =
            DeferredRegister.create(ForgeRegistries.Keys.FLUID_TYPES, "ae2");

    public static final DeferredRegister<Fluid> AE2_FLUIDS = DeferredRegister.create(ForgeRegistries.FLUIDS, "ae2");

    static final FluidRegistry FLUID_REGISTRY =
            new FluidRegistry(FLUID_TYPES, FLUIDS, ModItems.ITEMS, ModBlocks.REGISTRY);

    public static RegistryObject<FluidType> ALIEN_LAVA_TYPE;
    public static RegistryObject<ForgeFlowingFluid> ALIEN_LAVA;
    public static RegistryObject<ForgeFlowingFluid> FLOWING_ALIEN_LAVA;
    public static FluidSet ALIEN_LAVA_SET;
    public static FluidSet COARSE_METEORITE_SLURRY;
    public static FluidSet COARSE_METEORITE_SOLUTION;
    public static RegistryObject<FluidType> AE_ENERGY_TYPE;
    public static RegistryObject<Fluid> AE_ENERGY;

    public static void register() {
        ALIEN_LAVA_SET = FLUID_REGISTRY
                .define("alien_lava")
                .type(AlienLavaFluidType::new)
                .flow(30, 2, 2)
                .explosionResistance(100.0F)
                .source(AlienLavaFluid.Source::new)
                .flowing(AlienLavaFluid.Flowing::new)
                .existingBlock(() -> ModBlocks.ALIEN_LAVA.holder())
                .register();
        ALIEN_LAVA_TYPE = ALIEN_LAVA_SET.type();
        ALIEN_LAVA = ALIEN_LAVA_SET.source();
        FLOWING_ALIEN_LAVA = ALIEN_LAVA_SET.flowing();
        ModItems.ALIEN_LAVA_BUCKET = ALIEN_LAVA_SET.bucket();

        COARSE_METEORITE_SLURRY = FLUID_REGISTRY
                .define("coarse_meteorite_slurry")
                .waterLike(0, 3000, 8000, 350)
                .register();

        COARSE_METEORITE_SOLUTION = FLUID_REGISTRY
                .define("coarse_meteorite_solution")
                .waterLike(0, 1600, 2200, 310)
                .register();

        AE_ENERGY_TYPE = AE2_FLUID_TYPES.register("ae", AEEnergyFluid.Type::new);
        AE_ENERGY = AE2_FLUIDS.register("ae", AEEnergyFluid::new);
    }
}
