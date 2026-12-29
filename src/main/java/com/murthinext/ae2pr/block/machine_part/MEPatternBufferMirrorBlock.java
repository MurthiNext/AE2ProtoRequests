package com.murthinext.ae2pr.block.machine_part;

import static com.murthinext.ae2pr.block.machine_part.MachinePartBlock.DEFAULT_STYLE;
import static com.murthinext.ae2pr.block.machine_part.MachinePartBlock.FACING;
import static com.murthinext.ae2pr.block.machine_part.MachinePartBlock.FORMED;
import static com.murthinext.ae2pr.block.machine_part.MachinePartBlock.STYLE;

import appeng.api.implementations.items.IMemoryCard;
import appeng.api.implementations.items.MemoryCardMessages;
import appeng.util.InteractionUtil;
import com.murthinext.ae2pr.api.def.BlockProperties;
import com.murthinext.ae2pr.api.wrench.WrenchTags;
import com.murthinext.ae2pr.api.wrench.Wrenchable;
import com.murthinext.ae2pr.core.registry.ModBlockEntities;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

public final class MEPatternBufferMirrorBlock extends Block implements EntityBlock, Wrenchable {

    public MEPatternBufferMirrorBlock() {
        super(BlockProperties.metal(MapColor.METAL));
        registerDefaultState(stateDefinition
                .any()
                .setValue(FACING, Direction.NORTH)
                .setValue(FORMED, false)
                .setValue(STYLE, DEFAULT_STYLE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FORMED, STYLE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState()
                .setValue(FACING, context.getNearestLookingDirection().getOpposite());
    }

    @Override
    public DirectionProperty wrenchFacing() {
        return FACING;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MEPatternBufferMirrorBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != ModBlockEntities.ME_PATTERN_BUFFER_MIRROR.get()) {
            return null;
        }
        return (tickLevel, pos, tickState, entity) -> {
            if (entity instanceof MEPatternBufferMirrorBlockEntity mirror) {
                mirror.serverTick();
            }
        };
    }

    @Override
    public InteractionResult use(
            BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        if (held.is(WrenchTags.WRENCH)) {
            return InteractionResult.PASS;
        }
        if (held.getItem() instanceof IMemoryCard card) {
            return handleMemoryCard(level, pos, player, held, card);
        }
        if (!level.isClientSide
                && player instanceof ServerPlayer serverPlayer
                && level.getBlockEntity(pos) instanceof MEPatternBufferMirrorBlockEntity mirror) {
            NetworkHooks.openScreen(
                    serverPlayer,
                    new SimpleMenuProvider(
                            (id, inventory, owner) -> new MEPatternBufferMenu(id, inventory, pos, mirror), getName()),
                    buf -> MEPatternBufferMenu.writeOpenData(buf, pos, mirror));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private InteractionResult handleMemoryCard(
            Level level, BlockPos pos, Player player, ItemStack stack, IMemoryCard card) {
        if (!(level.getBlockEntity(pos) instanceof MEPatternBufferMirrorBlockEntity mirror)) {
            return InteractionResult.PASS;
        }
        if (InteractionUtil.isInAlternateUseMode(player)) {
            if (!level.isClientSide) {
                GlobalPos bound = mirror.boundMasterPos();
                if (bound == null) {
                    card.notifyUser(player, MemoryCardMessages.INVALID_MACHINE);
                } else {
                    PatternBufferLink.saveToCard(card, stack, player, bound);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!level.isClientSide) {
            if (PatternBufferLink.isBlank(card, stack)) {
                mirror.unbind();
                card.notifyUser(player, MemoryCardMessages.SETTINGS_RESET);
            } else {
                GlobalPos target = PatternBufferLink.readFromCard(card, stack);
                if (target == null || !mirror.bindTo(target)) {
                    card.notifyUser(player, MemoryCardMessages.INVALID_MACHINE);
                } else {
                    card.notifyUser(player, MemoryCardMessages.SETTINGS_LOADED);
                }
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())
                && level.getBlockEntity(pos) instanceof MEPatternBufferMirrorBlockEntity mirror) {
            mirror.dropBufferedSlots();
            mirror.unregisterFromIndex();
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    public void appendHoverText(
            ItemStack stack, @Nullable BlockGetter level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.ae2pr.me_pattern_buffer_mirror"));
    }
}
