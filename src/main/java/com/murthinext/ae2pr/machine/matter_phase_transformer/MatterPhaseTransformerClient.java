package com.murthinext.ae2pr.machine.matter_phase_transformer;

import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.api.machine.multiblock.client.MultiblockModeButton;
import com.murthinext.ae2pr.client.MachineClients;
import com.murthinext.ae2pr.client.MachineClients.Style;
import com.murthinext.ae2pr.client.MachineProcessingSounds;
import com.murthinext.ae2pr.client.render.scene.FormedPreviewRenderer;
import com.murthinext.ae2pr.core.registry.ModGuide;
import java.util.Map;
import net.minecraftforge.client.event.EntityRenderersEvent;

public final class MatterPhaseTransformerClient {

    private MatterPhaseTransformerClient() {}

    public static void registerScreen() {
        MachineClients.registerDefaultScreen(
                MatterPhaseTransformer.registered(),
                Style.ember(ModGuide.MATTER_PHASE_TRANSFORMER_PAGE, 0xFFC46B)
                        .withModeIcons(Map.of(
                                OperatingMode.MELTING,
                                        new MultiblockModeButton.TextureIcon(Ids.of("textures/gui/melting.png")),
                                OperatingMode.MIXING,
                                        new MultiblockModeButton.TextureIcon(Ids.of("textures/gui/mixing.png")))),
                controller -> {
                    controller.clientTick();
                    MachineProcessingSounds.tick(controller, MachineProcessingSounds.Type.MATTER_PHASE_TRANSFORMER);
                });
    }

    public static void registerRenderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(MatterPhaseTransformer.registered().blockEntityType(), Renderer::new);
        FormedPreviewRenderer.register(MatterPhaseTransformer.definition().block(), Renderer.previewRenderer());
    }
}
