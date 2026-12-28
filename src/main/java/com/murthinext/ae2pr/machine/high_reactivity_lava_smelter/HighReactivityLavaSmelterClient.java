package com.murthinext.ae2pr.machine.high_reactivity_lava_smelter;

import com.murthinext.ae2pr.api.machine.multiblock.MultiblockControllerBlock;
import com.murthinext.ae2pr.client.MachineClients;
import com.murthinext.ae2pr.client.MachineClients.Style;
import com.murthinext.ae2pr.client.MachineProcessingSounds;
import com.murthinext.ae2pr.client.render.scene.FormedPreviewRenderer;
import com.murthinext.ae2pr.core.registry.ModGuide;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.event.EntityRenderersEvent;

public final class HighReactivityLavaSmelterClient {

    private static final float SMOKE_CHANCE = 0.25F;
    private static final double SMOKE_SPREAD = 0.35;
    private static final double SMOKE_SPEED_Y = 0.07;

    private HighReactivityLavaSmelterClient() {}

    public static void registerScreen() {
        MachineClients.registerScreen(
                HighReactivityLavaSmelter.registered(),
                Style.ember(ModGuide.HIGH_REACTIVITY_LAVA_SMELTER_PAGE, 0xFFC46B),
                Menu.TYPE,
                Screen::new,
                controller -> {
                    MachineProcessingSounds.tick(controller, MachineProcessingSounds.Type.HIGH_REACTIVITY_LAVA_SMELTER);
                    spawnChimneySmoke(controller);
                });
    }

    public static void registerRenderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(HighReactivityLavaSmelter.registered().blockEntityType(), Renderer::new);
        FormedPreviewRenderer.register(HighReactivityLavaSmelter.definition().block(), Renderer::renderPreview);
    }

    private static void spawnChimneySmoke(Controller controller) {
        Level level = controller.getLevel();
        BlockState state = controller.getBlockState();
        if (level == null
                || !state.getValue(MultiblockControllerBlock.FORMED)
                || !state.getValue(MultiblockControllerBlock.RUNNING)) {
            return;
        }
        RandomSource random = level.random;
        if (random.nextFloat() >= SMOKE_CHANCE) {
            return;
        }
        BlockPos chimney = Structure.chimneyTopPos(
                controller.getBlockPos(),
                state.getValue(MultiblockControllerBlock.FACING),
                controller.isMirrorSide(),
                controller.isMirrorFront());
        BlockPos above = chimney.above();
        if (level.getBlockState(above).isSolidRender(level, above)) {
            return;
        }
        double x = chimney.getX() + 0.5 + (random.nextDouble() - 0.5) * SMOKE_SPREAD;
        double y = chimney.getY() + 1.05 + random.nextDouble() * 0.15;
        double z = chimney.getZ() + 0.5 + (random.nextDouble() - 0.5) * SMOKE_SPREAD;
        level.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, true, x, y, z, 0.0, SMOKE_SPEED_Y, 0.0);
    }
}
