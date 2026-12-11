package com.murthinext.ae2pr.client;

import appeng.init.client.InitScreens;
import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.api.def.FluidSet;
import com.murthinext.ae2pr.api.material.MaterialItem;
import com.murthinext.ae2pr.api.tooltip.ColorfulComponent;
import com.murthinext.ae2pr.api.tooltip.ColorfulTooltip;
import com.murthinext.ae2pr.api.tooltip.FormulaComponent;
import com.murthinext.ae2pr.api.tooltip.FormulaTooltip;
import com.murthinext.ae2pr.block.feature.molecular_assembly_core.MolecularAssemblyCoreRenderer;
import com.murthinext.ae2pr.block.machine_part.FluidHatchScreen;
import com.murthinext.ae2pr.block.machine_part.ItemBusScreen;
import com.murthinext.ae2pr.block.machine_part.MEPatternBufferScreen;
import com.murthinext.ae2pr.cable_part.level_emitter.MultiLevelEmitterScreen;
import com.murthinext.ae2pr.cable_part.level_emitter.MultiThresholdLevelEmitterScreen;
import com.murthinext.ae2pr.cable_part.sky_dome.SkyDomeAnnihilationPlaneModel;
import com.murthinext.ae2pr.core.registry.ModBlockEntities;
import com.murthinext.ae2pr.core.registry.ModBlocks;
import com.murthinext.ae2pr.core.registry.ModItems;
import com.murthinext.ae2pr.core.registry.ModMaterials;
import com.murthinext.ae2pr.core.registry.ModMenus;
import com.murthinext.ae2pr.item.matter_confinement_frame.Model;
import com.murthinext.ae2pr.machine.naming_factory.NamingFactoryClient;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ItemLike;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.client.model.DynamicFluidContainerModel;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = ae2pr.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {

    private static final ResourceLocation COLLAPSED_ITEM_STORAGE_CELL_MODEL =
            Ids.of("block/drive/collapsed_item_storage_cell");

    private ClientSetup() {}

    @SubscribeEvent
    public static void registerScreens(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            InitScreens.register(
                    ModMenus.MULTI_LEVEL_EMITTER.get(),
                    MultiLevelEmitterScreen::new,
                    "/screens/multi_level_emitter.json");
            InitScreens.register(
                    ModMenus.MULTI_THRESHOLD_LEVEL_EMITTER.get(),
                    MultiThresholdLevelEmitterScreen::new,
                    "/screens/multi_threshold_level_emitter.json");
            MachineClients.registerScreens();
            MenuScreens.register(ModMenus.MACHINE_PART_ITEM_BUS.get(), ItemBusScreen::new);
            MenuScreens.register(ModMenus.MACHINE_PART_FLUID_HATCH.get(), FluidHatchScreen::new);
            MenuScreens.register(ModMenus.ME_PATTERN_BUFFER.get(), MEPatternBufferScreen::new);
        });
    }

    @SubscribeEvent
    public static void registerRenderLayers(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            ItemBlockRenderTypes.setRenderLayer(ModBlocks.SMALL_SCULK_CRYSTAL_BUD.get(), RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(ModBlocks.MEDIUM_SCULK_CRYSTAL_BUD.get(), RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(ModBlocks.LARGE_SCULK_CRYSTAL_BUD.get(), RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(ModBlocks.SCULK_CRYSTAL_CLUSTER.get(), RenderType.cutout());
            // 流体图层按流体查表，半透明贴图必须注册在流体上
            FluidSet solution = ModMaterials.CERTUS_SOLUTION.fluid().orElseThrow();
            ItemBlockRenderTypes.setRenderLayer(solution.source().get(), RenderType.translucent());
            ItemBlockRenderTypes.setRenderLayer(solution.flowing().get(), RenderType.translucent());
            FluidSet glue = ModMaterials.MATTER_GLUE.fluid().orElseThrow();
            ItemBlockRenderTypes.setRenderLayer(glue.source().get(), RenderType.translucent());
            ItemBlockRenderTypes.setRenderLayer(glue.flowing().get(), RenderType.translucent());
        });
    }

    @SubscribeEvent
    public static void registerTooltipComponents(RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(ColorfulComponent.class, ColorfulTooltip::new);
        event.register(FormulaComponent.class, FormulaTooltip::new);
    }

    @SubscribeEvent
    public static void registerItemColors(RegisterColorHandlersEvent.Item event) {
        // 光环共用灰度底图，颜色由物品 tint 决定
        event.register(
                (stack, layer) -> layer == 0 ? ModItems.ANGEL_HALO.get().getColor(stack) : -1,
                ModItems.ANGEL_HALO.get());
        ItemLike[] items = ModMaterials.ALL.stream()
                .flatMap(material -> material.forms().stream())
                .flatMap(form -> form.ownItem().stream())
                .map(item -> (ItemLike) item.get())
                .toArray(ItemLike[]::new);
        event.register(
                (stack, layer) -> stack.getItem() instanceof MaterialItem item
                        ? item.material().argb(layer)
                        : -1,
                items);

        // 材质流体的桶共用灰度贴图，颜色来自流体的 tint
        ItemLike[] buckets = ModMaterials.ALL.stream()
                .flatMap(material -> material.fluid().stream())
                .map(set -> (ItemLike) set.bucket().get())
                .toArray(ItemLike[]::new);
        event.register(new DynamicFluidContainerModel.Colors(), buckets);
    }

    @SubscribeEvent
    public static void registerGeometryLoaders(ModelEvent.RegisterGeometryLoaders event) {
        event.register("sky_dome_annihilation_plane", SkyDomeAnnihilationPlaneModel.LOADER);
        event.register("matter_confinement_frame", Model.LOADER);
    }

    @SubscribeEvent
    public static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        NamingFactoryClient.registerModel(event);
        event.register(COLLAPSED_ITEM_STORAGE_CELL_MODEL);
    }

    @SubscribeEvent
    public static void onBakingCompleted(ModelEvent.BakingCompleted event) {
        NamingFactoryClient.onBakingCompleted(event);
    }

    @SubscribeEvent
    public static void registerBlockEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        MachineClients.registerRenderers(event);
        event.registerBlockEntityRenderer(
                ModBlockEntities.MOLECULAR_ASSEMBLY_CORE.get(), MolecularAssemblyCoreRenderer::new);
    }
}
