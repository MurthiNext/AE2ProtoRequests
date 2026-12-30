package com.murthinext.ae2pr.machine.matter_energy_conversion_tower;

import com.murthinext.ae2pr.api.machine.multiblock.AbstractMultiblockControllerBlockEntity;
import com.murthinext.ae2pr.api.machine.multiblock.CoreRevealAnimator;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMachineDefinition;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.MultiblockRecipe;
import com.murthinext.ae2pr.api.multiblock.StructureResult;
import com.murthinext.ae2pr.api.util.MathUtils;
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
    protected double energyCost(Match match) {
        // 严格质能守恒：恒为配方单次能量 × 并行数，不受任何耗能倍率影响
        return MathUtils.clamp(match.recipe().getEnergyPerParallel() * match.parallel(), 0.0D, (double) Long.MAX_VALUE);
    }

    @Override
    public double getEnergyMultiplier() {
        return 1.0;
    }

    @Override
    protected int capParallel(MultiblockRecipe recipe, int parallel) {
        double unitCost = recipe.getEnergyPerParallel();
        if (unitCost <= 0.0) {
            return parallel;
        }
        // 按当前网络可用电量自适应缩减并行数，避免高并行时因电量不足卡死
        double available =
                extractNetworkEnergy(MathUtils.clamp(unitCost * parallel, 0.0D, (double) Long.MAX_VALUE), true);
        long affordable = (long) Math.floor(available / unitCost);
        return (int) MathUtils.clamp(affordable, 0L, parallel);
    }

    @Override
    protected Error parallelShortageError() {
        return Error.POWER;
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
        return new AABB(coreCenter()).inflate(Structure.RADIUS + 1.0, 7.0, Structure.RADIUS + 1.0);
    }
}
