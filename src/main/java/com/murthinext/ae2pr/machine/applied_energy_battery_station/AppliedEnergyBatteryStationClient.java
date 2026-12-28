package com.murthinext.ae2pr.machine.applied_energy_battery_station;

import com.murthinext.ae2pr.client.MachineClients;
import com.murthinext.ae2pr.client.MachineClients.Style;
import com.murthinext.ae2pr.client.render.scene.FormedPreviewRenderer;
import com.murthinext.ae2pr.core.registry.ModGuide;
import net.minecraftforge.client.event.EntityRenderersEvent;

public final class AppliedEnergyBatteryStationClient {

    private AppliedEnergyBatteryStationClient() {}

    public static void registerScreen() {
        MachineClients.registerScreen(
                AppliedEnergyBatteryStation.registered(),
                Style.crystal(ModGuide.APPLIED_ENERGY_BATTERY_STATION_PAGE, 0x7FD4E8),
                Menu.TYPE,
                Screen::new,
                controller -> {});
    }

    public static void registerRenderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(
                AppliedEnergyBatteryStation.registered().blockEntityType(), Renderer::new);
        FormedPreviewRenderer.register(AppliedEnergyBatteryStation.definition().block(), Renderer.previewRenderer());
    }
}
