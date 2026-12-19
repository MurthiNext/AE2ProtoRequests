package com.murthinext.ae2pr.machine.integrated_mass_fabricator;

import com.murthinext.ae2pr.api.machine.multiblock.AbstractMultiblockControllerBlockEntity;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMachineDefinition;
import com.murthinext.ae2pr.api.multiblock.StructureResult;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

final class Controller extends AbstractMultiblockControllerBlockEntity {

    static final int FIELD_REVEAL_TICKS = 20;
    private static final String FIELD_PHASE_ID = "fieldPhase";
    private static final String FIELD_FORMED_AT = "fieldFormedAt";

    private enum FieldPhase {
        UNFORMED,
        ALREADY_FORMED,
        REVEALING;

        static FieldPhase byName(String name) {
            for (FieldPhase phase : values()) {
                if (phase.name().equals(name)) {
                    return phase;
                }
            }
            return null;
        }
    }

    private FieldPhase fieldPhase = FieldPhase.UNFORMED;
    private long fieldFormedAt;

    Controller(MultiblockMachineDefinition<Controller> definition, BlockPos pos, BlockState state) {
        super(definition, pos, state);
    }

    @Override
    protected void onStructureChanged(StructureResult result) {
        if (level != null && result.formed() != isFormed()) {
            if (result.formed()) {
                fieldPhase = FieldPhase.REVEALING;
                fieldFormedAt = level.getGameTime();
            } else {
                fieldPhase = FieldPhase.UNFORMED;
                fieldFormedAt = 0L;
            }
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        FieldPhase phase = syncedPhase();
        tag.putString(FIELD_PHASE_ID, phase.name());
        if (phase == FieldPhase.REVEALING) {
            tag.putLong(FIELD_FORMED_AT, fieldFormedAt);
        }
        return tag;
    }

    // 按方块成型状态校正同步给客户端的阶段，避免跨存档缺省状态在已成型机器上丢失力场
    private FieldPhase syncedPhase() {
        if (!isFormed()) {
            return FieldPhase.UNFORMED;
        }
        return fieldPhase == FieldPhase.REVEALING ? FieldPhase.REVEALING : FieldPhase.ALREADY_FORMED;
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        FieldPhase phase = tag.contains(FIELD_PHASE_ID, Tag.TAG_STRING)
                ? FieldPhase.byName(tag.getString(FIELD_PHASE_ID))
                : null;
        if (phase == FieldPhase.REVEALING
                && tag.contains(FIELD_FORMED_AT, Tag.TAG_LONG)
                && tag.getLong(FIELD_FORMED_AT) >= 0L) {
            fieldPhase = FieldPhase.REVEALING;
            fieldFormedAt = tag.getLong(FIELD_FORMED_AT);
            return;
        }
        if (phase == FieldPhase.UNFORMED || phase == FieldPhase.ALREADY_FORMED) {
            fieldPhase = phase;
            fieldFormedAt = 0L;
            return;
        }
        // 缺省或非法的揭示阶段按当前成型状态兜底，避免已成型机器丢失力场
        fieldPhase = isFormed() ? FieldPhase.ALREADY_FORMED : FieldPhase.UNFORMED;
        fieldFormedAt = 0L;
    }

    double fieldAnimationAge(float partialTick) {
        if (level == null) {
            return FIELD_REVEAL_TICKS;
        }
        return switch (fieldPhase) {
            case UNFORMED -> -1.0;
            case ALREADY_FORMED -> (level.getGameTime() + FIELD_REVEAL_TICKS) + (double) partialTick;
            case REVEALING -> (level.getGameTime() - fieldFormedAt) + (double) partialTick;
        };
    }

    BlockPos floorCenter() {
        return Structure.floorCenter(worldPosition, getFacing(), mirror.front());
    }

    @Override
    public AABB getRenderBoundingBox() {
        int radius = Structure.FIELD_WIDTH / 2;
        return new AABB(floorCenter()).inflate(radius, 0, radius).expandTowards(0, Structure.PLANE_SEPARATION, 0);
    }
}
