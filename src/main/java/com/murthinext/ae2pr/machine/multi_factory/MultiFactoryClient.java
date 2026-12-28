package com.murthinext.ae2pr.machine.multi_factory;

import appeng.core.definitions.AEBlocks;
import com.murthinext.ae2pr.api.machine.multiblock.client.MultiblockModeButton;
import com.murthinext.ae2pr.client.MachineClients;
import com.murthinext.ae2pr.client.MachineClients.Style;
import com.murthinext.ae2pr.client.MachineProcessingSounds;
import com.murthinext.ae2pr.client.render.scene.FormedPreviewRenderer;
import com.murthinext.ae2pr.core.registry.ModGuide;
import java.util.Map;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.EntityRenderersEvent;

public final class MultiFactoryClient {

    private MultiFactoryClient() {}

    public static void registerScreen() {
        MachineClients.registerDefaultScreen(
                MultiFactory.registered(),
                Style.crystal(ModGuide.MULTI_FACTORY_PAGE, 0xCDA6F0)
                        .withModeIcons(Map.of(
                                OperatingMode.INSCRIBING,
                                        new MultiblockModeButton.ItemIcon(new ItemStack(AEBlocks.INSCRIBER.block())),
                                OperatingMode.CHARGING,
                                        new MultiblockModeButton.ItemIcon(new ItemStack(AEBlocks.CHARGER.block())))),
                controller -> MachineProcessingSounds.tick(
                        controller,
                        switch (controller.getMode()) {
                            case INSCRIBING -> MachineProcessingSounds.Type.MULTI_FACTORY_INSCRIBING;
                            case CHARGING -> MachineProcessingSounds.Type.MULTI_FACTORY_CHARGING;
                        }));
    }

    public static void registerRenderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(MultiFactory.registered().blockEntityType(), Renderer::new);
        FormedPreviewRenderer.register(MultiFactory.definition().block(), Renderer::renderPreview);
    }
}
