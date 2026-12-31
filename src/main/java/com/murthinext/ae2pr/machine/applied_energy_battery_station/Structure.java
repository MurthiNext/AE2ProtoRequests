package com.murthinext.ae2pr.machine.applied_energy_battery_station;

import static com.murthinext.ae2pr.api.multiblock.StructurePredicate.CasingPart.*;

import com.murthinext.ae2pr.api.multiblock.AbstractStructureFacade;
import com.murthinext.ae2pr.api.multiblock.MultiblockPattern;
import com.murthinext.ae2pr.api.multiblock.RelativeDirection;
import com.murthinext.ae2pr.api.multiblock.StructurePredicate;
import com.murthinext.ae2pr.core.registry.MachinePartFacade;
import com.murthinext.ae2pr.core.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;

final class Structure extends AbstractStructureFacade {

    static final int CAVITY_BASE_Y_OFFSET = 2;
    static final int CAVITY_SIZE = 3;
    private static final int MIN_CASING_COUNT = 25;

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
                    StructurePredicate.casingWith(
                            ModBlocks.POTENTIAL_STORAGE_BLOCK.get(), MIN_CASING_COUNT, NETWORK_ACCESS))
            .where('G', StructurePredicate.blocks(ModBlocks.REINFORCED_GLASS.get()))
            .where(
                    'E',
                    StructurePredicate.blocks(
                            ModBlocks.STABLE_APPLIED_ENERGY_CELL.get(),
                            ModBlocks.SEQUENCE_FOLDING_APPLIED_ENERGY_CELL.get()))
            .build();

    static final Structure INSTANCE = new Structure();

    private Structure() {
        super(PATTERN, MachinePartFacade.POTENTIAL_STORAGE);
    }

    @Override
    public int maxRepeatSlices() {
        return AppliedEnergyBatteryStation.MAX_REPEAT_SLICES;
    }

    // 内部 3×3 底面空腔的世界坐标
    static List<BlockPos> cavityFloor(
            BlockPos controllerPos, Direction facing, boolean mirrorSide, boolean mirrorFront) {
        Direction back = RelativeDirection.BACK.getFacing(facing, Direction.UP, mirrorSide, mirrorFront);
        Direction right = RelativeDirection.RIGHT.getFacing(facing, Direction.UP, mirrorSide, mirrorFront);
        List<BlockPos> cells = new ArrayList<>(CAVITY_SIZE * CAVITY_SIZE);
        for (int row = 1; row <= CAVITY_SIZE; row++) {
            for (int col = -1; col <= 1; col++) {
                cells.add(controllerPos
                        .relative(Direction.UP, CAVITY_BASE_Y_OFFSET)
                        .relative(back, row)
                        .relative(right, col));
            }
        }
        return cells;
    }

    static AABB renderBoundingBox(
            BlockPos controllerPos, Direction facing, boolean mirrorSide, boolean mirrorFront, int repeatSlices) {
        int height = Math.max(1, repeatSlices) + CAVITY_BASE_Y_OFFSET + 1;
        Direction back = RelativeDirection.BACK.getFacing(facing, Direction.UP, mirrorSide, mirrorFront);
        Direction right = RelativeDirection.RIGHT.getFacing(facing, Direction.UP, mirrorSide, mirrorFront);
        BlockPos cornerA = controllerPos.relative(right, -2);
        BlockPos cornerB = controllerPos.relative(right, 2).relative(back, 4).above(height);
        int minX = Math.min(cornerA.getX(), cornerB.getX());
        int minY = Math.min(cornerA.getY(), cornerB.getY());
        int minZ = Math.min(cornerA.getZ(), cornerB.getZ());
        int maxX = Math.max(cornerA.getX(), cornerB.getX()) + 1;
        int maxY = Math.max(cornerA.getY(), cornerB.getY()) + 1;
        int maxZ = Math.max(cornerA.getZ(), cornerB.getZ()) + 1;
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }
}
