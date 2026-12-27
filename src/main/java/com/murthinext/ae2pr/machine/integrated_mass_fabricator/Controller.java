package com.murthinext.ae2pr.machine.integrated_mass_fabricator;

import com.murthinext.ae2pr.api.machine.multiblock.AbstractMultiblockControllerBlockEntity;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockControllerBlock;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMachineDefinition;
import com.murthinext.ae2pr.api.multiblock.StructureResult;
import com.murthinext.ae2pr.api.util.EnumUtils;
import com.murthinext.ae2pr.core.registry.ModModules;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

final class Controller extends AbstractMultiblockControllerBlockEntity {

    static final int REVEAL_TICKS = 20;
    private static final String CORE_PHASE_ID = "corePhase";
    private static final String CORE_FORMED_AT = "coreFormedAt";

    private enum CorePhase {
        UNFORMED,
        ALREADY_FORMED,
        REVEALING;

        @Nullable
        static CorePhase byName(String name) {
            return EnumUtils.byNameOrNull(CorePhase.class, name);
        }
    }

    private CorePhase corePhase = CorePhase.UNFORMED;
    private long coreFormedAt;
    private float clientActiveBlend;
    private double clientSpinTime;
    private double lastBlendTime = -1.0;

    Controller(MultiblockMachineDefinition<Controller> definition, BlockPos pos, BlockState state) {
        super(definition, pos, state);
    }

    @Override
    protected void onStructureChanged(StructureResult result) {
        if (level != null && result.formed() != isFormed()) {
            if (result.formed()) {
                corePhase = CorePhase.REVEALING;
                coreFormedAt = level.getGameTime();
            } else {
                corePhase = CorePhase.UNFORMED;
                coreFormedAt = 0L;
            }
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        CorePhase phase = syncedPhase();
        tag.putString(CORE_PHASE_ID, phase.name());
        if (phase == CorePhase.REVEALING) {
            tag.putLong(CORE_FORMED_AT, coreFormedAt);
        }
        return tag;
    }

    private CorePhase syncedPhase() {
        if (!isFormed()) {
            return CorePhase.UNFORMED;
        }
        return corePhase == CorePhase.REVEALING ? CorePhase.REVEALING : CorePhase.ALREADY_FORMED;
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        CorePhase phase =
                tag.contains(CORE_PHASE_ID, Tag.TAG_STRING) ? CorePhase.byName(tag.getString(CORE_PHASE_ID)) : null;
        if (phase == CorePhase.REVEALING
                && tag.contains(CORE_FORMED_AT, Tag.TAG_LONG)
                && tag.getLong(CORE_FORMED_AT) >= 0L) {
            corePhase = CorePhase.REVEALING;
            coreFormedAt = tag.getLong(CORE_FORMED_AT);
            return;
        }
        if (phase == CorePhase.UNFORMED || phase == CorePhase.ALREADY_FORMED) {
            corePhase = phase;
            coreFormedAt = 0L;
            return;
        }
        corePhase = isFormed() ? CorePhase.ALREADY_FORMED : CorePhase.UNFORMED;
        coreFormedAt = 0L;
    }

    double coreAnimationAge(float partialTick) {
        if (level == null) {
            return REVEAL_TICKS;
        }
        return switch (corePhase) {
            case UNFORMED -> -1.0;
            case ALREADY_FORMED -> (level.getGameTime() + REVEAL_TICKS) + (double) partialTick;
            case REVEALING -> (level.getGameTime() - coreFormedAt) + (double) partialTick;
        };
    }

    void advanceClientAnimation(double time) {
        boolean running = isFormed() && getBlockState().getValue(MultiblockControllerBlock.RUNNING);
        float target = running ? 1.0F : 0.0F;
        if (lastBlendTime < 0.0 || time < lastBlendTime) {
            clientActiveBlend = target;
            clientSpinTime = time % 10000.0;
            lastBlendTime = time;
            return;
        }
        double delta = Math.min(2.0, time - lastBlendTime);
        lastBlendTime = time;
        clientActiveBlend = Mth.approach(clientActiveBlend, target, (float) (delta * 0.09));
        clientSpinTime += delta * (1.0 + clientActiveBlend * 1.45);
    }

    float activeBlend() {
        return clientActiveBlend;
    }

    double spinTime() {
        return clientSpinTime;
    }

    int energyCoreTier() {
        return Math.max(1, modules.level(ModModules.ENERGY_CORE));
    }

    BlockPos coreCenter() {
        return Structure.coreCenter(worldPosition, getFacing(), mirror.front());
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(coreCenter()).inflate(Structure.RADIUS);
    }
}
