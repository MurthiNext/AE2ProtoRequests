package com.murthinext.ae2pr.machine.mass_energy_conversion_tower;

import com.murthinext.ae2pr.client.MachineClients;
import com.murthinext.ae2pr.client.MachineClients.Style;
import com.murthinext.ae2pr.client.render.scene.FormedPreviewRenderer;
import com.murthinext.ae2pr.core.registry.ModGuide;
import net.minecraftforge.client.event.EntityRenderersEvent;

public final class MassEnergyConversionTowerClient {

    private MassEnergyConversionTowerClient() {}

    public static void registerScreen() {
        MachineClients.registerDefaultScreen(
                MassEnergyConversionTower.registered(),
                Style.crystal(ModGuide.MASS_ENERGY_CONVERSION_TOWER_PAGE, 0xB8C4FF),
                controller -> {});
    }

    public static void registerRenderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(MassEnergyConversionTower.registered().blockEntityType(), Renderer::new);
        FormedPreviewRenderer.register(MassEnergyConversionTower.definition().block(), Renderer.previewRenderer());
    }
}
