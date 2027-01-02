package com.murthinext.ae2pr.client;

import appeng.init.client.InitScreens;
import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.api.def.FluidSet;
import com.murthinext.ae2pr.api.material.MaterialItem;
import com.murthinext.ae2pr.api.tooltip.ColorfulComponent;
import com.murthinext.ae2pr.api.tooltip.ColorfulTooltip;
import com.murthinext.ae2pr.api.tooltip.ColorfulTooltips;
import com.murthinext.ae2pr.api.tooltip.FormulaComponent;
import com.murthinext.ae2pr.api.tooltip.FormulaTooltip;
import com.murthinext.ae2pr.api.tooltip.ItemGridComponent;
import com.murthinext.ae2pr.api.tooltip.ItemGridTooltip;
import com.murthinext.ae2pr.block.feature.PipeBlock;
import com.murthinext.ae2pr.block.feature.molecular_assembly_core.MolecularAssemblyCoreRenderer;
import com.murthinext.ae2pr.block.machine_part.FluidHatchScreen;
import com.murthinext.ae2pr.block.machine_part.ItemBusScreen;
import com.murthinext.ae2pr.block.machine_part.MEPatternBufferScreen;
import com.murthinext.ae2pr.core.config.ClientConfig;
import com.murthinext.ae2pr.core.registry.ModBlockEntities;
import com.murthinext.ae2pr.core.registry.ModBlocks;
import com.murthinext.ae2pr.core.registry.ModItems;
import com.murthinext.ae2pr.core.registry.ModMaterials;
import com.murthinext.ae2pr.core.registry.ModMenus;
import com.murthinext.ae2pr.device.computation_controller.ComputationControllerScreen;
import com.murthinext.ae2pr.device.energy_cell.AECellBlockItem;
import com.murthinext.ae2pr.device.energy_cell.AECellRenderer;
import com.murthinext.ae2pr.device.level_emitter.MultiLevelEmitterScreen;
import com.murthinext.ae2pr.device.level_emitter.MultiThresholdLevelEmitterScreen;
import com.murthinext.ae2pr.device.sky_dome.SkyDomeAnnihilationPlaneModel;
import com.murthinext.ae2pr.integration.ae2.item_feat.matter_cannon.BetterMatterCannonClient;
import com.murthinext.ae2pr.item.cell.collapsed.CollapsedCellHandler;
import com.murthinext.ae2pr.item.dense_matter_cannon.DenseMatterCannonClient;
import com.murthinext.ae2pr.item.laser_pointer.LaserPointerClient;
import com.murthinext.ae2pr.item.matter_armor.MatterArmorClient;
import com.murthinext.ae2pr.item.matter_confinement_frame.Model;
import com.murthinext.ae2pr.item.proto_terminal.ProtoTerminalClient;
import com.murthinext.ae2pr.machine.geo_prospector.GeoProspectorClient;
import com.murthinext.ae2pr.machine.naming_factory.NamingFactoryClient;
import com.murthinext.ae2pr.third_party.merequester.client.RedstoneRequesterScreen;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.client.model.DynamicFluidContainerModel;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = ae2pr.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {

    private static Block[] cachedPipeBlocks;

    private ClientSetup() {}

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            ColorfulTooltips.setEnabledSupplier(ClientConfig.ENABLE_COLORFUL_TOOLTIP::get);
            registerScreens();
            registerEnergyCellFillProperty(ModBlocks.STABLE_APPLIED_ENERGY_CELL.item());
            registerEnergyCellFillProperty(ModBlocks.SEQUENCE_FOLDING_APPLIED_ENERGY_CELL.item());
            registerFluidRenderLayers();
        });
    }

    private static void registerScreens() {
        InitScreens.register(
                ModMenus.MULTI_LEVEL_EMITTER.get(), MultiLevelEmitterScreen::new, "/screens/multi_level_emitter.json");
        InitScreens.register(
                ModMenus.MULTI_THRESHOLD_LEVEL_EMITTER.get(),
                MultiThresholdLevelEmitterScreen::new,
                "/screens/multi_threshold_level_emitter.json");
        MachineClients.registerScreens();
        MenuScreens.register(ModMenus.MACHINE_PART_ITEM_BUS.get(), ItemBusScreen::new);
        MenuScreens.register(ModMenus.MACHINE_PART_FLUID_HATCH.get(), FluidHatchScreen::new);
        MenuScreens.register(ModMenus.ME_PATTERN_BUFFER.get(), MEPatternBufferScreen::new);
        MenuScreens.register(ModMenus.COMPUTATION_CONTROLLER.get(), ComputationControllerScreen::new);
        // 外部模块：ME Requester
        InitScreens.register(
                ModMenus.REDSTONE_REQUESTER.get(), RedstoneRequesterScreen::new, "/screens/redstone_requester.json");
    }

    private static void registerEnergyCellFillProperty(Item item) {
        ItemProperties.register(
                item, ResourceLocation.fromNamespaceAndPath("ae2", "fill_level"), (stack, level, entity, seed) -> {
                    if (stack.getItem() instanceof AECellBlockItem cellItem) {
                        double max = cellItem.getAEMaxPower(stack);
                        return max > 0.0 ? (float) Math.min(1.0, cellItem.getAECurrentPower(stack) / max) : 0.0F;
                    }
                    return 0.0F;
                });
    }

    private static void registerFluidRenderLayers() {
        // 流体图层按流体查表，半透明贴图必须注册在流体上
        FluidSet solution = ModMaterials.CERTUS_SOLUTION.fluid().orElseThrow();
        ItemBlockRenderTypes.setRenderLayer(solution.source().get(), RenderType.translucent());
        ItemBlockRenderTypes.setRenderLayer(solution.flowing().get(), RenderType.translucent());
        FluidSet glue = ModMaterials.MATTER_GLUE.fluid().orElseThrow();
        ItemBlockRenderTypes.setRenderLayer(glue.source().get(), RenderType.translucent());
        ItemBlockRenderTypes.setRenderLayer(glue.flowing().get(), RenderType.translucent());
    }

    @SubscribeEvent
    public static void registerTooltipComponents(RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(ColorfulComponent.class, ColorfulTooltip::new);
        event.register(FormulaComponent.class, FormulaTooltip::new);
        event.register(ItemGridComponent.class, ItemGridTooltip::new);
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
        // 管道方块物品同样按图层着色
        event.register(
                (stack, layer) -> stack.getItem() instanceof BlockItem item ? pipeTint(item.getBlock(), layer) : -1,
                pipeBlocks());

        // 材质流体的桶共用灰度贴图，颜色来自流体的 tint
        ItemLike[] buckets = ModMaterials.ALL.stream()
                .flatMap(material -> material.fluid().stream())
                .map(set -> (ItemLike) set.bucket().get())
                .toArray(ItemLike[]::new);
        event.register(new DynamicFluidContainerModel.Colors(), buckets);
    }

    @SubscribeEvent
    public static void registerBlockColors(RegisterColorHandlersEvent.Block event) {
        // 管道共用灰度底图，逐层颜色由材质决定
        event.register((state, level, pos, layer) -> pipeTint(state.getBlock(), layer), pipeBlocks());
    }

    // 与 ItemColor 同一套图层编号：0 主色、2+ 不染色
    private static int pipeTint(Block block, int layer) {
        return block instanceof PipeBlock pipe ? pipe.material().argb(layer) : -1;
    }

    private static Block[] pipeBlocks() {
        if (cachedPipeBlocks == null) {
            cachedPipeBlocks = ModBlocks.BLOCKS.getEntries().stream()
                    .map(RegistryObject::get)
                    .filter(block -> block instanceof PipeBlock)
                    .toArray(Block[]::new);
        }
        return cachedPipeBlocks;
    }

    @SubscribeEvent
    public static void registerGeometryLoaders(ModelEvent.RegisterGeometryLoaders event) {
        event.register("sky_dome_annihilation_plane", SkyDomeAnnihilationPlaneModel.LOADER);
        event.register("matter_confinement_frame", Model.LOADER);
    }

    @SubscribeEvent
    public static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        NamingFactoryClient.registerModel(event);
        GeoProspectorClient.registerModel(event);
        event.register(CollapsedCellHandler.MODEL);
    }

    @SubscribeEvent
    public static void onBakingCompleted(ModelEvent.BakingCompleted event) {
        NamingFactoryClient.onBakingCompleted(event);
        GeoProspectorClient.onBakingCompleted(event);
        ProtoTerminalClient.onBakingCompleted();
    }

    @SubscribeEvent
    public static void registerParticles(RegisterParticleProvidersEvent event) {
        DenseMatterCannonClient.registerParticles(event);
    }

    @SubscribeEvent
    public static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        MatterArmorClient.registerLayerDefinitions(event);
    }

    @SubscribeEvent
    public static void addEntityLayers(EntityRenderersEvent.AddLayers event) {
        DenseMatterCannonClient.registerLayers(event);
        BetterMatterCannonClient.registerLayers(event);
        LaserPointerClient.registerLayers(event);
        MatterArmorClient.bakeModels(event);
    }

    @SubscribeEvent
    public static void registerBlockEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        MachineClients.registerRenderers(event);
        event.registerBlockEntityRenderer(
                ModBlockEntities.MOLECULAR_ASSEMBLY_CORE.get(), MolecularAssemblyCoreRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.STABLE_APPLIED_ENERGY_CELL.get(), AECellRenderer::new);
        event.registerBlockEntityRenderer(
                ModBlockEntities.SEQUENCE_FOLDING_APPLIED_ENERGY_CELL.get(), AECellRenderer::new);
    }
}
