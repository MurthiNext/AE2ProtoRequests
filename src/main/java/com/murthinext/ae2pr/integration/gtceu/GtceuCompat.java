package com.murthinext.ae2pr.integration.gtceu;

import com.murthinext.ae2pr.api.machine.multiblock.port.MachinePart;
import com.murthinext.ae2pr.api.material.MaterialDataHook;
import com.murthinext.ae2pr.api.mining.OreEntryFilter;
import com.murthinext.ae2pr.api.mining.OrePoolSource;
import com.murthinext.ae2pr.api.multiblock.ExternalPartHook;
import com.murthinext.ae2pr.api.util.ModLoadedCache;
import com.murthinext.ae2pr.core.config.ServerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public final class GtceuCompat {

    private static final ModLoadedCache LOADED = new ModLoadedCache("gtceu");
    private static final ExternalPartHook.ExternalParts EXTERNAL_PARTS = new ExternalPartHook.ExternalParts() {
        @Override
        public boolean enabled() {
            return allowsHatches();
        }

        @Override
        public boolean matches(Level level, BlockPos pos, BlockState state) {
            return allowsHatches() && state.hasBlockEntity() && GtceuHatchBridge.matches(level, pos, state);
        }

        @Nullable
        @Override
        public MachinePart adapt(BlockEntity entity) {
            return allowsHatches() ? GtceuHatchBridge.adapt(entity) : null;
        }
    };

    private GtceuCompat() {}

    public static boolean isLoaded() {
        return LOADED.isLoaded();
    }

    public static boolean allowsHatches() {
        return isLoaded() && ServerConfig.ALLOW_GT_HATCHES.get();
    }

    public static boolean allowsPollution() {
        return isLoaded() && ServerConfig.ENABLE_GT_POLLUTION.get();
    }

    public static boolean needVeinForSemiVoidMining() {
        return isLoaded() && ServerConfig.NEED_GT_VEIN_FOR_SEMI_VOID_MINING.get();
    }

    public static ExternalPartHook.ExternalParts externalParts() {
        return EXTERNAL_PARTS;
    }

    public static MaterialDataHook.Resolver materialDataResolver() {
        return GtceuMaterialBridge::resolve;
    }

    public static OrePoolSource orePoolSource() {
        return GtceuOreVeinBridge::scanDimension;
    }

    public static OreEntryFilter oreEntryFilter() {
        return GtceuOreVeinBridge::filterAt;
    }

    @Nullable
    public static String displayedMaterialFormula(ItemStack stack) {
        return isLoaded() ? GtceuMaterialBridge.displayedFormula(stack) : null;
    }

    public static void emitPollution(ServerLevel level, BlockPos pos, float strength) {
        if (!allowsPollution() || strength <= 0.0F) {
            return;
        }
        GtceuPollutionBridge.emit(level, pos, strength);
    }

    public static boolean hasElectricItem(ItemStack stack) {
        return isLoaded() && GtceuElectricBridge.hasElectricItem(stack);
    }

    public static boolean canDrainElectricItem(ItemStack stack) {
        return isLoaded() && GtceuElectricBridge.canDrain(stack);
    }

    public static boolean drainElectricItem(ItemStack stack, double fraction) {
        return isLoaded() && GtceuElectricBridge.drain(stack, fraction);
    }
}
