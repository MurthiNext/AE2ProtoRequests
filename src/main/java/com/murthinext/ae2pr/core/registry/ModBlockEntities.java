package com.murthinext.ae2pr.core.registry;

import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.api.def.BlockSet;
import com.murthinext.ae2pr.block.cauldron.RebirthCauldronBlockEntity;
import com.murthinext.ae2pr.block.feature.molecular_assembly_core.MolecularAssemblyCoreBlockEntity;
import com.murthinext.ae2pr.block.machine_part.MEDataLinkHatchBlockEntity;
import com.murthinext.ae2pr.block.machine_part.MENetworkAccessHatchBlockEntity;
import com.murthinext.ae2pr.block.machine_part.MEPatternBufferBlockEntity;
import com.murthinext.ae2pr.block.machine_part.MEPatternBufferMirrorBlockEntity;
import com.murthinext.ae2pr.block.machine_part.MachinePartBlock;
import com.murthinext.ae2pr.device.budding_accelerator.BuddingAcceleratorBlockEntity;
import com.murthinext.ae2pr.device.computation_controller.ComputationControllerBlockEntity;
import com.murthinext.ae2pr.device.energy_cell.AECellBlockEntity;
import com.murthinext.ae2pr.device.quantum_interface.QuantumEntanglementInterfaceBlockEntity;
import com.murthinext.ae2pr.third_party.merequester.RedstoneRequesterBlockEntity;
import com.murthinext.ae2pr.third_party.merequester.RequesterConstants;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModBlockEntities {

    private ModBlockEntities() {}

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ae2pr.MODID);

    public static final RegistryObject<BlockEntityType<BlockEntity>> MACHINE_PART = BLOCK_ENTITIES.register(
            "machine_part",
            () -> BlockEntityType.Builder.of(
                            MachinePartBlock::createBlockEntity,
                            ModBlocks.machineParts().stream().map(BlockSet::get).toArray(Block[]::new))
                    .build(null));

    public static final RegistryObject<BlockEntityType<MENetworkAccessHatchBlockEntity>> ME_NETWORK_ACCESS_HATCH =
            BLOCK_ENTITIES.register(
                    "me_network_access_hatch",
                    () -> BlockEntityType.Builder.of(
                                    MENetworkAccessHatchBlockEntity::new, ModBlocks.ME_NETWORK_ACCESS_HATCH.get())
                            .build(null));

    public static final RegistryObject<BlockEntityType<MEDataLinkHatchBlockEntity>> ME_DATA_LINK_HATCH =
            BLOCK_ENTITIES.register(
                    "me_data_link_hatch",
                    () -> BlockEntityType.Builder.of(
                                    MEDataLinkHatchBlockEntity::new, ModBlocks.ME_DATA_LINK_HATCH.get())
                            .build(null));

    public static final RegistryObject<BlockEntityType<MEPatternBufferBlockEntity>> ME_PATTERN_BUFFER =
            BLOCK_ENTITIES.register(
                    "me_pattern_buffer",
                    () -> BlockEntityType.Builder.of(MEPatternBufferBlockEntity::new, ModBlocks.ME_PATTERN_BUFFER.get())
                            .build(null));

    public static final RegistryObject<BlockEntityType<MEPatternBufferMirrorBlockEntity>> ME_PATTERN_BUFFER_MIRROR =
            BLOCK_ENTITIES.register(
                    "me_pattern_buffer_mirror",
                    () -> BlockEntityType.Builder.of(
                                    MEPatternBufferMirrorBlockEntity::new, ModBlocks.ME_PATTERN_BUFFER_MIRROR.get())
                            .build(null));

    public static final RegistryObject<BlockEntityType<QuantumEntanglementInterfaceBlockEntity>>
            QUANTUM_ENTANGLEMENT_INTERFACE = BLOCK_ENTITIES.register(
                    "quantum_entanglement_interface",
                    () -> BlockEntityType.Builder.of(
                                    QuantumEntanglementInterfaceBlockEntity::new,
                                    ModBlocks.QUANTUM_ENTANGLEMENT_INTERFACE.get())
                            .build(null));

    public static final RegistryObject<BlockEntityType<MolecularAssemblyCoreBlockEntity>> MOLECULAR_ASSEMBLY_CORE =
            BLOCK_ENTITIES.register(
                    "molecular_assembly_core",
                    () -> BlockEntityType.Builder.of(
                                    MolecularAssemblyCoreBlockEntity::new, ModBlocks.MOLECULAR_ASSEMBLY_CORE.get())
                            .build(null));

    public static final RegistryObject<BlockEntityType<BuddingAcceleratorBlockEntity>> BUDDING_ACCELERATOR =
            BLOCK_ENTITIES.register(
                    "budding_accelerator",
                    () -> BlockEntityType.Builder.of(
                                    BuddingAcceleratorBlockEntity::new, ModBlocks.BUDDING_ACCELERATOR.get())
                            .build(null));

    public static final RegistryObject<BlockEntityType<ComputationControllerBlockEntity>> COMPUTATION_CONTROLLER =
            BLOCK_ENTITIES.register(
                    "computation_controller",
                    () -> BlockEntityType.Builder.of(
                                    ComputationControllerBlockEntity::new, ModBlocks.COMPUTATION_CONTROLLER.get())
                            .build(null));

    public static final RegistryObject<BlockEntityType<AECellBlockEntity>> STABLE_APPLIED_ENERGY_CELL =
            BLOCK_ENTITIES.register(
                    "stable_applied_energy_cell",
                    () -> BlockEntityType.Builder.of(
                                    (pos, state) -> new AECellBlockEntity(
                                            ModBlockEntities.STABLE_APPLIED_ENERGY_CELL.get(), pos, state),
                                    ModBlocks.STABLE_APPLIED_ENERGY_CELL.get())
                            .build(null));

    public static final RegistryObject<BlockEntityType<AECellBlockEntity>> SEQUENCE_FOLDING_APPLIED_ENERGY_CELL =
            BLOCK_ENTITIES.register(
                    "sequence_folding_applied_energy_cell",
                    () -> BlockEntityType.Builder.of(
                                    (pos, state) -> new AECellBlockEntity(
                                            ModBlockEntities.SEQUENCE_FOLDING_APPLIED_ENERGY_CELL.get(), pos, state),
                                    ModBlocks.SEQUENCE_FOLDING_APPLIED_ENERGY_CELL.get())
                            .build(null));

    public static final RegistryObject<BlockEntityType<RebirthCauldronBlockEntity>> REBIRTH_CAULDRON =
            BLOCK_ENTITIES.register(
                    "rebirth_cauldron",
                    () -> BlockEntityType.Builder.of(RebirthCauldronBlockEntity::new, ModBlocks.REBIRTH_CAULDRON.get())
                            .build(null));

    // 外部模块：ME Requester
    public static final RegistryObject<BlockEntityType<RedstoneRequesterBlockEntity>> REDSTONE_REQUESTER =
            BLOCK_ENTITIES.register(
                    RequesterConstants.REQUESTER_ID,
                    () -> BlockEntityType.Builder.of(
                                    (pos, state) -> new RedstoneRequesterBlockEntity(
                                            ModBlockEntities.REDSTONE_REQUESTER.get(), pos, state),
                                    ModBlocks.REDSTONE_REQUESTER.get())
                            .build(null));
}
