package com.murthinext.ae2pr.machine.crystal_workstation;

import com.murthinext.ae2pr.api.machine.MachineBlock;
import com.murthinext.ae2pr.api.machine.ModeMachineBlockEntity;
import com.murthinext.ae2pr.api.machine.MultiblockMachineDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

final class Controller extends ModeMachineBlockEntity<OperatingMode> {

    private static final float IDLE_TIDE = 0.6F;
    private float previousTide = IDLE_TIDE;
    private float tide = IDLE_TIDE;

    Controller(MultiblockMachineDefinition<Controller> definition, BlockPos pos, BlockState state) {
        super(definition, pos, state);
    }

    @Override
    public BlockPos getCorePos() {
        return Structure.corePos(worldPosition, getFacing(), isMirrorFront());
    }

    void tickTide() {
        previousTide = tide;
        float target = getBlockState().getValue(MachineBlock.RUNNING) ? 1 : IDLE_TIDE;
        tide = Mth.approach(tide, target, target > tide ? 0.05F : 0.028F);
    }

    float tideStrength(float partialTick) {
        return Mth.lerp(partialTick, previousTide, tide);
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(getCorePos()).inflate(5.0);
    }
}
