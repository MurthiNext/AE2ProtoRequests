package com.murthinext.ae2pr.effect.ionization;

import appeng.api.config.Actionable;
import appeng.api.implementations.items.IAEItemPowerStorage;
import com.murthinext.ae2pr.integration.gtceu.GtceuCompat;
import com.murthinext.ae2pr.integration.mekanism.MekanismCompat;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

final class InventoryEnergyDrainer {

    private static final double AE_EPS = 1.0E-6D;

    private InventoryEnergyDrainer() {}

    static boolean drainRandom(ServerPlayer player, double fraction) {
        if (fraction <= 0.0D) {
            return false;
        }
        Inventory inventory = player.getInventory();
        RandomSource random = player.getRandom();
        List<EnergyTarget> targets = new ArrayList<>();
        collectTargets(inventory.items, random, targets);
        collectTargets(inventory.offhand, random, targets);
        collectTargets(inventory.armor, random, targets);
        if (targets.isEmpty()) {
            return false;
        }
        EnergyTarget selected = targets.get(random.nextInt(targets.size()));
        return selected.drain(fraction);
    }

    private static void collectTargets(
            NonNullList<ItemStack> stacks, RandomSource random, List<EnergyTarget> out) {
        for (ItemStack stack : stacks) {
            if (stack.isEmpty()) {
                continue;
            }
            EnergyTarget target = resolveTarget(stack, random);
            if (target != null) {
                out.add(target);
            }
        }
    }

    @Nullable
    private static EnergyTarget resolveTarget(ItemStack stack, RandomSource random) {
        if (stack.getItem() instanceof IAEItemPowerStorage storage) {
            double current = storage.getAECurrentPower(stack);
            double max = storage.getAEMaxPower(stack);
            if (current <= AE_EPS || max <= AE_EPS) {
                return null;
            }
            if (storage.extractAEPower(stack, Math.min(current, 1.0D), Actionable.SIMULATE) <= 0.0D) {
                return null;
            }
            return fraction -> {
                double amount = max * fraction;
                if (amount <= 0.0D) {
                    return false;
                }
                return storage.extractAEPower(stack, amount, Actionable.MODULATE) > 0.0D;
            };
        }

        if (GtceuCompat.isLoaded() && GtceuCompat.hasElectricItem(stack)) {
            if (!GtceuCompat.canDrainElectricItem(stack)) {
                return null;
            }
            return fraction -> GtceuCompat.drainElectricItem(stack, fraction);
        }

        if (MekanismCompat.isLoaded() && MekanismCompat.hasEnergyItem(stack)) {
            if (!MekanismCompat.canDrainEnergyItem(stack)) {
                return null;
            }
            return fraction -> MekanismCompat.drainEnergyItem(stack, fraction, random);
        }

        IEnergyStorage storage = stack.getCapability(ForgeCapabilities.ENERGY).orElse(null);
        if (storage == null) {
            return null;
        }
        if (storage.getEnergyStored() <= 0 || storage.getMaxEnergyStored() <= 0) {
            return null;
        }
        if (storage.extractEnergy(1, true) <= 0) {
            return null;
        }
        return fraction -> drainForgeEnergy(storage, fraction);
    }

    private static boolean drainForgeEnergy(IEnergyStorage storage, double fraction) {
        int max = storage.getMaxEnergyStored();
        if (max <= 0 || storage.getEnergyStored() <= 0) {
            return false;
        }
        long calculated = (long) Math.ceil(max * fraction);
        int amount = (int) Math.min(Integer.MAX_VALUE, Math.max(1L, calculated));
        return storage.extractEnergy(amount, false) > 0;
    }

    @FunctionalInterface
    private interface EnergyTarget {
        boolean drain(double fraction);
    }
}
