package com.murthinext.ae2pr.item.proto_terminal.multiblock;

import com.murthinext.ae2pr.api.machine.multiblock.MultiblockControllerBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.eventbus.api.IEventBus;

// 源始终端多方块辅助子域统一出口
public final class MultiblockSupport {

    private MultiblockSupport() {}

    public static void assemble(
            ServerPlayer player, BlockPos controllerPos, MultiblockControllerBlock<?> machine, InteractionHand hand) {
        Assembler.assemble(player, controllerPos, machine, hand);
    }

    @OnlyIn(Dist.CLIENT)
    public static void registerClientEvents(IEventBus forgeBus) {
        forgeBus.addListener(StructureInspector::onClientTick);
        forgeBus.addListener(StructureInspector::onRenderLevel);
    }

    @OnlyIn(Dist.CLIENT)
    public static void toggleInspector(BlockPos pos) {
        StructureInspector.toggle(pos);
    }

    @OnlyIn(Dist.CLIENT)
    public static void refreshInspector(BlockPos pos) {
        StructureInspector.refreshIfInspecting(pos);
    }

    @OnlyIn(Dist.CLIENT)
    public static void clearInspector() {
        StructureInspector.clear();
    }

    @OnlyIn(Dist.CLIENT)
    public static void invalidateInspectorMesh() {
        StructureInspector.invalidateMesh();
    }
}
