package com.murthinext.ae2pr.block.fluid.alien_lava;

import appeng.core.definitions.AEBlocks;
import com.murthinext.ae2pr.core.registry.ModFluids;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.fluids.FluidInteractionRegistry;

public final class AlienLavaInteractions {

    private AlienLavaInteractions() {}

    public static void register() {
        FluidInteractionRegistry.addInteraction(
                ModFluids.ALIEN_LAVA_TYPE.get(),
                new FluidInteractionRegistry.InteractionInformation(
                        ForgeMod.WATER_TYPE.get(),
                        AEBlocks.SKY_STONE_BLOCK.block().defaultBlockState()));
    }
}
