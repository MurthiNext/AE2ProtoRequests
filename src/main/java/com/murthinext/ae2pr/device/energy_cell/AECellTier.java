package com.murthinext.ae2pr.device.energy_cell;

import com.murthinext.ae2pr.api.Ids;
import net.minecraft.resources.ResourceLocation;

public enum AECellTier {
    STABLE(1_600_000_000.0, 64, 1_600_000.0, 16_000, "block/device/energy_cell/stable_applied_energy_cell"),
    SEQUENCE_FOLDING(
            1_600_000_000.0 * 64,
            64,
            1_600_000.0 * 64,
            24_000,
            "block/device/energy_cell/sequence_folding_applied_energy_cell");

    private final double standardCapacity;
    private final int stationMultiplier;
    private final double stationCapacity;
    private final double chargeRate;
    private final int priority;
    private final ResourceLocation baseTexture;
    private final ResourceLocation[] overlayTextures;

    AECellTier(double standardCapacity, int stationMultiplier, double chargeRate, int priority, String texturePath) {
        this.standardCapacity = standardCapacity;
        this.stationMultiplier = stationMultiplier;
        this.stationCapacity = standardCapacity * stationMultiplier;
        this.chargeRate = chargeRate;
        this.priority = priority;
        this.baseTexture = Ids.of(texturePath);
        this.overlayTextures = new ResourceLocation[] {
            Ids.of(texturePath + "_overlay_1"),
            Ids.of(texturePath + "_overlay_2"),
            Ids.of(texturePath + "_overlay_3"),
            Ids.of(texturePath + "_overlay_4")
        };
    }

    public double standardCapacity() {
        return standardCapacity;
    }

    public int stationMultiplier() {
        return stationMultiplier;
    }

    public double stationCapacity() {
        return stationCapacity;
    }

    public double chargeRate() {
        return chargeRate;
    }

    public int priority() {
        return priority;
    }

    public ResourceLocation baseTexture() {
        return baseTexture;
    }

    public ResourceLocation overlayTexture(int fillLevel) {
        if (fillLevel < 1 || fillLevel > overlayTextures.length) {
            return null;
        }
        return overlayTextures[fillLevel - 1];
    }
}
