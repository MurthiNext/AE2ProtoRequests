package com.murthinext.ae2pr.core.datagen;

import appeng.block.networking.ControllerBlock;
import appeng.block.networking.EnergyCellBlock;
import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.api.def.BlockSet;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockControllerBlock;
import com.murthinext.ae2pr.block.casing.ComputerCasingBlock;
import com.murthinext.ae2pr.block.feature.ActiveFeatureBlock;
import com.murthinext.ae2pr.block.feature.EnergyCoreBlock;
import com.murthinext.ae2pr.block.feature.FormedActiveBlock;
import com.murthinext.ae2pr.block.feature.PipeBlock;
import com.murthinext.ae2pr.block.feature.filter_press.FilterPressPlateBlock;
import com.murthinext.ae2pr.block.machine_part.MENetworkAccessHatchBlock;
import com.murthinext.ae2pr.block.machine_part.MEPatternBufferBlock;
import com.murthinext.ae2pr.block.machine_part.MachinePartBlock;
import com.murthinext.ae2pr.block.sculk.SculkCrystalClusterBlock;
import com.murthinext.ae2pr.core.registry.ModBlocks;
import com.murthinext.ae2pr.machine.crystal_assembly_line.CrystalAssemblyLine;
import com.murthinext.ae2pr.machine.naming_factory.NamingFactory;
import net.minecraft.core.Direction;
import net.minecraft.data.PackOutput;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.client.model.generators.BlockStateProvider;
import net.minecraftforge.client.model.generators.ConfiguredModel;
import net.minecraftforge.client.model.generators.ModelFile;
import net.minecraftforge.client.model.generators.MultiPartBlockStateBuilder;
import net.minecraftforge.client.model.generators.VariantBlockStateBuilder;
import net.minecraftforge.common.data.ExistingFileHelper;
import net.minecraftforge.registries.RegistryObject;

/**
 * 方块状态：优先读取注册时声明的模型元数据，机器等未接入的方块走旧分支。
 * filter_press_plate 的连接变体仍由手写文件负责。
 */
public final class ModBlockStateProvider extends BlockStateProvider {

    private static final Direction[] HORIZONTAL = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    private static final boolean[] BOOLEANS = {false, true};

    public ModBlockStateProvider(PackOutput output, String modId, ExistingFileHelper existingFileHelper) {
        super(output, modId, existingFileHelper);
    }

    @Override
    protected void registerStatesAndModels() {
        for (RegistryObject<Block> entry : ModBlocks.BLOCKS.getEntries()) {
            Block block = entry.get();
            String path = entry.getId().getPath();
            BlockSet<?> def = ModBlocks.byId(path);
            if (def != null) {
                registerState(block, path, def);
                continue;
            }
            registerLegacyState(block, path);
        }
    }

    private void registerState(Block block, String path, BlockSet<?> def) {
        switch (def.assets().model()) {
            case SIMPLE -> simpleBlock(block, existing(resolveModelPath(path, def)));
            case FACING6 -> facing6(block, existing(resolveModelPath(path, def)));
            case TOP_FACING -> topFacing(block, existing(resolveModelPath(path, def)));
            case FORMED6 -> {
                String base = resolveModelPath(path, def);
                formed6(block, existing(base), existing(base + "_formed"));
            }
            case HORIZONTAL4 ->
                horizontal4(
                        block,
                        existing(resolveModelPath(path, def)),
                        def.assets().uvLock());
            case PIPE -> pipe(block, resolveModelPath(path, def));
            case MACHINE -> machine(block, path);
            case ASSEMBLY_UNIT -> active(block, path);
            case FORMED_ACTIVE -> formedActive(block, resolveModelPath(path, def));
            case ACTIVE -> activeFeature(block, resolveModelPath(path, def));
            case LIT -> lit(block, existing(resolveModelPath(path, def)));
            case ENERGY_CELL -> energyCell(block, resolveModelPath(path, def));
            case CONTROLLER -> controller(block, resolveModelPath(path, def));
            case CROSS_FACING -> crossFacing(block, existing(resolveModelPath(path, def)));
            case NONE -> {}
        }
    }

    private void registerLegacyState(Block block, String path) {
        if (block instanceof FilterPressPlateBlock) {
            return;
        }
        if (block instanceof MultiblockControllerBlock<?>) {
            machine(block, path);
        } else if (block instanceof MachinePartBlock) {
            facing6(block, existing("block/" + path));
        } else if (block instanceof MENetworkAccessHatchBlock) {
            formed6(block, existing("block/" + path + "/" + path), existing("block/" + path + "/" + path + "_formed"));
        } else if (block instanceof MEPatternBufferBlock) {
            formed6(block, existing("block/" + path), existing("block/" + path + "_formed"));
        } else if (block instanceof ComputerCasingBlock) {
            horizontal4(block, existing("block/" + path), true);
        } else if (block == NamingFactory.definition().block()) {
            horizontal4(block, existing("block/naming_factory/naming_factory_base"), false);
        } else if (CrystalAssemblyLine.isUnit(block)) {
            active(block, path);
        } else if (block instanceof EnergyCoreBlock) {
            lit(block, existing("block/" + path));
        } else if (block instanceof SculkCrystalClusterBlock) {
            crossFacing(block, existing("block/" + path));
        } else {
            simpleBlock(block, existing(modelPath(path)));
        }
    }

    private void machine(Block block, String path) {
        String base = "block/" + path + "/" + path;
        ModelFile idle = existing(base);
        ModelFile active = existing(base + "_active");
        ModelFile paused = existing(base + "_paused");
        VariantBlockStateBuilder builder = getVariantBuilder(block);
        for (Direction facing : HORIZONTAL) {
            for (boolean running : BOOLEANS) {
                for (boolean isPaused : BOOLEANS) {
                    ModelFile model = running ? active : isPaused ? paused : idle;
                    builder.partialState()
                            .with(MultiblockControllerBlock.FACING, facing)
                            .with(MultiblockControllerBlock.RUNNING, running)
                            .with(MultiblockControllerBlock.PAUSED, isPaused)
                            .setModels(rotated(model, facing));
                }
            }
        }
    }

    private void facing6(Block block, ModelFile model) {
        VariantBlockStateBuilder builder = getVariantBuilder(block);
        for (Direction facing : Direction.values()) {
            builder.partialState().with(MachinePartBlock.FACING, facing).setModels(rotated(model, facing));
        }
    }

    // 正面位于模型顶面，按 AE2 催生器的角度映射旋转
    private void topFacing(Block block, ModelFile model) {
        VariantBlockStateBuilder builder = getVariantBuilder(block);
        for (Direction facing : Direction.values()) {
            ConfiguredModel.Builder<?> entry = ConfiguredModel.builder().modelFile(model);
            switch (facing) {
                case DOWN -> entry.rotationX(180);
                case NORTH -> entry.rotationX(90);
                case SOUTH -> entry.rotationX(90).rotationY(180);
                case EAST -> entry.rotationX(90).rotationY(90);
                case WEST -> entry.rotationX(90).rotationY(270);
                default -> {}
            }
            builder.partialState().with(BlockStateProperties.FACING, facing).setModels(entry.build());
        }
    }

    private void formed6(Block block, ModelFile plain, ModelFile formed) {
        VariantBlockStateBuilder builder = getVariantBuilder(block);
        for (Direction facing : Direction.values()) {
            for (boolean isFormed : BOOLEANS) {
                builder.partialState()
                        .with(MachinePartBlock.FACING, facing)
                        .with(MachinePartBlock.FORMED, isFormed)
                        .setModels(rotated(isFormed ? formed : plain, facing));
            }
        }
    }

    private void horizontal4(Block block, ModelFile model, boolean uvLock) {
        VariantBlockStateBuilder builder = getVariantBuilder(block);
        for (Direction facing : HORIZONTAL) {
            ConfiguredModel.Builder<?> entry =
                    ConfiguredModel.builder().modelFile(model).uvLock(uvLock);
            switch (facing) {
                case EAST -> entry.rotationY(90);
                case SOUTH -> entry.rotationY(180);
                case WEST -> entry.rotationY(270);
                default -> {}
            }
            builder.partialState()
                    .with(BlockStateProperties.HORIZONTAL_FACING, facing)
                    .setModels(entry.build());
        }
    }

    private void pipe(Block block, String modelPath) {
        String base = modelPath + "_axis_";
        ModelFile x = existing(base + "x");
        ModelFile y = existing(base + "y");
        ModelFile z = existing(base + "z");
        VariantBlockStateBuilder builder = getVariantBuilder(block);
        for (Direction facing : Direction.values()) {
            ModelFile model = switch (facing.getAxis()) {
                case X -> x;
                case Y -> y;
                case Z -> z;
            };
            builder.partialState().with(PipeBlock.FACING, facing).setModels(new ConfiguredModel(model));
        }
    }

    private void active(Block block, String path) {
        String base = "block/crystal_assembly_line/" + path;
        ModelFile idle = existing(base);
        ModelFile active = existing(base + "_active");
        VariantBlockStateBuilder builder = getVariantBuilder(block);
        for (boolean isActive : BOOLEANS) {
            builder.partialState()
                    .with(CrystalAssemblyLine.UNIT_ACTIVE, isActive)
                    .setModels(new ConfiguredModel(isActive ? active : idle));
        }
    }

    private void formedActive(Block block, String base) {
        ModelFile idle = existing(base);
        ModelFile formed = existing(base + "_formed");
        ModelFile active = existing(base + "_active");
        VariantBlockStateBuilder builder = getVariantBuilder(block);
        for (boolean isFormed : BOOLEANS) {
            for (boolean isActive : BOOLEANS) {
                ModelFile model = !isFormed ? idle : isActive ? active : formed;
                builder.partialState()
                        .with(FormedActiveBlock.FORMED, isFormed)
                        .with(FormedActiveBlock.ACTIVE, isActive)
                        .setModels(new ConfiguredModel(model));
            }
        }
    }

    private void activeFeature(Block block, String base) {
        ModelFile idle = existing(base);
        ModelFile active = existing(base + "_active");
        VariantBlockStateBuilder builder = getVariantBuilder(block);
        for (boolean isActive : BOOLEANS) {
            builder.partialState()
                    .with(ActiveFeatureBlock.ACTIVE, isActive)
                    .setModels(new ConfiguredModel(isActive ? active : idle));
        }
    }

    private void lit(Block block, ModelFile model) {
        VariantBlockStateBuilder builder = getVariantBuilder(block);
        for (boolean lit : BOOLEANS) {
            builder.partialState().with(BlockStateProperties.LIT, lit).setModels(new ConfiguredModel(model));
        }
    }

    private void energyCell(Block block, String basePath) {
        VariantBlockStateBuilder builder = getVariantBuilder(block);
        for (int level = 0; level <= EnergyCellBlock.MAX_FULLNESS; level++) {
            builder.partialState()
                    .with(EnergyCellBlock.ENERGY_STORAGE, level)
                    .setModels(new ConfiguredModel(existing(basePath + "_" + level)));
        }
    }

    private void controller(Block block, String basePath) {
        MultiPartBlockStateBuilder builder = getMultipartBuilder(block);
        for (ControllerBlock.ControllerBlockState state : ControllerBlock.ControllerBlockState.values()) {
            String suffix = state.getSerializedName();
            ModelFile blockModel = existing(basePath + "_block_" + suffix);
            ModelFile columnModel = existing(basePath + "_column_" + suffix);

            builder.part()
                    .modelFile(blockModel)
                    .addModel()
                    .condition(ControllerBlock.CONTROLLER_TYPE, ControllerBlock.ControllerRenderType.block)
                    .condition(ControllerBlock.CONTROLLER_STATE, state)
                    .end();
            builder.part()
                    .modelFile(columnModel)
                    .rotationX(90)
                    .rotationY(90)
                    .addModel()
                    .condition(ControllerBlock.CONTROLLER_TYPE, ControllerBlock.ControllerRenderType.column_x)
                    .condition(ControllerBlock.CONTROLLER_STATE, state)
                    .end();
            builder.part()
                    .modelFile(columnModel)
                    .addModel()
                    .condition(ControllerBlock.CONTROLLER_TYPE, ControllerBlock.ControllerRenderType.column_y)
                    .condition(ControllerBlock.CONTROLLER_STATE, state)
                    .end();
            builder.part()
                    .modelFile(columnModel)
                    .rotationX(90)
                    .addModel()
                    .condition(ControllerBlock.CONTROLLER_TYPE, ControllerBlock.ControllerRenderType.column_z)
                    .condition(ControllerBlock.CONTROLLER_STATE, state)
                    .end();
        }
        builder.part()
                .modelFile(existing(basePath + "_inside_a"))
                .addModel()
                .condition(ControllerBlock.CONTROLLER_TYPE, ControllerBlock.ControllerRenderType.inside_a)
                .condition(
                        ControllerBlock.CONTROLLER_STATE,
                        ControllerBlock.ControllerBlockState.offline,
                        ControllerBlock.ControllerBlockState.online)
                .end();
        builder.part()
                .modelFile(existing(basePath + "_inside_b"))
                .addModel()
                .condition(ControllerBlock.CONTROLLER_TYPE, ControllerBlock.ControllerRenderType.inside_b)
                .condition(
                        ControllerBlock.CONTROLLER_STATE,
                        ControllerBlock.ControllerBlockState.offline,
                        ControllerBlock.ControllerBlockState.online)
                .end();
        builder.part()
                .modelFile(existing(basePath + "_inside_a_conflicted"))
                .addModel()
                .condition(ControllerBlock.CONTROLLER_TYPE, ControllerBlock.ControllerRenderType.inside_a)
                .condition(ControllerBlock.CONTROLLER_STATE, ControllerBlock.ControllerBlockState.conflicted)
                .end();
        builder.part()
                .modelFile(existing(basePath + "_inside_b_conflicted"))
                .addModel()
                .condition(ControllerBlock.CONTROLLER_TYPE, ControllerBlock.ControllerRenderType.inside_b)
                .condition(ControllerBlock.CONTROLLER_STATE, ControllerBlock.ControllerBlockState.conflicted)
                .end();
    }

    private void crossFacing(Block block, ModelFile model) {
        VariantBlockStateBuilder builder = getVariantBuilder(block);
        for (Direction facing : Direction.values()) {
            ConfiguredModel.Builder<?> entry = ConfiguredModel.builder().modelFile(model);
            switch (facing) {
                case DOWN -> entry.rotationX(180);
                case NORTH -> entry.rotationX(90);
                case SOUTH -> entry.rotationX(90).rotationY(180);
                case EAST -> entry.rotationX(90).rotationY(90);
                case WEST -> entry.rotationX(90).rotationY(270);
                default -> {}
            }
            builder.partialState().with(BlockStateProperties.FACING, facing).setModels(entry.build());
        }
    }

    private String resolveModelPath(String path, BlockSet<?> def) {
        String declared = def.assets().modelPath();
        return declared != null ? declared : modelPath(path);
    }

    private ModelFile existing(String path) {
        return models().getExistingFile(Ids.of(path));
    }

    private static String modelPath(String path) {
        return path.startsWith("crystal_assembly_line_") ? "block/crystal_assembly_line/" + path : "block/" + path;
    }

    private static ConfiguredModel[] rotated(ModelFile model, Direction facing) {
        ConfiguredModel.Builder<?> builder = ConfiguredModel.builder().modelFile(model);
        switch (facing) {
            case EAST -> builder.rotationY(90).uvLock(true);
            case SOUTH -> builder.rotationY(180).uvLock(true);
            case WEST -> builder.rotationY(270).uvLock(true);
            case UP -> builder.rotationX(270).uvLock(true);
            case DOWN -> builder.rotationX(90).uvLock(true);
            default -> {}
        }
        return builder.build();
    }
}
