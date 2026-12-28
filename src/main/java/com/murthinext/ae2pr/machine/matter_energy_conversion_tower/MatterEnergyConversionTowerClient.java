package com.murthinext.ae2pr.machine.matter_energy_conversion_tower;

import com.murthinext.ae2pr.client.MachineClients;
import com.murthinext.ae2pr.client.MachineClients.Style;
import com.murthinext.ae2pr.client.render.scene.FormedPreviewRenderer;
import com.murthinext.ae2pr.core.registry.ModGuide;
import net.minecraftforge.client.event.EntityRenderersEvent;

public final class MatterEnergyConversionTowerClient {

    private MatterEnergyConversionTowerClient() {}

    public static void registerScreen() {
        MachineClients.registerDefaultScreen(
                MatterEnergyConversionTower.registered(),
                Style.crystal(ModGuide.MATTER_ENERGY_CONVERSION_TOWER_PAGE, 0xB8C4FF),
                controller -> {});
    }

    public static void registerRenderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(
                MatterEnergyConversionTower.registered().blockEntityType(), Renderer::new);
        FormedPreviewRenderer.register(MatterEnergyConversionTower.definition().block(), Renderer.previewRenderer());
    }
}
