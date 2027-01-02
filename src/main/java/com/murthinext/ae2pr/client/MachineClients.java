package com.murthinext.ae2pr.client;

import com.murthinext.ae2pr.api.machine.MachineDefinition;
import com.murthinext.ae2pr.api.machine.client.GuideOpenerHook;
import com.murthinext.ae2pr.api.machine.client.MachineStyleHook;
import com.murthinext.ae2pr.api.machine.multiblock.AbstractMultiblockControllerBlockEntity;
import com.murthinext.ae2pr.api.machine.multiblock.AbstractMultiblockControllerMenu;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMachineDefinition;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMode;
import com.murthinext.ae2pr.api.machine.multiblock.client.MultiblockControllerScreen;
import com.murthinext.ae2pr.api.machine.multiblock.client.MultiblockMachineStyle;
import com.murthinext.ae2pr.api.machine.multiblock.client.MultiblockModeButton;
import com.murthinext.ae2pr.api.util.ModLoadedCache;
import com.murthinext.ae2pr.integration.guideme.GuideOpener;
import com.murthinext.ae2pr.machine.applied_energy_battery_station.AppliedEnergyBatteryStationClient;
import com.murthinext.ae2pr.machine.crystal_assembly_line.CrystalAssemblyLineClient;
import com.murthinext.ae2pr.machine.crystal_reaction_chamber.CrystalReactionChamberClient;
import com.murthinext.ae2pr.machine.crystal_workstation.CrystalWorkstationClient;
import com.murthinext.ae2pr.machine.filter_press.FilterPressClient;
import com.murthinext.ae2pr.machine.geo_prospector.GeoProspectorClient;
import com.murthinext.ae2pr.machine.high_reactivity_lava_smelter.HighReactivityLavaSmelterClient;
import com.murthinext.ae2pr.machine.integrated_mass_fabricator.IntegratedMassFabricatorClient;
import com.murthinext.ae2pr.machine.jig.JigClient;
import com.murthinext.ae2pr.machine.matter_energy_conversion_tower.MatterEnergyConversionTowerClient;
import com.murthinext.ae2pr.machine.matter_phase_transformer.MatterPhaseTransformerClient;
import com.murthinext.ae2pr.machine.matter_refining_pool.MatterRefiningPoolClient;
import com.murthinext.ae2pr.machine.multi_factory.MultiFactoryClient;
import com.murthinext.ae2pr.machine.naming_factory.NamingFactoryClient;
import com.murthinext.ae2pr.machine.ore_processing_terminal.OreProcessingTerminalClient;
import com.murthinext.nextui.client.GuiTheme;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.client.event.EntityRenderersEvent;

public final class MachineClients {

    private static final Map<MachineDefinition<?>, Style> STYLES = new IdentityHashMap<>();
    private static final ModLoadedCache GUIDEME = new ModLoadedCache("guideme");

    private MachineClients() {}

    static void registerScreens() {
        MachineStyleHook.install(STYLES::get);
        GuideOpenerHook.install(GUIDEME.isLoaded() ? page -> GuideOpener.openAt(page) : page -> {});
        FilterPressClient.registerScreen();
        JigClient.registerScreen();
        CrystalReactionChamberClient.registerScreen();
        CrystalAssemblyLineClient.registerScreen();
        MatterPhaseTransformerClient.registerScreen();
        HighReactivityLavaSmelterClient.registerScreen();
        CrystalWorkstationClient.registerScreen();
        MultiFactoryClient.registerScreen();
        IntegratedMassFabricatorClient.registerScreen();
        MatterRefiningPoolClient.registerScreen();
        OreProcessingTerminalClient.registerScreen();
        AppliedEnergyBatteryStationClient.registerScreen();
        MatterEnergyConversionTowerClient.registerScreen();
        NamingFactoryClient.registerScreen();
        GeoProspectorClient.registerScreen();
    }

    public static <E extends AbstractMultiblockControllerBlockEntity> void registerDefaultScreen(
            MultiblockMachineDefinition<E> definition, Style style, Consumer<E> clientTicker) {
        registerScreen(definition, style, definition.menuType(), MultiblockControllerScreen::new, clientTicker);
    }

    public static <E extends AbstractMultiblockControllerBlockEntity, M extends AbstractMultiblockControllerMenu<E>>
            void registerScreen(
                    MultiblockMachineDefinition<E> definition,
                    Style style,
                    MenuType<M> menuType,
                    ScreenFactory<M> screenFactory,
                    Consumer<E> clientTicker) {
        registerStyle(definition, style);
        definition.clientTicker(clientTicker);
        MenuScreens.register(menuType, screenFactory::create);
    }

    public static void registerStyle(MachineDefinition<?> definition, Style style) {
        STYLES.put(definition, style);
    }

    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        NamingFactoryClient.registerRenderer(event);
        GeoProspectorClient.registerRenderer(event);
        HighReactivityLavaSmelterClient.registerRenderer(event);
        MatterPhaseTransformerClient.registerRenderer(event);
        CrystalReactionChamberClient.registerRenderer(event);
        CrystalWorkstationClient.registerRenderer(event);
        JigClient.registerRenderer(event);
        MultiFactoryClient.registerRenderer(event);
        IntegratedMassFabricatorClient.registerRenderer(event);
        AppliedEnergyBatteryStationClient.registerRenderer(event);
        MatterEnergyConversionTowerClient.registerRenderer(event);
    }

    public record Style(
            ResourceLocation guidePage, GuiTheme theme, Map<MultiblockMode, MultiblockModeButton.Icon> modeIcons)
            implements MultiblockMachineStyle {
        private static final int EMBER_ACCENT = 0xFFE6AF50;
        private static final int EMBER_ACCENT_SHADE = 0x808A5A20;

        public Style {
            modeIcons = Map.copyOf(modeIcons);
        }

        public static Style crystal(ResourceLocation guidePage, int titleColor) {
            return new Style(guidePage, GuiTheme.DEFAULT.withTitleColor(titleColor), Map.of());
        }

        public static Style ember(ResourceLocation guidePage, int titleColor) {
            return new Style(guidePage, new GuiTheme(titleColor, EMBER_ACCENT, EMBER_ACCENT_SHADE), Map.of());
        }

        public Style withModeIcons(Map<MultiblockMode, MultiblockModeButton.Icon> icons) {
            return new Style(guidePage, theme, icons);
        }
    }

    @FunctionalInterface
    public interface ScreenFactory<M extends AbstractMultiblockControllerMenu<?>> {
        AbstractContainerScreen<M> create(M menu, Inventory inventory, Component title);
    }
}
