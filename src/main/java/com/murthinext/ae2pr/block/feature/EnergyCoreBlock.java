package com.murthinext.ae2pr.block.feature;

import com.murthinext.ae2pr.api.def.DisassemblableBlock;
import com.murthinext.ae2pr.api.machine.DataStat;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockBonus;
import com.murthinext.ae2pr.api.multiblock.module.ModuleDefinition;
import com.murthinext.ae2pr.api.multiblock.module.ModuleProvider;
import com.murthinext.ae2pr.api.text.AmountText;
import com.murthinext.ae2pr.core.registry.ModModules;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public class EnergyCoreBlock extends DisassemblableBlock implements ModuleProvider {

    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    public static final BooleanProperty PHASE_HIDDEN = BooleanProperty.create("phase_hidden");

    public enum Tier {
        HIGH(1),
        HYPER(2),
        STELLAR(3);

        private final int level;

        Tier(int level) {
            this.level = level;
        }

        public int level() {
            return level;
        }
    }

    private final Tier tier;
    private final ModuleDefinition module;

    public EnergyCoreBlock(Tier tier, Properties properties) {
        super(properties.lightLevel(state -> state.getValue(LIT) || state.getValue(ACTIVE) ? 15 : 0));
        this.tier = tier;
        this.module = ModuleDefinition.of(ModModules.ENERGY_CORE, tier.level());
        registerDefaultState(stateDefinition
                .any()
                .setValue(LIT, false)
                .setValue(ACTIVE, false)
                .setValue(PHASE_HIDDEN, false));
    }

    public Tier tier() {
        return tier;
    }

    @Override
    public ModuleDefinition moduleDefinition() {
        return module;
    }

    public static boolean isCore(BlockState state) {
        return state.getBlock() instanceof EnergyCoreBlock;
    }

    public static MultiblockBonus parallelTierBonus(double multiplierPerTier) {
        return MultiblockBonus.moduleLevelExponential(
                        DataStat.PARALLEL, ModModules.ENERGY_CORE, Tier.HIGH.level(), multiplierPerTier)
                .withTooltip(() -> Component.translatable(
                                "tooltip.ae2pr.multiblock.energy_core_parallel_bonus",
                                Component.literal(AmountText.exact(1)).withStyle(ChatFormatting.WHITE),
                                Component.literal("×" + AmountText.stat(multiplierPerTier))
                                        .withStyle(ChatFormatting.WHITE))
                        .withStyle(ChatFormatting.GRAY));
    }

    public static boolean isHidden(BlockState state) {
        return isCore(state) && state.getValue(PHASE_HIDDEN);
    }

    public static void setActive(Level level, BlockPos pos, boolean active) {
        BlockState state = level.getBlockState(pos);
        if (isCore(state) && state.getValue(ACTIVE) != active) {
            level.setBlock(pos, state.setValue(ACTIVE, active), Block.UPDATE_ALL);
        }
    }

    public static void setHidden(Level level, BlockPos pos, boolean hidden) {
        BlockState state = level.getBlockState(pos);
        if (isCore(state) && state.getValue(PHASE_HIDDEN) != hidden) {
            level.setBlock(pos, state.setValue(PHASE_HIDDEN, hidden), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT, ACTIVE, PHASE_HIDDEN);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return state.getValue(PHASE_HIDDEN) ? RenderShape.INVISIBLE : super.getRenderShape(state);
    }

    @Override
    public VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(PHASE_HIDDEN) ? Shapes.empty() : super.getOcclusionShape(state, level, pos);
    }

    @Override
    public void appendHoverText(
            ItemStack stack, @Nullable BlockGetter level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.ae2pr.energy_core.tier", AmountText.exact(tier.level())));
    }
}
