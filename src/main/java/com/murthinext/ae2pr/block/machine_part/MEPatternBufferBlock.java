package com.murthinext.ae2pr.block.machine_part;

import appeng.api.implementations.items.IMemoryCard;
import appeng.util.InteractionUtil;
import com.murthinext.ae2pr.api.def.BlockProperties;
import com.murthinext.ae2pr.api.machine.multiblock.port.HatchDescriptor;
import com.murthinext.ae2pr.api.machine.multiblock.port.HatchKind;
import com.murthinext.ae2pr.api.wrench.WrenchTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.network.NetworkHooks;

public final class MEPatternBufferBlock extends AbstractHatchBlock {

    private static final HatchDescriptor DESCRIPTOR =
            HatchDescriptor.allowed(HatchKind.ADVANCED, "tooltip.ae2pr.me_pattern_buffer");

    public MEPatternBufferBlock() {
        super(BlockProperties.metal(MapColor.METAL));
    }

    @Override
    public HatchDescriptor descriptor() {
        return DESCRIPTOR;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MEPatternBufferBlockEntity(pos, state);
    }

    @Override
    public InteractionResult use(
            BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        if (held.is(WrenchTags.WRENCH)) {
            return InteractionResult.PASS;
        }
        if (held.getItem() instanceof IMemoryCard card && InteractionUtil.isInAlternateUseMode(player)) {
            if (!level.isClientSide && level.getBlockEntity(pos) instanceof MEPatternBufferBlockEntity) {
                PatternBufferLink.saveToCard(card, held, player, GlobalPos.of(level.dimension(), pos));
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!level.isClientSide
                && player instanceof ServerPlayer serverPlayer
                && level.getBlockEntity(pos) instanceof MEPatternBufferBlockEntity buffer) {
            NetworkHooks.openScreen(
                    serverPlayer,
                    new SimpleMenuProvider(
                            (id, inventory, owner) -> new MEPatternBufferMenu(id, inventory, pos, buffer), getName()),
                    buf -> MEPatternBufferMenu.writeOpenData(buf, pos, buffer));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof MEPatternBufferBlockEntity buffer) {
            buffer.onBlockRemoved();
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }
}
