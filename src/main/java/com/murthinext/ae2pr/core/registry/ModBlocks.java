package com.murthinext.ae2pr.core.registry;

import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.api.def.BlockGroup;
import com.murthinext.ae2pr.api.def.BlockModel;
import com.murthinext.ae2pr.api.def.BlockProperties;
import com.murthinext.ae2pr.api.def.BlockRegistry;
import com.murthinext.ae2pr.api.def.BlockSet;
import com.murthinext.ae2pr.api.def.ItemModel;
import com.murthinext.ae2pr.api.def.LootSpec;
import com.murthinext.ae2pr.api.def.ToolTier;
import com.murthinext.ae2pr.api.material.Form;
import com.murthinext.ae2pr.api.material.Material;
import com.murthinext.ae2pr.api.multiblock.module.ModuleDefinition;
import com.murthinext.ae2pr.block.casing.CarbonFiberMachineFrameBlock;
import com.murthinext.ae2pr.block.cauldron.RebirthCauldronBlock;
import com.murthinext.ae2pr.block.feature.EnergyCoreBlock;
import com.murthinext.ae2pr.block.feature.FacingFormedActiveBlock;
import com.murthinext.ae2pr.block.feature.FormedActiveBlock;
import com.murthinext.ae2pr.block.feature.PipeBlock;
import com.murthinext.ae2pr.block.feature.filter_press.FilterPressPlateBlock;
import com.murthinext.ae2pr.block.feature.molecular_assembly_core.MolecularAssemblyCoreBlock;
import com.murthinext.ae2pr.block.fluid.alien_lava.AlienLavaBlock;
import com.murthinext.ae2pr.block.machine_part.MEDataLinkHatchBlock;
import com.murthinext.ae2pr.block.machine_part.MENetworkAccessHatchBlock;
import com.murthinext.ae2pr.block.machine_part.MEPatternBufferBlock;
import com.murthinext.ae2pr.block.machine_part.MEPatternBufferMirrorBlock;
import com.murthinext.ae2pr.block.machine_part.MachinePartBlock;
import com.murthinext.ae2pr.block.machine_part.MachinePartBlock.Storage;
import com.murthinext.ae2pr.block.machine_part.MachinePartBlock.Tier;
import com.murthinext.ae2pr.block.ore.MeteoriteOreBlock;
import com.murthinext.ae2pr.block.sculk.BuddingSculkCrystalBlock;
import com.murthinext.ae2pr.block.sculk.BuddingSculkCrystalBlock.Quality;
import com.murthinext.ae2pr.block.sculk.SculkCrystalClusterBlock;
import com.murthinext.ae2pr.device.budding_accelerator.BuddingAcceleratorBlock;
import com.murthinext.ae2pr.device.computation_controller.ComputationControllerBlock;
import com.murthinext.ae2pr.device.energy_cell.AECellBlock;
import com.murthinext.ae2pr.device.energy_cell.AECellBlockItem;
import com.murthinext.ae2pr.device.energy_cell.AECellTier;
import com.murthinext.ae2pr.device.quantum_interface.QuantumEntanglementInterfaceBlock;
import com.murthinext.ae2pr.machine.crystal_assembly_line.CrystalAssemblyLine;
import com.murthinext.ae2pr.machine.crystal_reactor.CrystalReactor;
import com.murthinext.ae2pr.third_party.merequester.RedstoneRequesterBlock;
import com.murthinext.ae2pr.third_party.merequester.RequesterConstants;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.GlassBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

public final class ModBlocks {

    private ModBlocks() {}

    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ae2pr.MODID);

    static final BlockRegistry REGISTRY = new BlockRegistry(BLOCKS, ModItems.ITEMS);

    public static BlockSet<Block> CRYSTAL_REINFORCED_COMPOSITE_MACHINE_CASING;
    public static BlockSet<Block> CRYSTAL_ASSEMBLY_LINE_CASING;
    public static BlockSet<Block> CRYSTAL_ASSEMBLY_LINE_UNIT;
    public static BlockSet<Block> CRYSTAL_ASSEMBLY_LINE_CHARGING_UNIT;
    public static BlockSet<Block> CRYSTAL_ASSEMBLY_LINE_ADVANCED_CHARGING_UNIT;
    public static BlockSet<Block> CRYSTAL_ASSEMBLY_LINE_PARALLEL_UNIT;
    public static BlockSet<Block> CRYSTAL_ASSEMBLY_LINE_SPEED_UNIT;
    public static BlockSet<Block> CRYSTAL_ASSEMBLY_LINE_GRATING;
    public static BlockSet<GlassBlock> CRYSTAL_GLASS;
    public static BlockSet<GlassBlock> FIREPROOF_CRYSTAL_GLASS;
    public static BlockSet<GlassBlock> REINFORCED_GLASS;
    public static BlockSet<GlassBlock> QUANTUM_CONTAINMENT_GLASS;
    public static MachinePartSet QUARTZ_PARTS;
    public static MachinePartSet AEV_PARTS;
    public static MachinePartSet XPV_PARTS;
    private static List<MachinePartSet> TIERS;
    public static BlockSet<Block> AEV_MACHINE_CASING;
    public static BlockSet<Block> XPV_MACHINE_CASING;
    public static BlockSet<CarbonFiberMachineFrameBlock> CARBON_FIBER_MACHINE_FRAME;
    public static BlockSet<Block> CRYSTAL_ENERGY_AGGREGATION_CASING;
    public static BlockSet<Block> CRYSTAL_ENERGY_INJECTION_CASING;
    public static BlockSet<Block> MASS_AGGREGATION_CASING;
    public static BlockSet<FormedActiveBlock> DENSE_MATTER_FRAME;
    public static BlockSet<Block> PHASE_CHANGE_HEAT_VENT;
    public static BlockSet<FacingFormedActiveBlock> FOCUSING_UNIT;
    public static BlockSet<FormedActiveBlock> MATTER_ENERGY_RESONANCE_COIL;
    public static BlockSet<Block> ZIRCONIUM_IRON_ALLOY_MACHINE_CASING;
    public static BlockSet<Block> POTENTIAL_STORAGE_BLOCK;
    public static BlockSet<MENetworkAccessHatchBlock> ME_NETWORK_ACCESS_HATCH;
    public static BlockSet<MEDataLinkHatchBlock> ME_DATA_LINK_HATCH;
    public static BlockSet<MEPatternBufferBlock> ME_PATTERN_BUFFER;
    public static BlockSet<MEPatternBufferMirrorBlock> ME_PATTERN_BUFFER_MIRROR;
    public static BlockSet<QuantumEntanglementInterfaceBlock> QUANTUM_ENTANGLEMENT_INTERFACE;
    public static BlockSet<Block> LOGISTICS_CONTROL_CASING;
    public static BlockSet<AlienLavaBlock> ALIEN_LAVA;
    public static BlockSet<MeteoriteOreBlock> METEORITE_IRON_ORE;
    public static BlockSet<MeteoriteOreBlock> METEORITE_COPPER_ORE;
    public static BlockSet<MeteoriteOreBlock> METEORITE_GOLD_ORE;
    public static BlockSet<MeteoriteOreBlock> METEORITE_LAPIS_ORE;
    public static BlockSet<MeteoriteOreBlock> METEORITE_DIAMOND_ORE;
    public static BlockSet<MeteoriteOreBlock> METEORITE_EMERALD_ORE;
    public static BlockSet<MeteoriteOreBlock> METEORITE_ZIRCON_ORE;
    public static BlockSet<BuddingSculkCrystalBlock> FLAWLESS_BUDDING_SCULK_CRYSTAL;
    public static BlockSet<BuddingSculkCrystalBlock> FLAWED_BUDDING_SCULK_CRYSTAL;
    public static BlockSet<BuddingSculkCrystalBlock> CHIPPED_BUDDING_SCULK_CRYSTAL;
    public static BlockSet<BuddingSculkCrystalBlock> DAMAGED_BUDDING_SCULK_CRYSTAL;
    public static BlockSet<SculkCrystalClusterBlock> SMALL_SCULK_CRYSTAL_BUD;
    public static BlockSet<SculkCrystalClusterBlock> MEDIUM_SCULK_CRYSTAL_BUD;
    public static BlockSet<SculkCrystalClusterBlock> LARGE_SCULK_CRYSTAL_BUD;
    public static BlockSet<SculkCrystalClusterBlock> SCULK_CRYSTAL_CLUSTER;
    public static BlockSet<Block> SCULK_CRYSTAL_BLOCK;
    public static BlockSet<Block> METEOR_STEEL_BLOCK;
    public static BlockSet<PipeBlock> METEOR_STEEL_PIPE_BLOCK;
    public static BlockSet<PipeBlock> STRONTIUM_PIPE_BLOCK;
    public static BlockSet<Block> ZIRCON_BLOCK;
    public static BlockSet<Block> DENSE_SKY_STONE_BLOCK;
    public static BlockSet<FilterPressPlateBlock> FILTER_PRESS_PLATE;
    public static BlockSet<BuddingAcceleratorBlock> BUDDING_ACCELERATOR;
    public static BlockSet<ComputationControllerBlock> COMPUTATION_CONTROLLER;
    public static BlockSet<AECellBlock> STABLE_APPLIED_ENERGY_CELL;
    public static BlockSet<AECellBlock> SEQUENCE_FOLDING_APPLIED_ENERGY_CELL;
    public static BlockSet<MolecularAssemblyCoreBlock> MOLECULAR_ASSEMBLY_CORE;
    public static BlockSet<EnergyCoreBlock> HIGH_ENERGY_CORE;
    public static BlockSet<EnergyCoreBlock> HYPER_ENERGY_CORE;
    public static BlockSet<EnergyCoreBlock> STELLAR_ENERGY_CORE;
    public static BlockSet<Block> ZIRCONIA_CORUNDUM_BRICKS;
    public static BlockSet<RebirthCauldronBlock> REBIRTH_CAULDRON;

    // 外部模块：ME Requester
    public static final RegistryObject<RedstoneRequesterBlock> REDSTONE_REQUESTER =
            BLOCKS.register(RequesterConstants.REQUESTER_ID, RedstoneRequesterBlock::new);

    public static void register() {
        registerAssemblyLine();
        registerMachineParts();
        registerCasings();
        registerOres();
        registerSculk();
        registerCauldron();
        registerStorage();
        registerDevices();
    }

    private static void registerAssemblyLine() {
        CRYSTAL_REINFORCED_COMPOSITE_MACHINE_CASING = REGISTRY.define("crystal_reinforced_composite_machine_casing")
                .group(BlockGroup.CASING)
                .properties(ModBlocks::casingProperties)
                .disassemblable()
                .register();

        CRYSTAL_ASSEMBLY_LINE_CASING = REGISTRY.define("crystal_assembly_line_casing")
                .group(BlockGroup.FEATURE)
                .properties(ModBlocks::casingProperties)
                .disassemblable()
                .modelPath("block/crystal_assembly_line/crystal_assembly_line_casing")
                .itemModel(ItemModel.PARENT)
                .itemParent("block/crystal_assembly_line/crystal_assembly_line_casing")
                .register();

        CRYSTAL_ASSEMBLY_LINE_UNIT = REGISTRY.define("crystal_assembly_line_unit")
                .group(BlockGroup.FEATURE)
                .block(CrystalAssemblyLine::createUnit)
                .model(BlockModel.ASSEMBLY_UNIT)
                .itemModel(ItemModel.PARENT)
                .itemParent("block/crystal_assembly_line/crystal_assembly_line_unit")
                .register();

        CRYSTAL_ASSEMBLY_LINE_CHARGING_UNIT =
                assemblyLineModule("crystal_assembly_line_charging_unit", ModuleDefinition.of(ModModules.CHARGING, 1));
        CRYSTAL_ASSEMBLY_LINE_ADVANCED_CHARGING_UNIT = assemblyLineModule(
                "crystal_assembly_line_advanced_charging_unit", ModuleDefinition.of(ModModules.CHARGING, 2));
        CRYSTAL_ASSEMBLY_LINE_PARALLEL_UNIT =
                assemblyLineModule("crystal_assembly_line_parallel_unit", ModuleDefinition.of(ModModules.PARALLEL, 1));
        CRYSTAL_ASSEMBLY_LINE_SPEED_UNIT =
                assemblyLineModule("crystal_assembly_line_speed_unit", ModuleDefinition.of(ModModules.SPEED, 1));

        CRYSTAL_ASSEMBLY_LINE_GRATING = REGISTRY.define("crystal_assembly_line_grating")
                .group(BlockGroup.FEATURE)
                .properties(ModBlocks::casingProperties)
                .disassemblable()
                .modelPath("block/crystal_assembly_line/crystal_assembly_line_grating")
                .itemModel(ItemModel.PARENT)
                .itemParent("block/crystal_assembly_line/crystal_assembly_line_grating")
                .register();

        CRYSTAL_GLASS = REGISTRY.define("crystal_glass")
                .group(BlockGroup.GLASS)
                .properties(() -> BlockProperties.glass(MapColor.COLOR_LIGHT_BLUE))
                .disassemblableGlass()
                .register();

        FIREPROOF_CRYSTAL_GLASS = REGISTRY.define("fireproof_crystal_glass")
                .group(BlockGroup.GLASS)
                .properties(() -> BlockProperties.glass(MapColor.COLOR_ORANGE))
                .disassemblableGlass()
                .register();

        REINFORCED_GLASS = REGISTRY.define("reinforced_glass")
                .group(BlockGroup.GLASS)
                .properties(() -> BlockProperties.glass(MapColor.COLOR_BLACK))
                .disassemblableGlass()
                .register();

        QUANTUM_CONTAINMENT_GLASS = REGISTRY.define("quantum_containment_glass")
                .group(BlockGroup.GLASS)
                .properties(() -> BlockProperties.glass(MapColor.COLOR_BLACK))
                .disassemblableGlass()
                .register();
    }

    private static BlockSet<Block> assemblyLineModule(String path, ModuleDefinition module) {
        return REGISTRY.define(path)
                .group(BlockGroup.FEATURE)
                .block(() -> CrystalAssemblyLine.createModule(module))
                .model(BlockModel.ASSEMBLY_UNIT)
                .itemModel(ItemModel.PARENT)
                .itemParent("block/crystal_assembly_line/" + path)
                .register();
    }

    private static void registerMachineParts() {
        QUARTZ_PARTS = registerTier(Tier.QUARTZ);
        AEV_PARTS = registerTier(Tier.AEV);
        XPV_PARTS = registerTier(Tier.XPV);
        TIERS = List.of(QUARTZ_PARTS, AEV_PARTS, XPV_PARTS);
    }

    private static void registerCasings() {
        AEV_MACHINE_CASING = REGISTRY.define("aev_machine_casing")
                .group(BlockGroup.CASING)
                .properties(ModBlocks::casingProperties)
                .disassemblable()
                .register();

        XPV_MACHINE_CASING = REGISTRY.define("xpv_machine_casing")
                .group(BlockGroup.CASING)
                .properties(ModBlocks::casingProperties)
                .disassemblable()
                .register();

        CARBON_FIBER_MACHINE_FRAME = REGISTRY.define("carbon_fiber_machine_frame")
                .group(BlockGroup.CASING)
                .block(CarbonFiberMachineFrameBlock::new)
                .register();

        CRYSTAL_ENERGY_AGGREGATION_CASING = REGISTRY.define("crystal_energy_aggregation_casing")
                .group(BlockGroup.CASING)
                .properties(ModBlocks::casingProperties)
                .disassemblable()
                .register();

        CRYSTAL_ENERGY_INJECTION_CASING = REGISTRY.define("crystal_energy_injection_casing")
                .group(BlockGroup.CASING)
                .properties(ModBlocks::casingProperties)
                .disassemblable()
                .register();

        MASS_AGGREGATION_CASING = REGISTRY.define("mass_aggregation_casing")
                .group(BlockGroup.CASING)
                .properties(ModBlocks::casingProperties)
                .disassemblable()
                .register();

        DENSE_MATTER_FRAME = REGISTRY.define("dense_matter_frame")
                .group(BlockGroup.FEATURE)
                .properties(ModBlocks::casingProperties)
                .block(properties -> new FormedActiveBlock(properties, 7, 13))
                .model(BlockModel.FORMED_ACTIVE)
                .register();

        PHASE_CHANGE_HEAT_VENT = REGISTRY.define("phase_change_heat_vent")
                .group(BlockGroup.FEATURE)
                .properties(ModBlocks::casingProperties)
                .disassemblable()
                .register();

        FOCUSING_UNIT = REGISTRY.define("focusing_unit")
                .group(BlockGroup.FEATURE)
                .properties(ModBlocks::casingProperties)
                .block(properties -> new FacingFormedActiveBlock(properties, 9, 15))
                .model(BlockModel.FACING6_FORMED_ACTIVE)
                .register();

        MATTER_ENERGY_RESONANCE_COIL = REGISTRY.define("matter_energy_resonance_coil")
                .group(BlockGroup.FEATURE)
                .properties(ModBlocks::casingProperties)
                .block(properties -> new FormedActiveBlock(properties, 8, 15))
                .model(BlockModel.FORMED_ACTIVE)
                .register();

        ZIRCONIUM_IRON_ALLOY_MACHINE_CASING = REGISTRY.define("zirconium_iron_alloy_machine_casing")
                .group(BlockGroup.CASING)
                .properties(ModBlocks::casingProperties)
                .disassemblable()
                .register();

        POTENTIAL_STORAGE_BLOCK = REGISTRY.define("potential_storage_block")
                .group(BlockGroup.CASING)
                .properties(ModBlocks::casingProperties)
                .disassemblable()
                .register();

        ME_NETWORK_ACCESS_HATCH = REGISTRY.define("me_network_access_hatch")
                .group(BlockGroup.MACHINE_PART)
                .block(MENetworkAccessHatchBlock::new)
                .model(BlockModel.FORMED6)
                .modelPath("block/me_network_access_hatch/me_network_access_hatch")
                .itemModel(ItemModel.NESTED)
                .register();

        ME_DATA_LINK_HATCH = REGISTRY.define("me_data_link_hatch")
                .group(BlockGroup.MACHINE_PART)
                .block(MEDataLinkHatchBlock::new)
                .model(BlockModel.FORMED6)
                .modelPath("block/me_data_link_hatch")
                .register();

        ME_PATTERN_BUFFER = REGISTRY.define("me_pattern_buffer")
                .group(BlockGroup.MACHINE_PART)
                .block(MEPatternBufferBlock::new)
                .model(BlockModel.FORMED6)
                .modelPath("block/me_pattern_buffer")
                .loot(LootSpec.custom())
                .register();

        ME_PATTERN_BUFFER_MIRROR = REGISTRY.define("me_pattern_buffer_mirror")
                .group(BlockGroup.MACHINE_PART)
                .block(MEPatternBufferMirrorBlock::new)
                .model(BlockModel.FORMED6)
                .modelPath("block/me_pattern_buffer_mirror")
                .register();

        QUANTUM_ENTANGLEMENT_INTERFACE = REGISTRY.define("quantum_entanglement_interface")
                .group(BlockGroup.NONE)
                .block(QuantumEntanglementInterfaceBlock::new)
                .toolTier(ToolTier.IRON)
                .register();

        LOGISTICS_CONTROL_CASING = REGISTRY.define("logistics_control_casing")
                .group(BlockGroup.FEATURE)
                .properties(() -> BlockProperties.metal(MapColor.COLOR_PURPLE))
                .disassemblable()
                .register();
    }

    private static void registerOres() {
        ALIEN_LAVA = REGISTRY.define("alien_lava")
                .group(BlockGroup.NONE)
                .block(() -> new AlienLavaBlock(
                        ModFluids.ALIEN_LAVA,
                        Block.Properties.of()
                                .mapColor(MapColor.FIRE)
                                .replaceable()
                                .noCollission()
                                .randomTicks()
                                .strength(100.0F)
                                .pushReaction(PushReaction.DESTROY)
                                .lightLevel(state -> 15)
                                .noLootTable()))
                .noItem()
                .model(BlockModel.SIMPLE)
                .loot(LootSpec.none())
                .automaticToolTags(false)
                .register();

        METEORITE_IRON_ORE = meteoriteOre("meteorite_iron_ore", ConstantInt.of(0), LootSpec.ore(() -> Items.RAW_IRON));
        METEORITE_COPPER_ORE = meteoriteOre("meteorite_copper_ore", ConstantInt.of(0), LootSpec.copperOre());
        METEORITE_GOLD_ORE = meteoriteOre("meteorite_gold_ore", ConstantInt.of(0), LootSpec.ore(() -> Items.RAW_GOLD));
        METEORITE_LAPIS_ORE = meteoriteOre("meteorite_lapis_ore", UniformInt.of(2, 5), LootSpec.lapisOre());
        METEORITE_DIAMOND_ORE =
                meteoriteOre("meteorite_diamond_ore", UniformInt.of(3, 7), LootSpec.ore(() -> Items.DIAMOND));
        METEORITE_EMERALD_ORE =
                meteoriteOre("meteorite_emerald_ore", UniformInt.of(3, 7), LootSpec.ore(() -> Items.EMERALD));
        METEORITE_ZIRCON_ORE =
                meteoriteOre("meteorite_zircon_ore", UniformInt.of(3, 7), LootSpec.ore(() -> ModItems.ZIRCON.get()));
    }

    private static BlockSet<MeteoriteOreBlock> meteoriteOre(String path, IntProvider xpRange, LootSpec loot) {
        return REGISTRY.define(path)
                .group(BlockGroup.ORE)
                .properties(ModBlocks::meteoriteOreProperties)
                .block(properties -> new MeteoriteOreBlock(properties, xpRange))
                .toolTier(ToolTier.IRON)
                .loot(loot)
                .register();
    }

    private static void registerSculk() {
        FLAWLESS_BUDDING_SCULK_CRYSTAL = buddingSculkCrystal(
                "flawless_budding_sculk_crystal",
                Quality.FLAWLESS,
                LootSpec.single(() -> FLAWED_BUDDING_SCULK_CRYSTAL.get()));
        FLAWED_BUDDING_SCULK_CRYSTAL = buddingSculkCrystal(
                "flawed_budding_sculk_crystal",
                Quality.FLAWED,
                LootSpec.budding(() -> CHIPPED_BUDDING_SCULK_CRYSTAL.get()));
        CHIPPED_BUDDING_SCULK_CRYSTAL = buddingSculkCrystal(
                "chipped_budding_sculk_crystal",
                Quality.CHIPPED,
                LootSpec.budding(() -> DAMAGED_BUDDING_SCULK_CRYSTAL.get()));
        DAMAGED_BUDDING_SCULK_CRYSTAL = buddingSculkCrystal(
                "damaged_budding_sculk_crystal", Quality.DAMAGED, LootSpec.budding(() -> SCULK_CRYSTAL_BLOCK.get()));

        SMALL_SCULK_CRYSTAL_BUD = sculkCrystalCluster("small_sculk_crystal_bud", 3, 4, SoundType.SMALL_AMETHYST_BUD, 1);
        MEDIUM_SCULK_CRYSTAL_BUD =
                sculkCrystalCluster("medium_sculk_crystal_bud", 4, 3, SoundType.MEDIUM_AMETHYST_BUD, 2);
        LARGE_SCULK_CRYSTAL_BUD = sculkCrystalCluster("large_sculk_crystal_bud", 5, 3, SoundType.LARGE_AMETHYST_BUD, 4);
        SCULK_CRYSTAL_CLUSTER = sculkCrystalCluster("sculk_crystal_cluster", 7, 3, SoundType.AMETHYST_CLUSTER, 5);
    }

    private static void registerCauldron() {
        REBIRTH_CAULDRON = REGISTRY.define("rebirth_cauldron")
                .group(BlockGroup.NONE)
                .properties(() -> BlockProperties.cauldron().lightLevel(state -> RebirthCauldronBlock.LIGHT_LEVEL))
                .block(RebirthCauldronBlock::new)
                .noItem()
                .loot(LootSpec.single(() -> Items.CAULDRON))
                .register();
    }

    private static void registerStorage() {
        SCULK_CRYSTAL_BLOCK = REGISTRY.define("sculk_crystal_block")
                .group(BlockGroup.STORAGE_BLOCK)
                .properties(ModBlocks::sculkCrystalBlockProperties)
                .block(Block::new)
                .register();

        METEOR_STEEL_BLOCK = REGISTRY.define("meteor_steel_block")
                .group(BlockGroup.STORAGE_BLOCK)
                .properties(() -> BlockProperties.storageBlock(MapColor.METAL))
                .block(Block::new)
                .toolTier(ToolTier.STONE)
                .register();

        METEOR_STEEL_PIPE_BLOCK =
                pipe("meteor_steel_pipe_block", "meteor_steel", () -> ModMaterials.METEOR_STEEL, 5, MapColor.METAL);
        STRONTIUM_PIPE_BLOCK =
                pipe("strontium_pipe_block", "strontium", () -> ModMaterials.STRONTIUM, 17, MapColor.QUARTZ);

        ZIRCON_BLOCK = REGISTRY.define("zircon_block")
                .group(BlockGroup.STORAGE_BLOCK)
                .properties(() -> BlockProperties.storageBlock(MapColor.COLOR_LIGHT_GRAY))
                .block(Block::new)
                .toolTier(ToolTier.STONE)
                .register();

        DENSE_SKY_STONE_BLOCK = REGISTRY.define("dense_sky_stone_block")
                .group(BlockGroup.STORAGE_BLOCK)
                .properties(() -> Block.Properties.of()
                        .mapColor(MapColor.STONE)
                        .strength(5.0F, 150.0F)
                        .sound(SoundType.STONE)
                        .requiresCorrectToolForDrops())
                .block(Block::new)
                .toolTier(ToolTier.IRON)
                .register();

        FILTER_PRESS_PLATE = REGISTRY.define("filter_press_plate")
                .group(BlockGroup.FEATURE)
                .properties(ModBlocks::casingProperties)
                .block(FilterPressPlateBlock::new)
                .model(BlockModel.NONE)
                .itemModel(ItemModel.NESTED)
                .toolTier(ToolTier.STONE)
                .register();

        MOLECULAR_ASSEMBLY_CORE = REGISTRY.define("molecular_assembly_core")
                .group(BlockGroup.FEATURE)
                .block(MolecularAssemblyCoreBlock::new)
                .toolTier(ToolTier.STONE)
                .register();

        HIGH_ENERGY_CORE = REGISTRY.define("high_energy_core")
                .group(BlockGroup.FEATURE)
                .block(CrystalReactor::createCoreBlock)
                .model(BlockModel.LIT)
                .register();

        HYPER_ENERGY_CORE = REGISTRY.define("hyper_energy_core")
                .group(BlockGroup.FEATURE)
                .properties(ModBlocks::casingProperties)
                .block(properties -> new EnergyCoreBlock(EnergyCoreBlock.Tier.HYPER, properties))
                .model(BlockModel.LIT)
                .register();

        STELLAR_ENERGY_CORE = REGISTRY.define("stellar_energy_core")
                .group(BlockGroup.FEATURE)
                .properties(ModBlocks::casingProperties)
                .block(properties -> new EnergyCoreBlock(EnergyCoreBlock.Tier.STELLAR, properties))
                .model(BlockModel.LIT)
                .register();

        ZIRCONIA_CORUNDUM_BRICKS = REGISTRY.define("zirconia_corundum_bricks")
                .group(BlockGroup.CASING)
                .properties(BlockProperties::stone)
                .disassemblable()
                .toolTier(ToolTier.STONE)
                .register();
    }

    private static void registerDevices() {
        BUDDING_ACCELERATOR = REGISTRY.define("budding_accelerator")
                .group(BlockGroup.NONE)
                .properties(() -> BlockProperties.metal(MapColor.COLOR_BLUE))
                .block(BuddingAcceleratorBlock::new)
                .model(BlockModel.TOP_FACING)
                .toolTier(ToolTier.STONE)
                .register();

        COMPUTATION_CONTROLLER = REGISTRY.define("computation_controller")
                .group(BlockGroup.NONE)
                .block(ComputationControllerBlock::new)
                .model(BlockModel.CONTROLLER)
                .modelPath("block/controller/computation_controller")
                .itemModel(ItemModel.PARENT)
                .itemParent("block/controller/computation_controller_block_offline")
                .toolTier(ToolTier.STONE)
                .register();

        STABLE_APPLIED_ENERGY_CELL = aeCell("stable_applied_energy_cell", AECellTier.STABLE);
        SEQUENCE_FOLDING_APPLIED_ENERGY_CELL =
                aeCell("sequence_folding_applied_energy_cell", AECellTier.SEQUENCE_FOLDING);
    }

    private static BlockSet<AECellBlock> aeCell(String path, AECellTier tier) {
        return REGISTRY.define(path)
                .group(BlockGroup.NONE)
                .block(() -> new AECellBlock(tier))
                .item(block -> new AECellBlockItem(block, tier, new Item.Properties()))
                .model(BlockModel.ENERGY_CELL)
                .modelPath("block/energy_cell/" + path)
                .itemModel(ItemModel.ENERGY_CELL)
                .register();
    }

    private static BlockSet<BuddingSculkCrystalBlock> buddingSculkCrystal(String path, Quality quality, LootSpec loot) {
        return REGISTRY.define(path)
                .group(BlockGroup.ORE)
                .properties(() -> Block.Properties.of()
                        .mapColor(MapColor.COLOR_CYAN)
                        .strength(3.0F, 5.0F)
                        .sound(SoundType.STONE)
                        .randomTicks()
                        .pushReaction(PushReaction.DESTROY)
                        .requiresCorrectToolForDrops())
                .block(properties -> new BuddingSculkCrystalBlock(quality, properties))
                .loot(loot)
                .register();
    }

    private static BlockSet<SculkCrystalClusterBlock> sculkCrystalCluster(
            String path, int height, int inset, SoundType sound, int light) {
        LootSpec loot = path.equals("sculk_crystal_cluster")
                ? LootSpec.silkTouchFortune(
                        () -> ModItems.SCULK_CRYSTAL.get(), SculkCrystalClusterBlock.CLUSTER_DROP_COUNT)
                : LootSpec.silkTouch(() ->
                        ModMaterials.SCULK_CRYSTAL.item(Form.DUST).orElseThrow().get());
        return REGISTRY.define(path)
                .group(BlockGroup.ORE)
                .properties(() -> Block.Properties.of()
                        .mapColor(MapColor.COLOR_CYAN)
                        .strength(1.5F)
                        .sound(sound)
                        .lightLevel(state -> light)
                        .forceSolidOn()
                        .requiresCorrectToolForDrops())
                .block(properties -> new SculkCrystalClusterBlock(height, inset, properties))
                .model(BlockModel.CROSS_FACING)
                .itemModel(ItemModel.CROSS)
                .loot(loot)
                .register();
    }

    private static MachinePartSet registerTier(Tier tier) {
        String prefix = tier.idPrefix();
        return new MachinePartSet(
                tier,
                part(prefix + "_input_bus", tier, Storage.ITEMS, false),
                part(prefix + "_output_bus", tier, Storage.ITEMS, true),
                part(prefix + "_input_hatch", tier, Storage.FLUIDS, false),
                part(prefix + "_output_hatch", tier, Storage.FLUIDS, true),
                tier.hasDualHatch() ? part(prefix + "_dual_input_hatch", tier, Storage.BOTH, false) : null,
                tier.hasDualHatch() ? part(prefix + "_dual_output_hatch", tier, Storage.BOTH, true) : null);
    }

    private static BlockSet<MachinePartBlock> part(String path, Tier tier, Storage storage, boolean output) {
        return REGISTRY.define(path)
                .group(BlockGroup.MACHINE_PART)
                .block(() -> new MachinePartBlock(tier, storage, output))
                .model(BlockModel.FACING6)
                .register();
    }

    // 管道：模型按材质分目录，颜色由材质 tint 决定
    private static BlockSet<PipeBlock> pipe(
            String path, String material, Supplier<Material> supplier, int ctmFamily, MapColor mapColor) {
        String model = "block/pipe/" + material + "/pipe";
        return REGISTRY.define(path)
                .group(BlockGroup.FEATURE)
                .properties(() -> BlockProperties.metal(mapColor))
                .block(properties -> new PipeBlock(properties, supplier, ctmFamily))
                .model(BlockModel.PIPE)
                .modelPath(model)
                .itemModel(ItemModel.PARENT)
                .itemParent(model + "_axis_y")
                .toolTier(ToolTier.STONE)
                .register();
    }

    private static Block.Properties meteoriteOreProperties() {
        return Block.Properties.of()
                .mapColor(MapColor.STONE)
                .sound(SoundType.STONE)
                .strength(50.0F, 150.0F)
                .requiresCorrectToolForDrops()
                .forceSolidOn();
    }

    private static Block.Properties sculkCrystalBlockProperties() {
        return Block.Properties.of()
                .mapColor(MapColor.COLOR_CYAN)
                .strength(3.0F, 5.0F)
                .sound(SoundType.STONE)
                .requiresCorrectToolForDrops();
    }

    private static Block.Properties casingProperties() {
        return BlockProperties.metal();
    }

    // 结构模板无法静态引用具体仓室，初始化时注入
    public static void installStructureHook() {
        MachinePartAppearance.install();
    }

    public static List<BlockSet<?>> all() {
        return REGISTRY.all();
    }

    public static List<BlockSet<?>> group(BlockGroup group) {
        return REGISTRY.group(group);
    }

    @Nullable
    public static BlockSet<?> byId(String id) {
        return REGISTRY.byId(id);
    }

    public static List<BlockSet<MachinePartBlock>> machineParts() {
        return TIERS.stream().flatMap(set -> set.all().stream()).toList();
    }
}
