package com.murthinext.ae2pr.machine.mass_energy_conversion_tower;

import com.murthinext.ae2pr.api.machine.MachineStat;
import com.murthinext.ae2pr.api.machine.MachineStats;
import com.murthinext.ae2pr.api.machine.multiblock.AbstractMultiblockControllerBlockEntity;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMachineDefinition;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.MultiblockRecipe;
import com.murthinext.ae2pr.api.multiblock.StructureResult;
import com.murthinext.ae2pr.api.text.AmountText;
import com.murthinext.ae2pr.api.upgrade.FormulaUpgradeType;
import com.murthinext.ae2pr.api.util.EnergyAmount;
import com.murthinext.ae2pr.api.util.EnumUtils;
import com.murthinext.ae2pr.core.config.ExtraConfig;
import com.murthinext.ae2pr.core.registry.ModModules;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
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

    private final List<BlockPos> stateCells = new ArrayList<>();
    private CorePhase corePhase = CorePhase.UNFORMED;
    private long coreFormedAt;
    private float clientActiveBlend;
    private double lastBlendTime = -1.0;

    Controller(MultiblockMachineDefinition<Controller> definition, BlockPos pos, BlockState state) {
        super(definition, pos, state);
    }

    @Override
    protected double energyCost(Match match) {
        // 严格质能守恒：恒为配方单次能量 × 并行数，不受任何耗能倍率影响
        return EnergyAmount.clamp(match.recipe().getEnergyPerParallel() * match.parallel());
    }

    @Override
    public double getEnergyMultiplier() {
        return 1.0;
    }

    @Override
    protected MachineStats.EnergyMode energyStatMode() {
        return MachineStats.EnergyMode.CONSERVED;
    }

    @Override
    protected int capParallel(MultiblockRecipe recipe, int parallel) {
        double unitCost = recipe.getEnergyPerParallel();
        if (unitCost <= 0.0) {
            return parallel;
        }
        // 按当前网络可用电量自适应缩减并行数，避免高并行时因电量不足卡死
        double available = extractNetworkEnergy(EnergyAmount.clamp(unitCost * parallel), true);
        long affordable = (long) Math.floor(available / unitCost);
        return (int) Math.min(parallel, Math.max(0L, affordable));
    }

    @Override
    protected Error parallelShortageError() {
        return Error.POWER;
    }

    @Override
    protected long parallelBonus() {
        int tier = energyCoreTier();
        if (tier >= 3) {
            return ExtraConfig.MASS_ENERGY_CONVERSION_TOWER_STELLAR_CORE_PARALLEL;
        }
        if (tier == 2) {
            return ExtraConfig.MASS_ENERGY_CONVERSION_TOWER_HYPER_CORE_PARALLEL;
        }
        return 0L;
    }

    @Override
    protected void collectBaseStatSources(FormulaUpgradeType type, List<MachineStat.Source> sources) {
        if (type != FormulaUpgradeType.PARALLEL) {
            return;
        }
        long bonus = parallelBonus();
        if (bonus <= 0L) {
            return;
        }
        double base = cardParallelBase();
        double total = Math.min(Integer.MAX_VALUE, base + bonus);
        sources.add(new MachineStat.Source(
                Component.translatable(
                        "gui.ae2pr.multiblock.data.modules",
                        Component.translatable(ModModules.ENERGY_CORE.translationKey()),
                        AmountText.exact(modules.count(ModModules.ENERGY_CORE))),
                base,
                total));
    }

    @Override
    protected void onPartsCleared() {
        stateCells.clear();
    }

    @Override
    protected void collectExtraPart(BlockPos pos, @Nullable BlockEntity blockEntity) {
        if (level != null && Structure.isStateBlock(level.getBlockState(pos))) {
            stateCells.add(pos.immutable());
        }
    }

    @Override
    protected void onControllerStateChanged(boolean formed, boolean running) {
        if (level == null || level.isClientSide) {
            return;
        }
        for (BlockPos pos : stateCells) {
            Structure.updateBlockState(level, pos, formed, running);
        }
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

    float smoothActiveBlend(double time) {
        float target = isRunning() ? 1.0F : 0.0F;
        if (lastBlendTime < 0.0 || time < lastBlendTime) {
            clientActiveBlend = target;
            lastBlendTime = time;
            return clientActiveBlend;
        }
        double delta = Math.min(2.0, time - lastBlendTime);
        lastBlendTime = time;
        float step = (float) (delta * 0.14);
        clientActiveBlend = Mth.approach(clientActiveBlend, target, step);
        return clientActiveBlend;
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
