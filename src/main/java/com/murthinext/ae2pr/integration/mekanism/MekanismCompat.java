package com.murthinext.ae2pr.integration.mekanism;

import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;
import org.jetbrains.annotations.Nullable;

public final class MekanismCompat {

    private static final String MOD_ID = "mekanism";

    @Nullable
    private static volatile Boolean loaded;

    private MekanismCompat() {}

    public static boolean isLoaded() {
        Boolean cached = loaded;
        if (cached != null) {
            return cached;
        }
        ModList modList = ModList.get();
        if (modList == null) {
            return false;
        }
        boolean present = modList.isLoaded(MOD_ID);
        loaded = present;
        return present;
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
