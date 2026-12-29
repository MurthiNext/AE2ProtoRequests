package com.murthinext.ae2pr.machine.integrated_mass_fabricator;

import com.murthinext.ae2pr.api.machine.multiblock.AbstractMultiblockControllerBlockEntity;
import com.murthinext.ae2pr.api.machine.multiblock.CoreRevealAnimator;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMachineDefinition;
import com.murthinext.ae2pr.api.multiblock.StructureResult;
import com.murthinext.ae2pr.core.registry.ModModules;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

final class Controller extends AbstractMultiblockControllerBlockEntity {

    private final CoreRevealAnimator coreAnimator = new CoreRevealAnimator();

    Controller(MultiblockMachineDefinition<Controller> definition, BlockPos pos, BlockState state) {
        super(definition, pos, state);
    }

    @Override
    protected void onStructureChanged(StructureResult result) {
        coreAnimator.onStructureChanged(level, isFormed(), result.formed());
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        coreAnimator.writeUpdateTag(tag, isFormed());
        return tag;
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        coreAnimator.load(tag, isFormed());
    }

    CoreRevealAnimator coreAnimator() {
        return coreAnimator;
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
