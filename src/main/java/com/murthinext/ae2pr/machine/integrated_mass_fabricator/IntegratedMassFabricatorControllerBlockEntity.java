package com.murthinext.ae2pr.machine.integrated_mass_fabricator;

import com.murthinext.ae2pr.api.machine.MultiblockMachineDefinition;
import com.murthinext.ae2pr.api.machine.multiblock.AbstractMultiblockControllerBlockEntity;
import com.murthinext.ae2pr.api.multiblock.StructureResult;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public final class IntegratedMassFabricatorControllerBlockEntity extends AbstractMultiblockControllerBlockEntity {

    static final int FIELD_REVEAL_TICKS = 20;
    private static final String FIELD_FORMED_AT = "fieldFormedAt";
    private static final long FIELD_NOT_FORMED = -2;
    private static final long FIELD_ALREADY_FORMED = -1;

    private long fieldFormedAt = FIELD_NOT_FORMED;

    public IntegratedMassFabricatorControllerBlockEntity(
            MultiblockMachineDefinition<IntegratedMassFabricatorControllerBlockEntity> definition,
            BlockPos pos,
            BlockState state) {
        super(definition, pos, state);
    }

    @Override
    protected void onStructureChanged(StructureResult result) {
        if (level != null && result.formed() != isFormed()) {
            fieldFormedAt = result.formed() ? level.getGameTime() : FIELD_NOT_FORMED;
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        tag.putLong(FIELD_FORMED_AT, isFormed() ? Math.max(fieldFormedAt, FIELD_ALREADY_FORMED) : FIELD_NOT_FORMED);
        return tag;
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        fieldFormedAt = tag.contains(FIELD_FORMED_AT) ? tag.getLong(FIELD_FORMED_AT) : FIELD_NOT_FORMED;
    }

    double fieldAnimationAge(float partialTick) {
        if (level == null) {
            return FIELD_REVEAL_TICKS;
        }
        if (fieldFormedAt == FIELD_NOT_FORMED) {
            return -1.0;
        }
        long start = fieldFormedAt == FIELD_ALREADY_FORMED ? -FIELD_REVEAL_TICKS : fieldFormedAt;
        return (level.getGameTime() - start) + (double) partialTick;
    }

    BlockPos floorCenter() {
        return IntegratedMassFabricatorStructure.floorCenter(worldPosition, getFacing(), mirrorFront);
    }

    @Override
    public AABB getRenderBoundingBox() {
        int radius = IntegratedMassFabricatorStructure.FIELD_WIDTH / 2;
        return new AABB(floorCenter())
                .inflate(radius, 0, radius)
                .expandTowards(0, IntegratedMassFabricatorStructure.PLANE_SEPARATION, 0);
    }
}
