package com.murthinext.ae2pr.machine.crystal_reaction_chamber;

import com.murthinext.ae2pr.client.MachineClients;
import com.murthinext.ae2pr.client.MachineClients.Style;
import com.murthinext.ae2pr.client.MachineProcessingSounds;
import com.murthinext.ae2pr.core.registry.ModGuide;
import net.minecraftforge.client.event.EntityRenderersEvent;

public final class CrystalReactionChamberClient {

    private CrystalReactionChamberClient() {}

    public static void registerScreen() {
        MachineClients.registerDefaultScreen(
                CrystalReactionChamber.registered(),
                Style.crystal(ModGuide.CRYSTAL_REACTION_CHAMBER_PAGE, 0x8EE6E0),
                controller -> MachineProcessingSounds.tick(controller, MachineProcessingSounds.Type.CRYSTAL_REACTION));
    }

    public static void registerRenderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(CrystalReactionChamber.registered().blockEntityType(), Renderer::new);
    }
}
