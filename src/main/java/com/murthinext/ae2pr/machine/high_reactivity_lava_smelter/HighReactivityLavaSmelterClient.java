package com.murthinext.ae2pr.machine.high_reactivity_lava_smelter;

import com.murthinext.ae2pr.client.MachineClients;
import com.murthinext.ae2pr.client.MachineClients.Style;
import com.murthinext.ae2pr.client.MachineProcessingSounds;
import com.murthinext.ae2pr.core.registry.ModGuide;
import net.minecraftforge.client.event.EntityRenderersEvent;

public final class HighReactivityLavaSmelterClient {

    private HighReactivityLavaSmelterClient() {}

    public static void registerScreen() {
        MachineClients.registerScreen(
                HighReactivityLavaSmelter.registered(),
                Style.ember(ModGuide.HIGH_REACTIVITY_LAVA_SMELTER_PAGE, 0xFFC46B),
                Menu.TYPE,
                Screen::new,
                controller -> MachineProcessingSounds.tick(
                        controller, MachineProcessingSounds.Type.HIGH_REACTIVITY_LAVA_SMELTER));
    }

    public static void registerRenderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(HighReactivityLavaSmelter.registered().blockEntityType(), Renderer::new);
    }
}
