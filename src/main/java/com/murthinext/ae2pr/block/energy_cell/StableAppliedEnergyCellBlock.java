package com.murthinext.ae2pr.block.energy_cell;

import appeng.block.AEBaseEntityBlock;
import appeng.block.networking.EnergyCellBlock;
import com.murthinext.ae2pr.api.wrench.WrenchTags;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.TierSortingRegistry;
import net.minecraftforge.common.ToolActions;

// 稳态应能元件方块：常规 1.6 GAE，蓄电站内 64 倍扩容，亚稳态时获得下界合金镐需求、强化深板岩硬度、禁扳手与强拆爆炸
public class StableAppliedEnergyCellBlock extends AEBaseEntityBlock<StableAppliedEnergyCellBlockEntity> {

    public static final int MAX_FULLNESS = EnergyCellBlock.MAX_FULLNESS;
    public static final IntegerProperty ENERGY_STORAGE = EnergyCellBlock.ENERGY_STORAGE;

    public static final double STANDARD_CAPACITY = 1_600_000_000.0;
    public static final int STATION_MULTIPLIER = 64;
    public static final double STATION_CAPACITY = STANDARD_CAPACITY * STATION_MULTIPLIER;
    public static final double CHARGE_RATE = 1_600_000.0;
    public static final int PRIORITY = 16_000;

    private static final float METASTABLE_HARDNESS = 55.0F;
    private static final float METASTABLE_EXPLOSION_RESISTANCE = 1200.0F;
    private static final float DETONATION_RADIUS = 2.0F;

    public StableAppliedEnergyCellBlock() {
        super(glassProps().noOcclusion());
        registerDefaultState(defaultBlockState().setValue(ENERGY_STORAGE, 0));
    }

    @Override
    public float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return isModelHidden(level, pos) ? 1.0F : super.getShadeBrightness(state, level, pos);
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return isModelHidden(level, pos) || super.propagatesSkylightDown(state, level, pos);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ENERGY_STORAGE);
    }

    @Override
    public void addToMainCreativeTab(CreativeModeTab.Output output) {
        super.addToMainCreativeTab(output);
        ItemStack charged = new ItemStack(this, 1);
        CompoundTag tag = charged.getOrCreateTag();
        tag.putDouble(StableAppliedEnergyCellBlockEntity.TAG_POWER, STANDARD_CAPACITY);
        tag.putDouble(StableAppliedEnergyCellBlockEntity.TAG_MAX_POWER, STANDARD_CAPACITY);
        output.accept(charged);
    }

    @Override
    public boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        StableAppliedEnergyCellBlockEntity cell = getBlockEntity(level, pos);
        if (cell != null) {
            double current = cell.getAECurrentPower();
            double max = cell.getAEMaxPower();
            double fillFactor = max > 0 ? Math.min(1.0, current / max) : 0.0;
            return Mth.floor(fillFactor * 14.0F) + (current > 0 ? 1 : 0);
        }
        return 0;
    }

    @Override
    public InteractionResult onActivated(
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            ItemStack heldItem,
            BlockHitResult hit) {
        if (isMetastable(level, pos) && heldItem.is(WrenchTags.WRENCH)) {
            return InteractionResult.FAIL;
        }
        return super.onActivated(level, pos, player, hand, heldItem, hit);
    }

    @Override
    public float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        if (!isMetastable(level, pos)) {
            return super.getDestroyProgress(state, player, level, pos);
        }
        boolean correct = hasNetheritePickaxe(player);
        float speed = player.getDigSpeed(state, pos);
        int divisor = correct ? 30 : 100;
        return speed / METASTABLE_HARDNESS / divisor;
    }

    @Override
    public boolean canHarvestBlock(BlockState state, BlockGetter level, BlockPos pos, Player player) {
        if (isMetastable(level, pos)) {
            return hasNetheritePickaxe(player);
        }
        return super.canHarvestBlock(state, level, pos, player);
    }

    @Override
    public float getExplosionResistance(BlockState state, BlockGetter level, BlockPos pos, Explosion explosion) {
        if (isMetastable(level, pos)) {
            return METASTABLE_EXPLOSION_RESISTANCE;
        }
        return super.getExplosionResistance(state, level, pos, explosion);
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide
                && level.getBlockEntity(pos) instanceof StableAppliedEnergyCellBlockEntity cell
                && cell.isMetastable()) {
            cell.detonate();
            explodeCell(level, pos);
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())
                && !level.isClientSide
                && level.getBlockEntity(pos) instanceof StableAppliedEnergyCellBlockEntity cell
                && cell.isMetastable()) {
            cell.detonate();
            explodeCell(level, pos);
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    private static void explodeCell(Level level, BlockPos pos) {
        level.explode(
                null,
                pos.getX() + 0.5,
                pos.getY() + 0.5,
                pos.getZ() + 0.5,
                DETONATION_RADIUS,
                Level.ExplosionInteraction.BLOCK);
    }

    private static boolean isMetastable(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof StableAppliedEnergyCellBlockEntity cell && cell.isMetastable();
    }

    private static boolean isModelHidden(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof StableAppliedEnergyCellBlockEntity cell && cell.isModelHidden();
    }

    private static boolean hasNetheritePickaxe(Player player) {
        ItemStack tool = player.getMainHandItem();
        if (tool.isEmpty() || !tool.canPerformAction(ToolActions.PICKAXE_DIG)) {
            return false;
        }
        if (tool.getItem() instanceof TieredItem tiered) {
            Tier tier = tiered.getTier();
            return tier == Tiers.NETHERITE
                    || TierSortingRegistry.getTiersLowerThan(tier).contains(Tiers.NETHERITE);
        }
        return false;
    }
}
