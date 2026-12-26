package com.murthinext.ae2pr.integration.mekanism;

import com.murthinext.ae2pr.api.util.ModLoadedCache;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

public final class MekanismCompat {

    private static final ModLoadedCache LOADED = new ModLoadedCache("mekanism");

    private MekanismCompat() {}

    public static boolean isLoaded() {
        return LOADED.isLoaded();
    }

    public static boolean hasEnergyItem(ItemStack stack) {
        return isLoaded() && MekanismEnergyBridge.hasEnergyItem(stack);
    }

    public static boolean canDrainEnergyItem(ItemStack stack) {
        return isLoaded() && MekanismEnergyBridge.canDrain(stack);
    }

    public static boolean drainEnergyItem(ItemStack stack, double fraction, RandomSource random) {
        return isLoaded() && MekanismEnergyBridge.drain(stack, fraction, random);
    }
}
