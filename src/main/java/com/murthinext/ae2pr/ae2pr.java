package com.murthinext.ae2pr;

import appeng.api.client.StorageCellModels;
import appeng.api.networking.GridServices;
import appeng.api.parts.PartModels;
import appeng.api.storage.StorageCells;
import appeng.block.AEBaseEntityBlock;
import appeng.blockentity.AEBaseBlockEntity;
import appeng.items.parts.PartModelsHelper;
import com.murthinext.ae2pr.api.ClientHooks;
import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.api.Log;
import com.murthinext.ae2pr.api.computation.IComputationService;
import com.murthinext.ae2pr.api.def.BlockSet;
import com.murthinext.ae2pr.api.machine.MachineDefinition;
import com.murthinext.ae2pr.api.machine.MachineRegistryHook;
import com.murthinext.ae2pr.api.machine.MachineTuningHook;
import com.murthinext.ae2pr.api.machine.multiblock.CollapseHook;
import com.murthinext.ae2pr.api.machine.singleblock.SingleblockMachineDefinition;
import com.murthinext.ae2pr.api.material.MaterialDataHook;
import com.murthinext.ae2pr.api.multiblock.ExternalPartHook;
import com.murthinext.ae2pr.api.upgrade.UpgradeModifierHook;
import com.murthinext.ae2pr.block.cauldron.RebirthCauldronInteractions;
import com.murthinext.ae2pr.block.fluid.alien_lava.AlienLavaInteractions;
import com.murthinext.ae2pr.block.machine_part.MENetworkAccessHatchBlockEntity;
import com.murthinext.ae2pr.block.ore.MeteoriteOres;
import com.murthinext.ae2pr.block.sculk.SculkInfection;
import com.murthinext.ae2pr.core.ModExplosions;
import com.murthinext.ae2pr.core.WrenchInteractions;
import com.murthinext.ae2pr.core.config.ClientConfig;
import com.murthinext.ae2pr.core.config.ExtraConfig;
import com.murthinext.ae2pr.core.config.ServerConfig;
import com.murthinext.ae2pr.core.mining.MiningPoolManager;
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
import com.murthinext.ae2pr.item.angel_halo.AngelHaloProtection;
import com.murthinext.ae2pr.item.cell.collapsed.CollapseEvents;
import com.murthinext.ae2pr.item.cell.collapsed.CollapseHandler;
import com.murthinext.ae2pr.item.cell.collapsed.CollapsedCellGuiHandler;
import com.murthinext.ae2pr.item.cell.collapsed.CollapsedCellHandler;
import com.murthinext.ae2pr.item.dense_matter_cannon.DenseMatterCannonItem;
import com.murthinext.ae2pr.item.laser_pointer.LaserPointerItem;
import com.murthinext.ae2pr.item.proto_terminal.ProtoTerminal;
import com.murthinext.ae2pr.item.proto_terminal.ProtoTerminalClient;
import com.murthinext.ae2pr.item.upgrade.FormulaUpgrades;
import com.murthinext.ae2pr.third_party.merequester.RedstoneRequesterBlockEntity;
import java.lang.reflect.InvocationTargetException;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLLoader;
import org.jetbrains.annotations.Nullable;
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

        installBaseHooks();
        registerContent();
        installFeatureHooks();
        ModRegistries.registerAll(modEventBus);

        context.registerConfig(ModConfig.Type.SERVER, ServerConfig.SPEC, ServerConfig.FILE_NAME);
        context.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC, ClientConfig.FILE_NAME);

        registerClientPartModels();
        ModNetwork.register();
        registerForgeEvents(MinecraftForge.EVENT_BUS);
        ClientHooks.run(() -> () -> ProtoTerminalClient.registerEvents(modEventBus, MinecraftForge.EVENT_BUS));
    }

    private static void installBaseHooks() {
        MachineRegistryHook.install(
                ModBlocks.BLOCKS, ModItems.ITEMS,
                ModBlockEntities.BLOCK_ENTITIES, ModMenus.MENUS,
                ModRecipes.RECIPE_TYPES, ModRecipes.SERIALIZERS);
        MachineTuningHook.install(
                () -> ExtraConfig.LOSSY_SPEED_PER_CARD, () -> ExtraConfig.LOSSY_ENERGY_MULTIPLIER_PER_CARD);
        MaterialDataHook.install(GtceuCompat.materialDataResolver());
    }

    private static void registerContent() {
        ModModules.register();
        ModBlocks.register();
        ModFluids.register();
        ModMaterials.register();
        ModMachines.register();
    }

    private static void installFeatureHooks() {
        CollapseHook.install(CollapseHandler::dropBufferedContents);
        UpgradeModifierHook.install(FormulaUpgrades::apply);
        ModBlocks.installStructureHook();
        ExternalPartHook.install(GtceuCompat.externalParts());
        MiningPoolManager.install();
        MiningPoolManager.registerSource(GtceuCompat.orePoolSource());
        MiningPoolManager.registerFilter(GtceuCompat.oreEntryFilter());
    }

    // AE2 在 ModelEvent.RegisterAdditional 时冻结 part models，注册时机必须留在构造期
    private static void registerClientPartModels() {
        ClientHooks.run(() -> () -> {
            PartModels.registerModels(PartModelsHelper.createModels(MultiLevelEmitterPart.class));
            PartModels.registerModels(PartModelsHelper.createModels(MultiThresholdLevelEmitterPart.class));
            PartModels.registerModels(PartModelsHelper.createModels(SkyDomeAnnihilationPlanePart.class));
            PartModels.registerModels(PartModelsHelper.createModels(QuantumEntanglementInterfacePart.class));
        });
    }

    private static void registerForgeEvents(IEventBus eventBus) {
        eventBus.addListener(GenericRepeatOrders::onServerTick);
        eventBus.addListener(GenericRepeatOrders::onServerStopped);
        eventBus.addListener(WrenchInteractions::onRightClickBlock);
        eventBus.addListener(MeteoriteOres::onBreakSpeed);
        eventBus.addListener(CollapseEvents::onBlockBreak);
        eventBus.addListener(CollapseEvents::onExplosionDetonate);
        eventBus.addListener(ModExplosions::onExplosionDetonate);
        eventBus.addListener(ItemEffect::onPlayerTick);
        eventBus.addListener(FluixPearlHandler::onRightClickItem);
        eventBus.addListener(FluixPearlHandler::onServerTick);
        eventBus.addListener(FluixPearlHandler::onPlayerLoggedOut);
        eventBus.addListener(FluixPearlHandler::onServerStopped);
        eventBus.addListener(SculkInfection::onServerStopped);
        eventBus.addListener(ModCommands::register);
        AngelHaloProtection.registerEvents(eventBus);
        DenseMatterCannonItem.registerEvents(eventBus);
        LaserPointerItem.registerEvents(eventBus);
        ProtoTerminal.registerEvents(eventBus);
        MiningPoolManager.registerEvents(eventBus);
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            ModUpgrades.register();
            DenseMatterCannonItem.registerDispenserBehavior(ModItems.DENSE_MATTER_CANNON.get());

            GridServices.register(IComputationService.class, ComputationGridService.class);

            StorageCells.addCellHandler(new CollapsedCellHandler());
            StorageCells.addCellGuiHandler(new CollapsedCellGuiHandler());
            StorageCellModels.registerModel(ModItems.COLLAPSED_ITEM_STORAGE_CELL.get(), CollapsedCellHandler.MODEL);

            AlienLavaInteractions.register();
            RebirthCauldronInteractions.register();

            bindBlockEntities();

            if (!FMLLoader.isProduction()) {
                runSelfCheckIfPresent();
            }
            LOGGER.info("AE2 Proto Requests initialized");
        });
    }

    private static void runSelfCheckIfPresent() {
        try {
            Class.forName("com.murthinext.ae2pr.ModSelfCheck").getMethod("run").invoke(null);
        } catch (ClassNotFoundException ignored) {
            LOGGER.info("ModSelfCheck is not packaged in this artifact, skipping self-check");
        } catch (InvocationTargetException exception) {
            Throwable cause = exception.getCause();
            if (cause instanceof RuntimeException runtime) {
                throw runtime;
            }
            if (cause instanceof Error error) {
                throw error;
            }
            throw new RuntimeException("AE2PR self-check failed", cause);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Failed to invoke ModSelfCheck", exception);
        }
    }

    private static void bindBlockEntities() {
        bindAEBlockEntity(
                ModBlocks.ME_NETWORK_ACCESS_HATCH,
                ModBlockEntities.ME_NETWORK_ACCESS_HATCH.get(),
                MENetworkAccessHatchBlockEntity.class,
                null);
        bindAEBlockEntity(
                ModBlocks.QUANTUM_ENTANGLEMENT_INTERFACE,
                ModBlockEntities.QUANTUM_ENTANGLEMENT_INTERFACE.get(),
                QuantumEntanglementInterfaceBlockEntity.class,
                null);
        bindAEBlockEntity(
                ModBlocks.BUDDING_ACCELERATOR,
                ModBlockEntities.BUDDING_ACCELERATOR.get(),
                BuddingAcceleratorBlockEntity.class,
                null);
        bindAEBlockEntity(
                ModBlocks.COMPUTATION_CONTROLLER,
                ModBlockEntities.COMPUTATION_CONTROLLER.get(),
                ComputationControllerBlockEntity.class,
                null);
        bindAEBlockEntity(
                ModBlocks.STABLE_APPLIED_ENERGY_CELL,
                ModBlockEntities.STABLE_APPLIED_ENERGY_CELL.get(),
                AECellBlockEntity.class,
                AECellBlockEntity::serverTick);
        bindAEBlockEntity(
                ModBlocks.SEQUENCE_FOLDING_APPLIED_ENERGY_CELL,
                ModBlockEntities.SEQUENCE_FOLDING_APPLIED_ENERGY_CELL.get(),
                AECellBlockEntity.class,
                AECellBlockEntity::serverTick);
        // 外部模块：ME Requester
        bindAEBlockEntity(
                ModBlocks.REDSTONE_REQUESTER.get(),
                ModItems.REDSTONE_REQUESTER.get(),
                ModBlockEntities.REDSTONE_REQUESTER.get(),
                RedstoneRequesterBlockEntity.class,
                null);
        for (MachineDefinition<?> machine : ModMachines.all()) {
            if (machine instanceof SingleblockMachineDefinition<?> singleblock) {
                singleblock.bindBlockEntity();
            }
        }
    }

    private static <E extends AEBaseBlockEntity, B extends AEBaseEntityBlock<E>> void bindAEBlockEntity(
            BlockSet<B> block,
            BlockEntityType<E> type,
            Class<E> entityClass,
            @Nullable BlockEntityTicker<E> serverTicker) {
        bindAEBlockEntity(block.get(), block.item(), type, entityClass, serverTicker);
    }

    private static <E extends AEBaseBlockEntity, B extends AEBaseEntityBlock<E>> void bindAEBlockEntity(
            B block,
            Item item,
            BlockEntityType<E> type,
            Class<E> entityClass,
            @Nullable BlockEntityTicker<E> serverTicker) {
        block.setBlockEntity(entityClass, type, null, serverTicker);
        AEBaseBlockEntity.registerBlockEntityItem(type, item);
    }
}
