package com.murthinext.ae2pr.machine.integrated_mass_fabricator;

import com.murthinext.ae2pr.client.MachineClients;
import com.murthinext.ae2pr.client.MachineClients.Style;
import com.murthinext.ae2pr.client.render.scene.FormedPreviewRenderer;
import com.murthinext.ae2pr.core.registry.ModGuide;
import net.minecraftforge.client.event.EntityRenderersEvent;

public final class IntegratedMassFabricatorClient {

    private IntegratedMassFabricatorClient() {}

    public static void registerScreen() {
        MachineClients.registerDefaultScreen(
                IntegratedMassFabricator.registered(),
                Style.crystal(ModGuide.INTEGRATED_MASS_FABRICATOR_PAGE, 0xCDA6F0),
                controller -> {});
    }

    public static void registerRenderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(IntegratedMassFabricator.registered().blockEntityType(), Renderer::new);
        FormedPreviewRenderer.register(IntegratedMassFabricator.definition().block(), Renderer.previewRenderer());
    }
}
