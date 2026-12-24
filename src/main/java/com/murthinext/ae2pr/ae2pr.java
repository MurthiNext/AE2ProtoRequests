package com.murthinext.ae2pr;

import appeng.api.client.StorageCellModels;
import appeng.api.networking.GridServices;
import appeng.api.parts.PartModels;
import appeng.api.storage.StorageCells;
import appeng.api.upgrades.Upgrades;
import appeng.core.definitions.AEItems;
import appeng.items.parts.PartModelsHelper;
import com.murthinext.ae2pr.api.ClientHooks;
import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.api.Log;
import com.murthinext.ae2pr.api.computation.IComputationService;
import com.murthinext.ae2pr.api.machine.MachineRegistries;
import com.murthinext.ae2pr.api.machine.MachineTuning;
import com.murthinext.ae2pr.api.machine.multiblock.CollapseSink;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMachineDefinition;
import com.murthinext.ae2pr.api.multiblock.StructureHooks;
import com.murthinext.ae2pr.api.upgrade.BaseUpgradeCard;
import com.murthinext.ae2pr.api.upgrade.UpgradeModifier;
import com.murthinext.ae2pr.block.cauldron.RebirthCauldronInteractions;
import com.murthinext.ae2pr.block.fluid.alien_lava.AlienLavaInteractions;
import com.murthinext.ae2pr.block.ore.MeteoriteOres;
import com.murthinext.ae2pr.core.ModExplosions;
import com.murthinext.ae2pr.core.WrenchInteractions;
import com.murthinext.ae2pr.core.config.ClientConfig;
import com.murthinext.ae2pr.core.config.ExtraConfig;
import com.murthinext.ae2pr.core.config.ServerConfig;
import com.murthinext.ae2pr.core.network.ModNetwork;
import com.murthinext.ae2pr.core.registry.*;
import com.murthinext.ae2pr.device.budding_accelerator.BuddingAcceleratorBlockEntity;
import com.murthinext.ae2pr.device.computation_controller.ComputationControllerBlockEntity;
import com.murthinext.ae2pr.device.computation_controller.ComputationGridService;
import com.murthinext.ae2pr.device.energy_cell.AECellBlockEntity;
import com.murthinext.ae2pr.device.level_emitter.MultiLevelEmitterPart;
import com.murthinext.ae2pr.device.level_emitter.MultiThresholdLevelEmitterPart;
import com.murthinext.ae2pr.device.quantum_interface.QuantumEntanglementInterfaceBlockEntity;
import com.murthinext.ae2pr.device.quantum_interface.QuantumEntanglementInterfacePart;
import com.murthinext.ae2pr.device.sky_dome.SkyDomeAnnihilationPlanePart;
import com.murthinext.ae2pr.effect.ItemEffect;
import com.murthinext.ae2pr.integration.ae2.item_feat.FluixPearlHandler;
import com.murthinext.ae2pr.integration.ae2.repeat_order.GenericRepeatOrders;
import com.murthinext.ae2pr.integration.gtceu.GtceuCompat;
import com.murthinext.ae2pr.item.cell.collapsed.CollapseEvents;
import com.murthinext.ae2pr.item.cell.collapsed.CollapseHandler;
import com.murthinext.ae2pr.item.cell.collapsed.CollapsedCellGuiHandler;
import com.murthinext.ae2pr.item.cell.collapsed.CollapsedCellHandler;
import com.murthinext.ae2pr.item.dense_matter_cannon.DenseMatterCannonItem;
import com.murthinext.ae2pr.item.upgrade.FormulaUpgrades;
import com.murthinext.ae2pr.item.upgrade.SuperStackSupport;
import com.murthinext.ae2pr.machine.naming_factory.NamingFactory;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.slf4j.Logger;

/**
 * AE2 Proto Requests
 */
@Mod(ae2pr.MODID)
public class ae2pr {

    public static final String MODID = Ids.MODID;
    public static final Logger LOGGER = Log.LOGGER;

    public ae2pr(FMLJavaModLoadingContext context) {
        IEventBus modEventBus = context.getModEventBus();
        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(ServerConfig::onReload);

        MachineRegistries.install(
                ModBlocks.BLOCKS, ModItems.ITEMS,
                ModBlockEntities.BLOCK_ENTITIES, ModMenus.MENUS,
                ModRecipes.RECIPE_TYPES, ModRecipes.SERIALIZERS);
        MachineTuning.install(
                () -> ExtraConfig.LOSSY_SPEED_PER_CARD, () -> ExtraConfig.LOSSY_ENERGY_MULTIPLIER_PER_CARD);

        ModModules.register();
        ModBlocks.register();
        ModFluids.register();
        ModMaterials.register();
        ModMachines.register();
        CollapseSink.install(CollapseHandler::dropBufferedContents);
        UpgradeModifier.install(FormulaUpgrades::apply);
        ModBlocks.installStructureHooks();
        StructureHooks.installExternalParts(GtceuCompat.externalParts());
        ModRegistries.registerAll(modEventBus);

        context.registerConfig(ModConfig.Type.SERVER, ServerConfig.SPEC, ServerConfig.FILE_NAME);
        context.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC, ClientConfig.FILE_NAME);

        // AE2 在 ModelEvent.RegisterAdditional 时冻结 part models，注册时机必须留在构造期
        ClientHooks.run(() -> () -> {
            PartModels.registerModels(PartModelsHelper.createModels(MultiLevelEmitterPart.class));
            PartModels.registerModels(PartModelsHelper.createModels(MultiThresholdLevelEmitterPart.class));
            PartModels.registerModels(PartModelsHelper.createModels(SkyDomeAnnihilationPlanePart.class));
            PartModels.registerModels(PartModelsHelper.createModels(QuantumEntanglementInterfacePart.class));
        });
        ModNetwork.register();

        MinecraftForge.EVENT_BUS.addListener(GenericRepeatOrders::onServerTick);
        MinecraftForge.EVENT_BUS.addListener(GenericRepeatOrders::onServerStopped);
        MinecraftForge.EVENT_BUS.addListener(WrenchInteractions::onRightClickBlock);
        MinecraftForge.EVENT_BUS.addListener(MeteoriteOres::onBreakSpeed);
        MinecraftForge.EVENT_BUS.addListener(CollapseEvents::onBlockBreak);
        MinecraftForge.EVENT_BUS.addListener(CollapseEvents::onExplosionDetonate);
        MinecraftForge.EVENT_BUS.addListener(ModExplosions::onExplosionDetonate);
        MinecraftForge.EVENT_BUS.addListener(ItemEffect::onPlayerTick);
        MinecraftForge.EVENT_BUS.addListener(FluixPearlHandler::onRightClickItem);
        MinecraftForge.EVENT_BUS.addListener(FluixPearlHandler::onServerTick);
        MinecraftForge.EVENT_BUS.addListener(FluixPearlHandler::onPlayerLoggedOut);
        MinecraftForge.EVENT_BUS.addListener(FluixPearlHandler::onServerStopped);

        if (FMLEnvironment.dist == Dist.CLIENT) {
            ModGuide.init();
        }
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        LOGGER.info("AE2 Proto Requests initialized");
        event.enqueueWork(() -> {
            var multiLevelEmitterItem = ModItems.MULTI_LEVEL_EMITTER.get();
            var multiThresholdLevelEmitterItem = ModItems.MULTI_THRESHOLD_LEVEL_EMITTER.get();
            var networkAccessHatchType = ModBlockEntities.ME_NETWORK_ACCESS_HATCH.get();
            Upgrades.add(AEItems.FUZZY_CARD, ModItems.FILTER_CELL.get(), 1);
            Upgrades.add(AEItems.FUZZY_CARD, multiLevelEmitterItem, 1);
            Upgrades.add(AEItems.CRAFTING_CARD, multiLevelEmitterItem, 1);
            Upgrades.add(AEItems.FUZZY_CARD, multiThresholdLevelEmitterItem, 1);
            Upgrades.add(AEItems.CRAFTING_CARD, multiThresholdLevelEmitterItem, 1);
            DenseMatterCannonItem.registerSupport(ModItems.DENSE_MATTER_CANNON.get());
            BaseUpgradeCard.Registry.register(ModItems.AEV_BASE_CARD.get());
            for (var machine : ModMachines.all()) {
                if (machine.speedUpgrades() > 0) {
                    Upgrades.add(AEItems.SPEED_CARD, machine.block(), machine.speedUpgrades());
                }
                if (machine instanceof MultiblockMachineDefinition<?> multiblock && multiblock.speedUpgrades() > 0) {
                    Upgrades.add(ModItems.AEV_SPEED_CARD.get(), machine.block(), machine.speedUpgrades());
                    Upgrades.add(ModItems.AEV_PARALLEL_CARD.get(), machine.block(), machine.speedUpgrades());
                    Upgrades.add(ModItems.AEV_ENERGY_CARD.get(), machine.block(), machine.speedUpgrades());
                }
            }

            SuperStackSupport.registerUpgrades();

            GridServices.register(IComputationService.class, ComputationGridService.class);

            StorageCells.addCellHandler(new CollapsedCellHandler());
            StorageCells.addCellGuiHandler(new CollapsedCellGuiHandler());
            StorageCellModels.registerModel(
                    ModItems.COLLAPSED_ITEM_STORAGE_CELL.get(), Ids.of("block/drive/collapsed_item_storage_cell"));

            AlienLavaInteractions.register();
            RebirthCauldronInteractions.register();

            ModBlocks.ME_NETWORK_ACCESS_HATCH
                    .get()
                    .setBlockEntity(
                            com.murthinext.ae2pr.block.machine_part.MENetworkAccessHatchBlockEntity.class,
                            networkAccessHatchType,
                            null,
                            null);
            appeng.blockentity.AEBaseBlockEntity.registerBlockEntityItem(
                    networkAccessHatchType, ModBlocks.ME_NETWORK_ACCESS_HATCH.item());

            var quantumInterfaceType = ModBlockEntities.QUANTUM_ENTANGLEMENT_INTERFACE.get();
            ModBlocks.QUANTUM_ENTANGLEMENT_INTERFACE
                    .get()
                    .setBlockEntity(QuantumEntanglementInterfaceBlockEntity.class, quantumInterfaceType, null, null);
            appeng.blockentity.AEBaseBlockEntity.registerBlockEntityItem(
                    quantumInterfaceType, ModBlocks.QUANTUM_ENTANGLEMENT_INTERFACE.item());

            var buddingAcceleratorType = ModBlockEntities.BUDDING_ACCELERATOR.get();
            ModBlocks.BUDDING_ACCELERATOR
                    .get()
                    .setBlockEntity(BuddingAcceleratorBlockEntity.class, buddingAcceleratorType, null, null);
            appeng.blockentity.AEBaseBlockEntity.registerBlockEntityItem(
                    buddingAcceleratorType, ModBlocks.BUDDING_ACCELERATOR.item());

            net.minecraft.world.level.block.entity.BlockEntityType<ComputationControllerBlockEntity>
                    computationControllerType = ModBlockEntities.COMPUTATION_CONTROLLER.get();
            ModBlocks.COMPUTATION_CONTROLLER
                    .get()
                    .setBlockEntity(ComputationControllerBlockEntity.class, computationControllerType, null, null);
            appeng.blockentity.AEBaseBlockEntity.registerBlockEntityItem(
                    computationControllerType, ModBlocks.COMPUTATION_CONTROLLER.item());

            bindAECell(ModBlocks.STABLE_APPLIED_ENERGY_CELL, ModBlockEntities.STABLE_APPLIED_ENERGY_CELL.get());
            bindAECell(
                    ModBlocks.SEQUENCE_FOLDING_APPLIED_ENERGY_CELL,
                    ModBlockEntities.SEQUENCE_FOLDING_APPLIED_ENERGY_CELL.get());

            NamingFactory.bindBlockEntity();

            ModSelfCheck.run();
        });
    }

    private static void bindAECell(
            com.murthinext.ae2pr.api.def.BlockSet<com.murthinext.ae2pr.device.energy_cell.AECellBlock> block,
            net.minecraft.world.level.block.entity.BlockEntityType<AECellBlockEntity> type) {
        block.get().setBlockEntity(AECellBlockEntity.class, type, null, AECellBlockEntity::serverTick);
        appeng.blockentity.AEBaseBlockEntity.registerBlockEntityItem(type, block.item());
    }
}
