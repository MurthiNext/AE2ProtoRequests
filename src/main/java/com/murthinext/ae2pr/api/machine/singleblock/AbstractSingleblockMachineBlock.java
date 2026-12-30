package com.murthinext.ae2pr.api.machine.singleblock;

import appeng.api.orientation.IOrientationStrategy;
import appeng.api.orientation.OrientationStrategies;
import appeng.api.util.DimensionalBlockPos;
import appeng.block.AEBaseEntityBlock;
import appeng.util.InteractionUtil;
import appeng.util.Platform;
import com.murthinext.ae2pr.api.util.TextUtils;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

public abstract class AbstractSingleblockMachineBlock<E extends AbstractSingleblockMachineBlockEntity>
        extends AEBaseEntityBlock<E> {

    private final SingleblockMachineDefinition<E> definition;

    protected AbstractSingleblockMachineBlock(SingleblockMachineDefinition<E> definition) {
        super(definition.properties());
        this.definition = definition;
    }

    public SingleblockMachineDefinition<E> definition() {
        return definition;
    }

    @Override
    public IOrientationStrategy getOrientationStrategy() {
        return OrientationStrategies.horizontalFacing();
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        IOrientationStrategy strategy = getOrientationStrategy();
        return strategy.setFacing(state, rotation.rotate(strategy.getFacing(state)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        IOrientationStrategy strategy = getOrientationStrategy();
        return state.rotate(mirror.getRotation(strategy.getFacing(state)));
    }

    @Override
    public InteractionResult onActivated(
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            @Nullable ItemStack heldItem,
            BlockHitResult hit) {
        if (InteractionUtil.isInAlternateUseMode(player)) {
            return InteractionResult.PASS;
        }
        if (heldItem != null && InteractionUtil.canWrenchRotate(heldItem)) {
            return tryRotateHorizontally(level, pos, player);
        }
        E machine = getBlockEntity(level, pos);
        if (machine == null) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            NetworkHooks.openScreen(
                    serverPlayer,
                    new SimpleMenuProvider(
                            (id, inventory, p) -> definition.createMenu(id, inventory, machine),
                            machine.getDisplayName()),
                    buffer -> buffer.writeBlockPos(pos));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    // AE2 原生 WrenchHook 仅在点击顶/底面时旋转水平朝向方块，此处补全点击侧面的顺时针旋转
    private InteractionResult tryRotateHorizontally(Level level, BlockPos pos, Player player) {
        BlockState state = level.getBlockState(pos);
        IOrientationStrategy strategy = getOrientationStrategy();
        if (!strategy.allowsPlayerRotation()
                || !strategy.getProperties().contains(BlockStateProperties.HORIZONTAL_FACING)) {
            return InteractionResult.PASS;
        }
        Direction facing = strategy.getFacing(state);
        BlockState rotated = strategy.setFacing(state, facing.getClockWise());
        if (rotated == state || !rotated.canSurvive(level, pos)) {
            return InteractionResult.PASS;
        }
        if (!Platform.hasPermissions(new DimensionalBlockPos(level, pos), player)) {
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide) {
            level.setBlockAndUpdate(pos, rotated);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(
            ItemStack stack, @Nullable BlockGetter level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.translatable(TextUtils.translationKey("tooltip", "ae2pr", definition.id(), "desc")));
    }
}
