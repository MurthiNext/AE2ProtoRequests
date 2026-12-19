package com.murthinext.ae2pr.machine.matter_phase_transformer;

import com.murthinext.ae2pr.api.machine.multiblock.AbstractModeMultiblockControllerBlockEntity;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockControllerBlock;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMachineDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.fluids.FluidStack;

final class Controller extends AbstractModeMultiblockControllerBlockEntity<OperatingMode> {

    private final Animation animation = new Animation();
    private FluidStack melt = FluidStack.EMPTY;
    private boolean refreshMelt = true;

    Controller(MultiblockMachineDefinition<Controller> definition, BlockPos pos, BlockState state) {
        super(definition, pos, state);
    }

    @Override
    public BlockPos getCorePos() {
        return Structure.corePos(worldPosition, getFacing(), mirror.front());
    }

    @Override
    public AABB getRenderBoundingBox() {
        BlockPos core = getCorePos();
        return new AABB(core.offset(0, Structure.COLLECTOR_Y, 0), core.offset(1, Structure.EMITTER_Y, 1));
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        refreshMelt = true;
    }

    void clientTick() {
        boolean formed = isFormed();
        animation.tick(formed, getBlockState().getValue(MultiblockControllerBlock.RUNNING));
        if (!formed) {
            melt = FluidStack.EMPTY;
            refreshMelt = true;
        } else if (refreshMelt && isBusy()) {
            melt = getJobFluid();
            refreshMelt = melt.isEmpty();
        }
    }

    Animation animation() {
        return animation;
    }

    FluidStack melt() {
        return melt;
    }
}
