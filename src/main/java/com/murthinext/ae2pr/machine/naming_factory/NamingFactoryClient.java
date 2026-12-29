package com.murthinext.ae2pr.machine.naming_factory;

import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.client.MachineClients;
import com.murthinext.ae2pr.client.MachineClients.Style;
import com.murthinext.ae2pr.core.registry.ModGuide;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;

public final class NamingFactoryClient {

    private NamingFactoryClient() {}

    public static void registerScreen() {
        MenuScreens.register(Menu.TYPE, Screen::new);
        MachineClients.registerStyle(NamingFactory.definition(), Style.crystal(ModGuide.NAMING_FACTORY_PAGE, 0x55FFFF));
    }

    public static void registerRenderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(NamingFactory.registered().blockEntityType(), Renderer::new);
    }

    public static void registerModel(ModelEvent.RegisterAdditional event) {
        event.register(Renderer.FORGE_MODEL);
    }

    public static void onBakingCompleted(ModelEvent.BakingCompleted event) {
        Renderer.acceptModels(event.getModels());
        TextureAtlas atlas = event.getModelManager().getAtlas(InventoryMenu.BLOCK_ATLAS);
        for (String path : new String[] {
            "device/naming_factory/machine", "device/naming_factory/rod", "device/naming_factory/glass"
        }) {
            TextureAtlasSprite sprite = atlas.getSprite(Ids.of("block/" + path));
            ae2pr.LOGGER.info("atlas sprite {} -> {}", path, sprite.contents().name());
        }
    }

    static void openRenameScreen(Level level, BlockPos pos) {
        Controller factory = NamingFactory.registered().controller(level.getBlockEntity(pos));
        String currentName = factory != null && factory.getCustomName() != null
                ? factory.getCustomName().getString()
                : "";
        RenameScreen.open(pos, currentName);
    }
}
