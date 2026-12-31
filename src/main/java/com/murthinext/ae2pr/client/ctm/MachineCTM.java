package com.murthinext.ae2pr.client.ctm;

import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.api.client.ctm.CTMBinding;
import com.murthinext.ae2pr.api.client.ctm.CTMContext;
import com.murthinext.ae2pr.api.client.ctm.CTMMask;
import com.murthinext.ae2pr.api.client.ctm.CTMTextures;
import com.murthinext.ae2pr.api.client.scene.SceneBlockAccess;
import com.murthinext.ae2pr.api.machine.MachineDefinition;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockControllerBlock;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMachineDefinition;
import com.murthinext.ae2pr.block.feature.PipeBlock;
import com.murthinext.ae2pr.block.machine_part.MachinePartBlock;
import com.murthinext.ae2pr.core.registry.MachinePartFacade;
import com.murthinext.ae2pr.core.registry.ModBlocks;
import com.murthinext.ae2pr.core.registry.ModMachines;
import com.murthinext.ae2pr.device.energy_cell.AECellBlock;
import com.murthinext.ae2pr.device.energy_cell.AECellBlockEntity;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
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

    @FunctionalInterface
    public interface AppearanceHandler {
        @Nullable
        List<BakedQuad> apply(List<BakedQuad> quads, @Nullable Direction side, CTMContext context);
    }

    public static final MachineCTM INSTANCE = new MachineCTM();

    private static final ResourceLocation AEV_PART_CASING = Ids.of("block/casing/aev_machine_casing");
    private static final ResourceLocation XPV_PART_CASING = Ids.of("block/casing/xpv_machine_casing");
    private static final int AEV_FAMILY = 9;
    private static final int XPV_FAMILY = 14;
    public static final ResourceLocation WORKSTATION_PANEL_INNER = Ids.of("vfx/panel_face");

    private static final List<AppearanceHandler> APPEARANCES = new CopyOnWriteArrayList<>(List.of(
            (quads, side, context) -> PotentialStorageCTM.appearance(quads, context),
            (quads, side, context) -> DenseMatterFrameCTM.appearance(quads, context),
            MachineCTM::hiddenEnergyCell));

    @Nullable
    private static volatile Map<Block, Integer> blockFamilies;

    private MachineCTM() {}

    public static void registerAppearance(AppearanceHandler handler) {
        Objects.requireNonNull(handler, "handler");
        if (!APPEARANCES.contains(handler)) {
            APPEARANCES.add(handler);
        }
    }

    public static void registerTextures() {
        CTMTextures.registerTile47("block/casing/crystal_reinforced_composite_machine_casing");
        CTMTextures.registerTile47("block/glass/crystal_glass");
        CTMTextures.registerTile47("block/glass/fireproof_crystal_glass");
        CTMTextures.registerTile47("block/glass/reinforced_glass");
        CTMTextures.registerTile47("block/glass/quantum_containment_glass");
        CTMTextures.registerTile47(AEV_PART_CASING);
        CTMTextures.registerTile47(XPV_PART_CASING);
        CTMTextures.registerTile47("block/casing/crystal_energy_aggregation_casing");
        CTMTextures.registerTile47("block/casing/zirconia_corundum_bricks");
        CTMTextures.registerQuadrant("block/casing/zirconium_iron_alloy_machine_casing");
        CTMTextures.registerQuadrant("block/casing/potential_storage_block");
        CTMTextures.registerQuadrant("block/feature/dense_matter_frame");
        CTMTextures.registerQuadrant("block/feature/dense_matter_frame_formed_emissive");
        CTMTextures.registerQuadrant("block/feature/dense_matter_frame_active_emissive");
        CTMTextures.registerQuadrant("block/feature/matter_energy_resonance_coil");
        CTMTextures.registerQuadrant("block/feature/matter_energy_resonance_coil_formed_emissive");
        CTMTextures.registerQuadrant("block/feature/matter_energy_resonance_coil_active_emissive");
        CTMTextures.registerQuadrant("block/feature/phase_change_heat_vent");
        CTMTextures.registerQuadrant("block/energy_core/high_energy_core");
        CTMTextures.registerQuadrant("block/energy_core/hyper_energy_core");
        CTMTextures.registerQuadrant("block/energy_core/stellar_energy_core");
        CTMTextures.registerQuadrant("part/sky_dome_annihilation_plane_border_off");
        CTMTextures.registerQuadrant("part/sky_dome_annihilation_plane_border_powered");
        CTMTextures.registerQuadrant("part/sky_dome_annihilation_plane_border_active");
        // 管道：每个材质一套侧面/端面 47-tile 图集，端面图集按是否有垂直相连在开口/盲板间切换
        for (RegistryObject<Block> entry : ModBlocks.BLOCKS.getEntries()) {
            if (entry.get() instanceof PipeBlock pipe) {
                for (String face : List.of("side", "end")) {
                    CTMTextures.registerTile47("block/pipe/" + pipe.material().id() + "/" + face);
                }
            }
        }
        // 多方块主机换装底图随注册表自动登记
        for (MachineDefinition<?> machine : ModMachines.all()) {
            if (machine instanceof MultiblockMachineDefinition<?> multiblock) {
                CTMTextures.registerSprite(controllerCasingTexture(multiblock));
            }
        }
        CTMTextures.registerSprite(WORKSTATION_PANEL_INNER);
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
    public List<BakedQuad> appearance(List<BakedQuad> quads, @Nullable Direction side, CTMContext context) {
        for (AppearanceHandler handler : APPEARANCES) {
            List<BakedQuad> replaced = handler.apply(quads, side, context);
            if (replaced != null) {
                return replaced;
            }
        }
        return null;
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

    @Nullable
    private static List<BakedQuad> hiddenEnergyCell(
            List<BakedQuad> quads, @Nullable Direction side, CTMContext context) {
        BlockAndTintGetter level = context.level();
        if (level instanceof SceneBlockAccess access && access.isPreviewWorld()) {
            return null;
        }
        if (context.state().getBlock() instanceof AECellBlock
                && level.getBlockEntity(context.pos()) instanceof AECellBlockEntity cell
                && cell.isModelHidden()) {
            return List.of();
        }
        return null;
    }

    // 连接族标识：同一标识之间才连接
    private static int familyKey(BlockState state) {
        Block block = state.getBlock();
        if (block instanceof MachinePartBlock part) {
            return partFamily(
                    state,
                    switch (part.tier()) {
                        case QUARTZ -> MachinePartFacade.CRYSTAL.ctmFamily();
                        case AEV -> AEV_FAMILY;
                        case XPV -> XPV_FAMILY;
                    });
        }
        if (MachinePartBlock.isPart(state)) {
            // 接入仓与样板缓存仅成型后加入结构机壳的连接族
            return partFamily(state, 0);
        }
        if (block instanceof MultiblockControllerBlock<?>) {
            MachinePartFacade facade = facade(state);
            return facade != null ? facade.ctmFamily() : 0;
        }
        if (block instanceof PipeBlock pipe) {
            return pipe.ctmFamily();
        }
        return blockFamilies().getOrDefault(block, 0);
    }

    private static Map<Block, Integer> blockFamilies() {
        Map<Block, Integer> map = blockFamilies;
        if (map != null) {
            return map;
        }
        Map<Block, Integer> built = new IdentityHashMap<>();
        built.put(ModBlocks.CRYSTAL_REINFORCED_COMPOSITE_MACHINE_CASING.get(), MachinePartFacade.CRYSTAL.ctmFamily());
        built.put(ModBlocks.ZIRCONIA_CORUNDUM_BRICKS.get(), MachinePartFacade.ZIRCONIA.ctmFamily());
        built.put(ModBlocks.CRYSTAL_ENERGY_AGGREGATION_CASING.get(), MachinePartFacade.CRYSTAL_ENERGY.ctmFamily());
        built.put(ModBlocks.ZIRCONIUM_IRON_ALLOY_MACHINE_CASING.get(), MachinePartFacade.ZIRCONIUM_IRON.ctmFamily());
        built.put(ModBlocks.MASS_AGGREGATION_CASING.get(), MachinePartFacade.MASS_AGGREGATION.ctmFamily());
        built.put(ModBlocks.POTENTIAL_STORAGE_BLOCK.get(), MachinePartFacade.POTENTIAL_STORAGE.ctmFamily());
        built.put(ModBlocks.AEV_MACHINE_CASING.get(), AEV_FAMILY);
        built.put(ModBlocks.XPV_MACHINE_CASING.get(), XPV_FAMILY);
        built.put(ModBlocks.CRYSTAL_GLASS.get(), 3);
        built.put(ModBlocks.FIREPROOF_CRYSTAL_GLASS.get(), 8);
        built.put(ModBlocks.DENSE_MATTER_FRAME.get(), 16);
        built.put(ModBlocks.HIGH_ENERGY_CORE.get(), 18);
        built.put(ModBlocks.HYPER_ENERGY_CORE.get(), 19);
        built.put(ModBlocks.STELLAR_ENERGY_CORE.get(), 20);
        built.put(ModBlocks.REINFORCED_GLASS.get(), 21);
        built.put(ModBlocks.QUANTUM_CONTAINMENT_GLASS.get(), 22);
        built.put(ModBlocks.PHASE_CHANGE_HEAT_VENT.get(), 24);
        built.put(ModBlocks.MATTER_ENERGY_RESONANCE_COIL.get(), 25);
        blockFamilies = built;
        return built;
    }

    private static int partFamily(BlockState state, int casingFamily) {
        MachinePartFacade facade = facade(state);
        return facade != null ? facade.ctmFamily() : casingFamily;
    }

    @Nullable
    public static MachinePartFacade facade(BlockState state) {
        if (state.getBlock() instanceof MultiblockControllerBlock<?> controller) {
            return state.getValue(MultiblockControllerBlock.FORMED)
                            && controller.definition().structure().controllerFacade()
                                    instanceof MachinePartFacade facade
                    ? facade
                    : null;
        }
        if (MachinePartBlock.isPart(state) && state.getValue(MachinePartBlock.FORMED)) {
            return MachinePartFacade.byStyle(state.getValue(MachinePartBlock.STYLE));
        }
        return null;
    }

    private static ResourceLocation controllerCasingTexture(MultiblockMachineDefinition<?> definition) {
        return Ids.of("block/controller_casing/" + definition.id());
    }

    @Nullable
    private static TextureAtlasSprite facadeSprite(BlockState state) {
        MachinePartFacade facade = facade(state);
        return facade != null ? CTMTextures.baseSprite(facade.texture()) : null;
    }

    @Nullable
    private static TextureAtlasSprite facadeBaseSprite(BlockState state) {
        Block block = state.getBlock();
        if (block instanceof MultiblockControllerBlock<?> controller) {
            return CTMTextures.baseSprite(controllerCasingTexture(controller.definition()));
        }
        if (block == ModBlocks.ME_NETWORK_ACCESS_HATCH.get()
                || block == ModBlocks.ME_DATA_LINK_HATCH.get()
                || block == ModBlocks.ME_PATTERN_BUFFER.get()
                || block == ModBlocks.ME_PATTERN_BUFFER_MIRROR.get()) {
            // 接入仓、数据链接仓与样板总成（含镜像）成型外壳以水晶强化复合机壳为基础贴图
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
