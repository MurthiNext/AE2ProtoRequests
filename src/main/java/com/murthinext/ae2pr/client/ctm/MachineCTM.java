package com.murthinext.ae2pr.client.ctm;

import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.api.client.ctm.CTMBinding;
import com.murthinext.ae2pr.api.client.ctm.CTMMask;
import com.murthinext.ae2pr.api.client.ctm.CTMTextures;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockControllerBlock;
import com.murthinext.ae2pr.block.feature.PipeBlock;
import com.murthinext.ae2pr.block.machine_part.MENetworkAccessHatchBlock;
import com.murthinext.ae2pr.block.machine_part.MachinePartBlock;
import com.murthinext.ae2pr.client.render.scene.SceneBlockAccess;
import com.murthinext.ae2pr.core.registry.MachinePartFacade;
import com.murthinext.ae2pr.core.registry.ModBlocks;
import com.murthinext.ae2pr.core.registry.ModMachines;
import com.murthinext.ae2pr.device.energy_cell.AECellBlock;
import com.murthinext.ae2pr.device.energy_cell.AECellBlockEntity;
import com.murthinext.ae2pr.machine.crystal_workstation.CrystalWorkstationClient;
import java.util.List;
import java.util.function.BiPredicate;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

public final class MachineCTM implements CTMBinding {

    public static final MachineCTM INSTANCE = new MachineCTM();

    private static final ResourceLocation AEV_PART_CASING = Ids.of("block/aev_machine_casing");
    private static final ResourceLocation XPV_PART_CASING = Ids.of("block/xpv_machine_casing");
    private static final int AEV_FAMILY = 9;
    private static final int XPV_FAMILY = 14;
    public static final ResourceLocation HIGH_REACTIVITY_LAVA_SMELTER_CONTROLLER_CASING =
            Ids.of("block/controller_casing/high_reactivity_lava_smelter");
    public static final ResourceLocation MATTER_PHASE_TRANSFORMER_CONTROLLER_CASING =
            Ids.of("block/controller_casing/matter_phase_transformer");
    public static final ResourceLocation CRYSTAL_REACTION_CONTROLLER_CASING =
            Ids.of("block/controller_casing/crystal_reaction_chamber");
    public static final ResourceLocation CRYSTAL_ASSEMBLY_LINE_CONTROLLER_CASING =
            Ids.of("block/controller_casing/crystal_assembly_line");
    public static final ResourceLocation CRYSTAL_WORKSTATION_CONTROLLER_CASING =
            Ids.of("block/controller_casing/crystal_workstation");
    public static final ResourceLocation JIG_CONTROLLER_CASING = Ids.of("block/controller_casing/jig");
    public static final ResourceLocation MULTI_FACTORY_CONTROLLER_CASING =
            Ids.of("block/controller_casing/multi_factory");
    public static final ResourceLocation FILTER_PRESS_CONTROLLER_CASING =
            Ids.of("block/controller_casing/filter_press");
    private static final ResourceLocation INTEGRATED_MASS_FABRICATOR_CONTROLLER_CASING =
            Ids.of("block/controller_casing/integrated_mass_fabricator");
    private static final ResourceLocation MATTER_REFINING_POOL_CONTROLLER_CASING =
            Ids.of("block/controller_casing/matter_refining_pool");
    private static final ResourceLocation APPLIED_ENERGY_BATTERY_STATION_CONTROLLER_CASING =
            Ids.of("block/controller_casing/applied_energy_battery_station");
    private static final ResourceLocation MASS_ENERGY_CONVERSION_TOWER_CONTROLLER_CASING =
            Ids.of("block/controller_casing/mass_energy_conversion_tower");
    public static final ResourceLocation WORKSTATION_PANEL_INNER = Ids.of("block/crystal_workstation/panel_face");

    private MachineCTM() {}

    public static void registerTextures() {
        CTMTextures.registerTile47("block/crystal_reinforced_composite_machine_casing");
        CTMTextures.registerTile47("block/crystal_glass");
        CTMTextures.registerTile47("block/fireproof_crystal_glass");
        CTMTextures.registerTile47("block/reinforced_glass");
        CTMTextures.registerTile47("block/quantum_containment_glass");
        CTMTextures.registerTile47(AEV_PART_CASING);
        CTMTextures.registerTile47(XPV_PART_CASING);
        CTMTextures.registerTile47("block/crystal_energy_aggregation_casing");
        CTMTextures.registerTile47("block/zirconia_corundum_bricks");
        CTMTextures.registerQuadrant("block/zirconium_iron_alloy_machine_casing");
        CTMTextures.registerQuadrant("block/potential_storage_block");
        CTMTextures.registerQuadrant("block/dense_matter_frame");
        CTMTextures.registerQuadrant("block/dense_matter_frame_formed_emissive");
        CTMTextures.registerQuadrant("block/dense_matter_frame_active_emissive");
        CTMTextures.registerQuadrant("block/mass_energy_resonance_coil");
        CTMTextures.registerQuadrant("block/mass_energy_resonance_coil_formed_emissive");
        CTMTextures.registerQuadrant("block/mass_energy_resonance_coil_active_emissive");
        CTMTextures.registerQuadrant("block/phase_change_heat_vent");
        CTMTextures.registerQuadrant("block/high_energy_core");
        CTMTextures.registerQuadrant("block/hyper_energy_core");
        CTMTextures.registerQuadrant("block/stellar_energy_core");
        for (String casing : List.of("me_computer_casing", "me_advanced_computer_casing")) {
            for (String face : List.of("front", "back", "side", "top", "bottom")) {
                CTMTextures.registerQuadrant("block/" + casing + "/" + face);
            }
        }
        // 管道：每个材质一套侧面/端面 47-tile 图集，端面图集按是否有垂直相连在开口/盲板间切换
        for (RegistryObject<Block> entry : ModBlocks.BLOCKS.getEntries()) {
            if (entry.get() instanceof PipeBlock pipe) {
                for (String face : List.of("side", "end")) {
                    CTMTextures.registerTile47("block/pipe/" + pipe.material().id() + "/" + face);
                }
            }
        }
        // 仅换装用的底图，不参与连接
        for (ResourceLocation base : List.of(
                HIGH_REACTIVITY_LAVA_SMELTER_CONTROLLER_CASING,
                MATTER_PHASE_TRANSFORMER_CONTROLLER_CASING,
                CRYSTAL_REACTION_CONTROLLER_CASING,
                CRYSTAL_ASSEMBLY_LINE_CONTROLLER_CASING,
                CRYSTAL_WORKSTATION_CONTROLLER_CASING,
                JIG_CONTROLLER_CASING,
                MULTI_FACTORY_CONTROLLER_CASING,
                FILTER_PRESS_CONTROLLER_CASING,
                INTEGRATED_MASS_FABRICATOR_CONTROLLER_CASING,
                MATTER_REFINING_POOL_CONTROLLER_CASING,
                APPLIED_ENERGY_BATTERY_STATION_CONTROLLER_CASING,
                MASS_ENERGY_CONVERSION_TOWER_CONTROLLER_CASING,
                WORKSTATION_PANEL_INNER)) {
            CTMTextures.registerSprite(base);
        }
        // 成型外观贴图随注册表自动登记
        for (MachinePartFacade facade : MachinePartFacade.all()) {
            if (facade == MachinePartFacade.MASS_AGGREGATION || facade == MachinePartFacade.POTENTIAL_STORAGE) {
                CTMTextures.registerQuadrant(facade.texture());
            } else if (facade.hasCtm()) {
                CTMTextures.registerTile47(facade.texture());
            } else {
                CTMTextures.registerSprite(facade.texture());
            }
        }
    }

    @Override
    public boolean enabled(BlockState state) {
        return familyKey(state) != 0;
    }

    @Override
    public int mask(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        // 棱方向不做轴向判断，只看方块族归属
        return CTMMask.compute(
                level,
                pos,
                (direction, neighbor, neighborState) ->
                        direction == null ? connects(neighborState, state) : connects(neighborState, state, direction));
    }

    @Override
    @Nullable
    public List<BakedQuad> appearance(
            List<BakedQuad> quads, @Nullable Direction side, BlockAndTintGetter level, BlockPos pos) {
        List<BakedQuad> potentialStorage = PotentialStorageCTM.appearance(quads, level, pos);
        if (potentialStorage != null) {
            return potentialStorage;
        }
        List<BakedQuad> denseFrame = DenseMatterFrameCTM.appearance(quads, level, pos);
        if (denseFrame != null) {
            return denseFrame;
        }
        boolean preview = level instanceof SceneBlockAccess access && access.isPreviewWorld();
        if (!preview
                && level.getBlockState(pos).getBlock() instanceof AECellBlock
                && level.getBlockEntity(pos) instanceof AECellBlockEntity cell
                && cell.isModelHidden()) {
            return List.of();
        }
        // 预览环境下不做成型换装
        return preview ? null : CrystalWorkstationClient.appearance(quads, side, level, pos);
    }

    @Override
    @Nullable
    public CTMBinding.Retarget retarget(BlockState state) {
        TextureAtlasSprite from = facadeBaseSprite(state);
        TextureAtlasSprite to = facadeSprite(state);
        return from == null || to == null ? null : new CTMBinding.Retarget(from, to);
    }

    /**
     * 以自定义连接判定计算掩码，用于跨方块族的成型外观。
     *
     * @param joined 判定某个邻居位置是否与本方块相连
     */
    public static int mask(BlockAndTintGetter level, BlockPos pos, BiPredicate<BlockPos, BlockState> joined) {
        return CTMMask.compute(
                level, pos, (direction, neighbor, neighborState) -> joined.test(neighbor, neighborState));
    }

    public static boolean connects(BlockState neighbor, BlockState self) {
        int key = familyKey(self);
        return key != 0 && key == familyKey(neighbor);
    }

    /**
     * 邻居是否可沿 {@code dir} 方向连接，管道还需满足直连或折角条件。
     */
    public static boolean connects(BlockState neighbor, BlockState self, Direction dir) {
        if (!connects(neighbor, self)) {
            return false;
        }
        if (self.getBlock() instanceof PipeBlock && neighbor.getBlock() instanceof PipeBlock) {
            // 直连看自身轴，折角看邻居轴；并排的两根平行管各自保留包边
            return dir.getAxis() == PipeBlock.axis(self) || dir.getAxis() == PipeBlock.axis(neighbor);
        }
        return true;
    }

    // 连接族标识：同一标识之间才连接
    private static int familyKey(BlockState state) {
        Block block = state.getBlock();
        if (block == ModBlocks.CRYSTAL_REINFORCED_COMPOSITE_MACHINE_CASING.get()) {
            return 1;
        }
        if (block instanceof MachinePartBlock part) {
            return partFamily(
                    state,
                    switch (part.tier()) {
                        case QUARTZ -> 1;
                        case AEV -> AEV_FAMILY;
                        case XPV -> XPV_FAMILY;
                    });
        }
        if (block == ModBlocks.ME_NETWORK_ACCESS_HATCH.get() || block == ModBlocks.ME_PATTERN_BUFFER.get()) {
            // 接入仓仅成型后加入结构机壳的连接族
            return partFamily(state, 0);
        }
        if (block == ModBlocks.AEV_MACHINE_CASING.get()) {
            return AEV_FAMILY;
        }
        if (block == ModBlocks.XPV_MACHINE_CASING.get()) {
            return XPV_FAMILY;
        }
        if (block == ModBlocks.CRYSTAL_ENERGY_AGGREGATION_CASING.get()) {
            return 10;
        }
        if (block == ModBlocks.CRYSTAL_GLASS.get()) {
            return 3;
        }
        if (block == ModBlocks.FIREPROOF_CRYSTAL_GLASS.get()) {
            return 8;
        }
        if (block == ModBlocks.REINFORCED_GLASS.get()) {
            return 21;
        }
        if (block == ModBlocks.QUANTUM_CONTAINMENT_GLASS.get()) {
            return 22;
        }
        if (block == ModBlocks.POTENTIAL_STORAGE_BLOCK.get()) {
            return MachinePartFacade.POTENTIAL_STORAGE.ctmFamily();
        }
        if (block instanceof MultiblockControllerBlock<?>) {
            MachinePartFacade facade = facade(state);
            return facade != null ? facade.ctmFamily() : 0;
        }
        if (block == ModBlocks.ZIRCONIA_CORUNDUM_BRICKS.get()) {
            return 4;
        }
        if (block == ModBlocks.ZIRCONIUM_IRON_ALLOY_MACHINE_CASING.get()) {
            return 11;
        }
        if (block == ModBlocks.ME_COMPUTER_CASING.get()) {
            return 12;
        }
        if (block == ModBlocks.ME_ADVANCED_COMPUTER_CASING.get()) {
            return 13;
        }
        if (block == ModBlocks.MASS_AGGREGATION_CASING.get()) {
            return MachinePartFacade.MASS_AGGREGATION.ctmFamily();
        }
        if (block == ModBlocks.DENSE_MATTER_FRAME.get()) {
            return 16;
        }
        if (block == ModBlocks.MASS_ENERGY_RESONANCE_COIL.get()) {
            return 25;
        }
        if (block == ModBlocks.PHASE_CHANGE_HEAT_VENT.get()) {
            return 24;
        }
        if (block == ModBlocks.HIGH_ENERGY_CORE.get()) {
            return 18;
        }
        if (block == ModBlocks.HYPER_ENERGY_CORE.get()) {
            return 19;
        }
        if (block == ModBlocks.STELLAR_ENERGY_CORE.get()) {
            return 20;
        }
        if (block instanceof PipeBlock pipe) {
            // 管道按材质分族，同族之间才相连
            return pipe.ctmFamily();
        }
        return 0;
    }

    private static int partFamily(BlockState state, int casingFamily) {
        MachinePartFacade facade = facade(state);
        return facade != null ? facade.ctmFamily() : casingFamily;
    }

    @Nullable
    public static MachinePartFacade facade(BlockState state) {
        if (state.is(ModMachines.jig().block()) && state.getValue(MultiblockControllerBlock.FORMED)) {
            return MachinePartFacade.ZIRCONIUM_IRON;
        }
        if (state.is(ModMachines.filterPress().block()) && state.getValue(MultiblockControllerBlock.FORMED)) {
            return MachinePartFacade.ZIRCONIUM_IRON;
        }
        if (state.is(ModMachines.matterRefiningPool().block()) && state.getValue(MultiblockControllerBlock.FORMED)) {
            return MachinePartFacade.ZIRCONIA;
        }
        if ((state.is(ModMachines.appliedEnergyBatteryStation().block())
                        || state.is(ModMachines.massEnergyConversionTower().block()))
                && state.getValue(MultiblockControllerBlock.FORMED)) {
            return MachinePartFacade.POTENTIAL_STORAGE;
        }
        if (state.is(ModMachines.integratedMassFabricator().block())
                && state.getValue(MultiblockControllerBlock.FORMED)) {
            return MachinePartFacade.MASS_AGGREGATION;
        }
        if ((state.is(ModMachines.crystalWorkstation().block())
                        || state.is(ModMachines.multiFactory().block()))
                && state.getValue(MultiblockControllerBlock.FORMED)) {
            return MachinePartFacade.CRYSTAL_ENERGY;
        }
        if (state.is(ModMachines.crystalAssemblyLine().block()) && state.getValue(MultiblockControllerBlock.FORMED)) {
            return MachinePartFacade.CRYSTAL;
        }
        if (state.is(ModMachines.highReactivityLavaSmelter().block())
                && state.getValue(MultiblockControllerBlock.FORMED)) {
            return MachinePartFacade.ZIRCONIA;
        }
        if (state.is(ModMachines.matterPhaseTransformer().block())
                && state.getValue(MultiblockControllerBlock.FORMED)) {
            return MachinePartFacade.ZIRCONIA;
        }
        if (state.is(ModMachines.crystalReactionChamber().block())
                && state.getValue(MultiblockControllerBlock.FORMED)) {
            return MachinePartFacade.CRYSTAL;
        }
        if (state.getBlock() instanceof MachinePartBlock && state.getValue(MachinePartBlock.FORMED)) {
            return MachinePartFacade.byStyle(state.getValue(MachinePartBlock.STYLE));
        }
        if (state.is(ModBlocks.ME_NETWORK_ACCESS_HATCH.get()) && state.getValue(MENetworkAccessHatchBlock.FORMED)) {
            return MachinePartFacade.byStyle(state.getValue(MENetworkAccessHatchBlock.STYLE));
        }
        if (state.is(ModBlocks.ME_PATTERN_BUFFER.get()) && state.getValue(MachinePartBlock.FORMED)) {
            return MachinePartFacade.byStyle(state.getValue(MachinePartBlock.STYLE));
        }
        return null;
    }

    @Nullable
    private static TextureAtlasSprite facadeSprite(BlockState state) {
        MachinePartFacade facade = facade(state);
        return facade != null ? CTMTextures.baseSprite(facade.texture()) : null;
    }

    @Nullable
    private static TextureAtlasSprite facadeBaseSprite(BlockState state) {
        Block block = state.getBlock();
        if (block == ModMachines.multiFactory().block()) {
            return CTMTextures.baseSprite(MULTI_FACTORY_CONTROLLER_CASING);
        }
        if (block == ModMachines.jig().block()) {
            return CTMTextures.baseSprite(JIG_CONTROLLER_CASING);
        }
        if (block == ModMachines.filterPress().block()) {
            return CTMTextures.baseSprite(FILTER_PRESS_CONTROLLER_CASING);
        }
        if (block == ModMachines.integratedMassFabricator().block()) {
            return CTMTextures.baseSprite(INTEGRATED_MASS_FABRICATOR_CONTROLLER_CASING);
        }
        if (block == ModMachines.matterRefiningPool().block()) {
            return CTMTextures.baseSprite(MATTER_REFINING_POOL_CONTROLLER_CASING);
        }
        if (block == ModMachines.appliedEnergyBatteryStation().block()) {
            return CTMTextures.baseSprite(APPLIED_ENERGY_BATTERY_STATION_CONTROLLER_CASING);
        }
        if (block == ModMachines.massEnergyConversionTower().block()) {
            return CTMTextures.baseSprite(MASS_ENERGY_CONVERSION_TOWER_CONTROLLER_CASING);
        }
        if (block == ModMachines.crystalWorkstation().block()) {
            return CTMTextures.baseSprite(CRYSTAL_WORKSTATION_CONTROLLER_CASING);
        }
        if (block == ModMachines.crystalAssemblyLine().block()) {
            return CTMTextures.baseSprite(CRYSTAL_ASSEMBLY_LINE_CONTROLLER_CASING);
        }
        if (block == ModMachines.highReactivityLavaSmelter().block()) {
            return CTMTextures.baseSprite(HIGH_REACTIVITY_LAVA_SMELTER_CONTROLLER_CASING);
        }
        if (block == ModMachines.matterPhaseTransformer().block()) {
            return CTMTextures.baseSprite(MATTER_PHASE_TRANSFORMER_CONTROLLER_CASING);
        }
        if (block == ModMachines.crystalReactionChamber().block()) {
            return CTMTextures.baseSprite(CRYSTAL_REACTION_CONTROLLER_CASING);
        }
        if (block == ModBlocks.ME_NETWORK_ACCESS_HATCH.get() || block == ModBlocks.ME_PATTERN_BUFFER.get()) {
            // 接入仓成型外壳以水晶强化复合机壳为基础贴图
            return CTMTextures.baseSprite(MachinePartFacade.CRYSTAL.texture());
        }
        if (!(block instanceof MachinePartBlock part)) {
            return null;
        }
        return CTMTextures.baseSprite(
                switch (part.tier()) {
                    case QUARTZ -> MachinePartFacade.CRYSTAL.texture();
                    case AEV -> AEV_PART_CASING;
                    case XPV -> XPV_PART_CASING;
                });
    }
}
