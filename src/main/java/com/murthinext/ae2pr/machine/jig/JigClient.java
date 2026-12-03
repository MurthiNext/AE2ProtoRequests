package com.murthinext.ae2pr.machine.jig;

import com.murthinext.ae2pr.client.MachineClients;
import com.murthinext.ae2pr.client.MachineClients.Style;
import com.murthinext.ae2pr.client.MachineProcessingSounds;
import com.murthinext.ae2pr.core.registry.ModGuide;
import net.minecraftforge.client.event.EntityRenderersEvent;

public final class JigClient {

    private JigClient() {}

    public static void registerScreen() {
        MachineClients.registerDefaultScreen(
                Jig.registered(),
                Style.crystal(ModGuide.JIG_PAGE, 0x9CD3FF),
                controller -> MachineProcessingSounds.tick(controller, MachineProcessingSounds.Type.JIG));
    }

    public static void registerRenderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(Jig.registered().blockEntityType(), Renderer::new);
    }
}
