package com.murthinext.ae2pr.item.proto_terminal;

import com.murthinext.ae2pr.api.ClientHooks;
import com.murthinext.ae2pr.api.machine.multiblock.AbstractMultiblockControllerBlockEntity;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockControllerBlock;
import com.murthinext.ae2pr.item.proto_terminal.multiblock.Assembler;
import com.murthinext.ae2pr.item.proto_terminal.multiblock.StructureInspector;
import com.murthinext.ae2pr.item.proto_terminal.screen.TerminalScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public class ProtoTerminalItem extends Item {

    public ProtoTerminalItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide) {
            ClientHooks.run(() -> TerminalScreen::open);
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    // 右键多方块主机切换结构浮空信息与半透明预览；Shift+右键自动补齐结构
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Player player = context.getPlayer();
        BlockPos pos = context.getClickedPos();
        BlockState state = context.getLevel().getBlockState(pos);
        if (player == null || !(state.getBlock() instanceof MultiblockControllerBlock<?> machine)) {
            return InteractionResult.PASS;
        }
        if (player.isShiftKeyDown()) {
            if (context.getLevel().isClientSide) {
                ClientHooks.run(() -> () -> StructureInspector.refreshIfInspecting(pos));
                return InteractionResult.SUCCESS;
            }
            if (player instanceof ServerPlayer serverPlayer) {
                Assembler.assemble(serverPlayer, pos, machine, context.getHand());
            }
            return InteractionResult.CONSUME;
        }
        if (context.getLevel().isClientSide) {
            ClientHooks.run(() -> () -> StructureInspector.toggle(pos));
            return InteractionResult.SUCCESS;
        }
        if (context.getLevel().getBlockEntity(pos) instanceof AbstractMultiblockControllerBlockEntity controller) {
            controller.validateStructure();
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getLevel().isClientSide) {
            ClientHooks.run(() -> TerminalScreen::open);
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }
}
