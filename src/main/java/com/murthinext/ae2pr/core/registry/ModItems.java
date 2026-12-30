package com.murthinext.ae2pr.core.registry;

import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.api.text.Voltage;
import com.murthinext.ae2pr.core.config.ExtraConfig;
import com.murthinext.ae2pr.device.level_emitter.MultiLevelEmitterPartItem;
import com.murthinext.ae2pr.device.level_emitter.MultiThresholdLevelEmitterPartItem;
import com.murthinext.ae2pr.device.quantum_interface.QuantumEntanglementInterfacePartItem;
import com.murthinext.ae2pr.device.sky_dome.SkyDomeAnnihilationPlanePartItem;
import com.murthinext.ae2pr.item.CircuitTooltips;
import com.murthinext.ae2pr.item.ComputationCellComponentItem;
import com.murthinext.ae2pr.item.CrystalProcessorItem;
import com.murthinext.ae2pr.item.CrystalineItem;
import com.murthinext.ae2pr.item.angel_halo.AngelHaloItem;
import com.murthinext.ae2pr.item.cell.collapsed.CollapsedCellItem;
import com.murthinext.ae2pr.item.cell.filter.AdvancedFilterCellItem;
import com.murthinext.ae2pr.item.cell.filter.FilterCellItem;
import com.murthinext.ae2pr.item.dense_matter_cannon.DenseMatterCannonItem;
import com.murthinext.ae2pr.item.laser_pointer.LaserPointerItem;
import com.murthinext.ae2pr.item.matter_armor.MatterArmorItem;
import com.murthinext.ae2pr.item.matter_confinement_frame.MatterConfinementFrameItem;
import com.murthinext.ae2pr.item.proto_terminal.ProtoTerminalItem;
import com.murthinext.ae2pr.item.upgrade.BaseUpgradeCardItem;
import com.murthinext.ae2pr.item.upgrade.FormulaUpgradeCardItem;
import com.murthinext.ae2pr.item.upgrade.SuperStackCardItem;
import com.murthinext.ae2pr.third_party.merequester.RequesterConstants;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {

    private ModItems() {}

    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ae2pr.MODID);

    public static final RegistryObject<FilterCellItem> FILTER_CELL =
            ITEMS.register("filter_cell", () -> new FilterCellItem(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<AdvancedFilterCellItem> ADVANCED_FILTER_CELL =
            ITEMS.register("advanced_filter_cell", () -> new AdvancedFilterCellItem(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> PROTO_TERMINAL =
            ITEMS.register("proto_terminal", () -> new ProtoTerminalItem(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<AngelHaloItem> ANGEL_HALO =
            ITEMS.register("angel_halo", () -> new AngelHaloItem(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<DenseMatterCannonItem> DENSE_MATTER_CANNON =
            ITEMS.register("dense_matter_cannon", () -> new DenseMatterCannonItem(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<LaserPointerItem> LASER_POINTER =
            ITEMS.register("laser_pointer", () -> LaserPointerItem.normal(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<LaserPointerItem> HIGH_ENERGY_LASER_POINTER = ITEMS.register(
            "high_energy_laser_pointer", () -> LaserPointerItem.highEnergy(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<MatterArmorItem> MATTER_HELMET =
            ITEMS.register("matter_helmet", () -> new MatterArmorItem(ArmorItem.Type.HELMET, new Item.Properties()));

    public static final RegistryObject<MatterArmorItem> MATTER_CHESTPLATE = ITEMS.register(
            "matter_chestplate", () -> new MatterArmorItem(ArmorItem.Type.CHESTPLATE, new Item.Properties()));

    public static final RegistryObject<MatterArmorItem> MATTER_LEGGINGS = ITEMS.register(
            "matter_leggings", () -> new MatterArmorItem(ArmorItem.Type.LEGGINGS, new Item.Properties()));

    public static final RegistryObject<MatterArmorItem> MATTER_BOOTS =
            ITEMS.register("matter_boots", () -> new MatterArmorItem(ArmorItem.Type.BOOTS, new Item.Properties()));

    public static final RegistryObject<SuperStackCardItem> SUPER_STACK_CARD =
            ITEMS.register("super_stack_card", () -> new SuperStackCardItem(new Item.Properties()));

    public static final RegistryObject<BaseUpgradeCardItem> PAST_BASE_CARD = ITEMS.register(
            "past_base_card", () -> new BaseUpgradeCardItem(new Item.Properties(), ExtraConfig.PAST_BASE));

    public static final RegistryObject<FormulaUpgradeCardItem> PAST_SPEED_CARD = ITEMS.register(
            "past_speed_card", () -> new FormulaUpgradeCardItem(new Item.Properties(), ExtraConfig.PAST_SPEED));

    public static final RegistryObject<FormulaUpgradeCardItem> PAST_PARALLEL_CARD = ITEMS.register(
            "past_parallel_card", () -> new FormulaUpgradeCardItem(new Item.Properties(), ExtraConfig.PAST_PARALLEL));

    public static final RegistryObject<FormulaUpgradeCardItem> PAST_ENERGY_CARD = ITEMS.register(
            "past_energy_card", () -> new FormulaUpgradeCardItem(new Item.Properties(), ExtraConfig.PAST_ENERGY));

    public static final RegistryObject<BaseUpgradeCardItem> AEV_BASE_CARD =
            ITEMS.register("aev_base_card", () -> new BaseUpgradeCardItem(new Item.Properties(), ExtraConfig.AEV_BASE));

    public static final RegistryObject<FormulaUpgradeCardItem> AEV_SPEED_CARD = ITEMS.register(
            "aev_speed_card", () -> new FormulaUpgradeCardItem(new Item.Properties(), ExtraConfig.AEV_SPEED));

    public static final RegistryObject<FormulaUpgradeCardItem> AEV_PARALLEL_CARD = ITEMS.register(
            "aev_parallel_card", () -> new FormulaUpgradeCardItem(new Item.Properties(), ExtraConfig.AEV_PARALLEL));

    public static final RegistryObject<FormulaUpgradeCardItem> AEV_ENERGY_CARD = ITEMS.register(
            "aev_energy_card", () -> new FormulaUpgradeCardItem(new Item.Properties(), ExtraConfig.AEV_ENERGY));

    public static final RegistryObject<CollapsedCellItem> COLLAPSED_ITEM_STORAGE_CELL = ITEMS.register(
            "collapsed_item_storage_cell", () -> new CollapsedCellItem(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<ComputationCellComponentItem> COMPUTATION_CELL_COMPONENT_1TOPS = ITEMS.register(
            "computation_cell_component_1tops",
            () -> new ComputationCellComponentItem(new Item.Properties(), CircuitTooltips.pastTier(0), Voltage.PAST));

    public static final RegistryObject<ComputationCellComponentItem> COMPUTATION_CELL_COMPONENT_4TOPS = ITEMS.register(
            "computation_cell_component_4tops",
            () -> new ComputationCellComponentItem(new Item.Properties(), CircuitTooltips.pastTier(1), Voltage.PAST));

    public static final RegistryObject<ComputationCellComponentItem> COMPUTATION_CELL_COMPONENT_16TOPS = ITEMS.register(
            "computation_cell_component_16tops",
            () -> new ComputationCellComponentItem(new Item.Properties(), CircuitTooltips.pastTier(2), Voltage.PAST));

    public static final RegistryObject<ComputationCellComponentItem> COMPUTATION_CELL_COMPONENT_64TOPS = ITEMS.register(
            "computation_cell_component_64tops",
            () -> new ComputationCellComponentItem(new Item.Properties(), CircuitTooltips.pastTier(3), Voltage.PAST));

    public static final RegistryObject<ComputationCellComponentItem> COMPUTATION_CELL_COMPONENT_256TOPS =
            ITEMS.register(
                    "computation_cell_component_256tops",
                    () -> new ComputationCellComponentItem(
                            new Item.Properties(), ComputationCellComponentItem.AEV, Voltage.PAST));

    public static final RegistryObject<MultiLevelEmitterPartItem> MULTI_LEVEL_EMITTER =
            ITEMS.register("multi_level_emitter", () -> new MultiLevelEmitterPartItem(new Item.Properties()));

    public static final RegistryObject<SkyDomeAnnihilationPlanePartItem> SKY_DOME_ANNIHILATION_PLANE = ITEMS.register(
            "sky_dome_annihilation_plane", () -> new SkyDomeAnnihilationPlanePartItem(new Item.Properties()));

    public static final RegistryObject<QuantumEntanglementInterfacePartItem> QUANTUM_ENTANGLEMENT_INTERFACE_PART =
            ITEMS.register(
                    "quantum_entanglement_interface_part",
                    () -> new QuantumEntanglementInterfacePartItem(new Item.Properties()));

    public static final RegistryObject<MultiThresholdLevelEmitterPartItem> MULTI_THRESHOLD_LEVEL_EMITTER =
            ITEMS.register(
                    "multi_threshold_level_emitter",
                    () -> new MultiThresholdLevelEmitterPartItem(new Item.Properties()));

    public static final RegistryObject<Item> FINE_FLUIX_WIRE =
            ITEMS.register("fine_fluix_wire", () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> LASER_EMITTER =
            ITEMS.register("laser_emitter", () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> HIGH_ENERGY_LASER_EMITTER =
            ITEMS.register("high_energy_laser_emitter", () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> CARBON_FIBER =
            ITEMS.register("carbon_fiber", () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> CARBON_FIBER_PLATE =
            ITEMS.register("carbon_fiber_plate", () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> ANTI_REACTION_STABILIZING_PLATE =
            ITEMS.register("anti_reaction_stabilizing_plate", () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> SINGLE_PLATE_PRESS =
            ITEMS.register("single_plate_press", () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> LOGISTICS_PROCESSOR_PRESS =
            ITEMS.register("logistics_processor_press", () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> PRINTED_LOGISTICS_PROCESSOR =
            ITEMS.register("printed_logistics_processor", () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> LOGISTICS_PROCESSOR =
            ITEMS.register("logistics_processor", () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> DIAMOND_WAFER =
            ITEMS.register("diamond_wafer", () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> DIAMOND_SOC_WAFER =
            ITEMS.register("diamond_soc_wafer", () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> DIAMOND_SOC =
            ITEMS.register("diamond_soc", () -> new Item(new Item.Properties()));

    public static final RegistryObject<CrystalProcessorItem> CRYSTAL_PROCESSOR = ITEMS.register(
            "crystal_processor",
            () -> new CrystalProcessorItem(new Item.Properties(), CircuitTooltips.pastTier(2), Voltage.XPV));

    public static final RegistryObject<CrystalProcessorItem> CRYSTAL_PROCESSOR_ASSEMBLY = ITEMS.register(
            "crystal_processor_assembly",
            () -> new CrystalProcessorItem(new Item.Properties(), CircuitTooltips.pastTier(3), Voltage.XPV));

    public static final RegistryObject<CrystalProcessorItem> CRYSTAL_PROCESSOR_COMPUTER = ITEMS.register(
            "crystal_processor_computer",
            () -> new CrystalProcessorItem(new Item.Properties(), Voltage.AEV.name(), Voltage.XPV));

    public static final RegistryObject<CrystalProcessorItem> CRYSTAL_PROCESSOR_MAINFRAME = ITEMS.register(
            "crystal_processor_mainframe",
            () -> new CrystalProcessorItem(new Item.Properties(), Voltage.XPV.name(), Voltage.XPV));

    public static final RegistryObject<Item> ZIRCON_CIRCUIT_BOARD =
            ITEMS.register("zircon_circuit_board", () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> ZIRCON_PRINTED_CIRCUIT_BOARD =
            ITEMS.register("zircon_printed_circuit_board", () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> MAYBE_SINGULARITY =
            ITEMS.register("maybe_singularity", () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> UNCHARGED_SINGULARITY =
            ITEMS.register("uncharged_singularity", () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> HIGH_ENERGY_SINGULARITY =
            ITEMS.register("high_energy_singularity", () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> HYPER_ENERGY_SINGULARITY =
            ITEMS.register("hyper_energy_singularity", () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> STELLAR_ENERGY_SINGULARITY =
            ITEMS.register("stellar_energy_singularity", () -> new Item(new Item.Properties()));

    public static final RegistryObject<MatterConfinementFrameItem> MATTER_CONFINEMENT_FRAME =
            ITEMS.register("matter_confinement_frame", () -> new MatterConfinementFrameItem(new Item.Properties()));

    public static RegistryObject<BucketItem> ALIEN_LAVA_BUCKET;

    public static final RegistryObject<Item> ZIRCON = ITEMS.register("zircon", () -> new Item(new Item.Properties()));

    public static final RegistryObject<CrystalineItem> CRYSTALINE =
            ITEMS.register("crystaline", () -> new CrystalineItem(new Item.Properties()));

    public static final RegistryObject<Item> SCULK_CRYSTAL =
            ITEMS.register("sculk_crystal", () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> DEEP_DARK_SCULK_CRYSTAL =
            ITEMS.register("deep_dark_sculk_crystal", () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> ECHO_CRYSTAL =
            ITEMS.register("echo_crystal", () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> RESONANT_ECHO_CRYSTAL =
            ITEMS.register("resonant_echo_crystal", () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> RESONANT_STONE =
            ITEMS.register("resonant_stone", () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> ZIRCON_BRICK =
            ITEMS.register("zircon_brick", () -> new Item(new Item.Properties()));

    // 外部模块：ME Requester
    public static final RegistryObject<BlockItem> REDSTONE_REQUESTER = ITEMS.register(
            RequesterConstants.REQUESTER_ID,
            () -> new BlockItem(ModBlocks.REDSTONE_REQUESTER.get(), new Item.Properties()));
}
