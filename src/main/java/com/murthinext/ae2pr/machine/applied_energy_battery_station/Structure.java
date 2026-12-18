package com.murthinext.ae2pr.machine.applied_energy_battery_station;

import com.murthinext.ae2pr.api.multiblock.AbstractStructureFacade;
import com.murthinext.ae2pr.api.multiblock.MachinePartFacade;
import com.murthinext.ae2pr.api.multiblock.MultiblockPattern;
import com.murthinext.ae2pr.api.multiblock.RelativeDirection;
import com.murthinext.ae2pr.api.multiblock.StructurePredicate;
import com.murthinext.ae2pr.core.registry.ModBlocks;

final class Structure extends AbstractStructureFacade {

    private static final MultiblockPattern PATTERN = MultiblockPattern.builder(
                    RelativeDirection.UP, RelativeDirection.BACK, RelativeDirection.RIGHT)
            .sliceOrigin(0)
            .origin(0, 2)
            .slice("SSCSS", "SSSSS", "SSSSS", "SSSSS", "SSSSS")
            .slice("SSSSS", "SSSSS", "SSSSS", "SSSSS", "SSSSS")
            .sliceRepeatable(
                    AppliedEnergyBatteryStation.MIN_REPEAT_SLICES,
                    AppliedEnergyBatteryStation.MAX_REPEAT_SLICES,
                    "GGGGG",
                    "GEEEG",
                    "GEEEG",
                    "GEEEG",
                    "GGGGG")
            .slice("GGGGG", "GGGGG", "GGGGG", "GGGGG", "GGGGG")
            .where(
                    'C',
                    StructurePredicate.blocks(
                            AppliedEnergyBatteryStation.definition().block()))
            .where(
                    'S',
                    StructurePredicate.blocks(ModBlocks.BATTERY_STATION_STRUCTURE_BLOCK.get())
                            .or(StructurePredicate.blocks(ModBlocks.ME_NETWORK_ACCESS_HATCH.get())
                                    .maxCount(1)))
            .where('G', StructurePredicate.blocks(ModBlocks.REINFORCED_GLASS.get()))
            .where('E', StructurePredicate.blocks(ModBlocks.STABLE_APPLIED_ENERGY_CELL.get()))
            .build();

    static final Structure INSTANCE = new Structure();

    private Structure() {
        super(PATTERN, MachinePartFacade.BATTERY_STATION);
    }

    @Override
    public int maxRepeatSlices() {
        return AppliedEnergyBatteryStation.MAX_REPEAT_SLICES;
    }
}
