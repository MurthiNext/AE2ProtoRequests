package com.murthinext.ae2pr.machine.geo_prospector;

import com.murthinext.ae2pr.client.MachineClients;
import com.murthinext.ae2pr.client.MachineClients.Style;
import com.murthinext.ae2pr.core.registry.ModGuide;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;

public final class GeoProspectorClient {

    private GeoProspectorClient() {}

    public static void registerScreen() {
        MenuScreens.register(Menu.TYPE, Screen::new);
        MachineClients.registerStyle(GeoProspector.definition(), Style.crystal(ModGuide.GEO_PROSPECTOR_PAGE, 0x55FFFF));
    }

    public static void registerRenderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(GeoProspector.registered().blockEntityType(), Renderer::new);
    }

    public static void registerModel(ModelEvent.RegisterAdditional event) {
        event.register(Renderer.DRILL_MODEL);
    }

    public static void onBakingCompleted(ModelEvent.BakingCompleted event) {
        Renderer.acceptModels(event.getModels());
    }
}
