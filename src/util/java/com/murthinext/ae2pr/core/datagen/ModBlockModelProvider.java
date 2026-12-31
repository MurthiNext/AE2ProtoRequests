package com.murthinext.ae2pr.core.datagen;

import appeng.block.networking.EnergyCellBlock;
import com.murthinext.ae2pr.api.def.BlockSet;
import com.murthinext.ae2pr.core.registry.MachinePartSet;
import com.murthinext.ae2pr.core.registry.ModBlocks;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.model.generators.BlockModelBuilder;
import net.minecraftforge.client.model.generators.BlockModelProvider;
import net.minecraftforge.client.model.generators.ModelBuilder;
import net.minecraftforge.client.model.generators.ModelFile;
import net.minecraftforge.common.data.ExistingFileHelper;

/**
 * 标准及模板化方块模型生成器。
 */
public final class ModBlockModelProvider extends BlockModelProvider {

    private static final String CUTOUT_MIPPED = "cutout_mipped";
    private static final String MC_CUTOUT = "minecraft:cutout";
    private static final float OVERLAY_OUTSET = 0.01F;
    private static final float SECOND_OVERLAY_OUTSET = 0.02F;
    private static final float THIRD_OVERLAY_OUTSET = 0.03F;

    private static final List<String> CASINGS = List.of(
            "aev_machine_casing",
            "crystal_energy_aggregation_casing",
            "crystal_energy_injection_casing",
            "crystal_reinforced_composite_machine_casing",
            "logistics_control_casing",
            "mass_aggregation_casing",
            "potential_storage_block",
            "xpv_machine_casing",
            "zirconia_corundum_bricks",
            "zirconium_iron_alloy_machine_casing");

    private static final List<String> ENERGY_CORES =
            List.of("high_energy_core", "hyper_energy_core", "stellar_energy_core");

    private static final List<String> BUDDING_SCULK = List.of(
            "chipped_budding_sculk_crystal",
            "damaged_budding_sculk_crystal",
            "flawed_budding_sculk_crystal",
            "flawless_budding_sculk_crystal");

    private static final List<String> STORAGE_BLOCKS =
            List.of("dense_sky_stone_block", "meteor_steel_block", "sculk_crystal_block", "zircon_block");

    private static final List<String> SIMPLE_FEATURES = List.of("phase_change_heat_vent");

    private static final List<String> DEVICES = List.of("quantum_entanglement_interface", "redstone_requester");

    private static final List<String> GLASS_BLOCKS =
            List.of("crystal_glass", "fireproof_crystal_glass", "quantum_containment_glass", "reinforced_glass");

    private static final List<String> METEORITE_ORES = List.of(
            "meteorite_copper_ore",
            "meteorite_diamond_ore",
            "meteorite_emerald_ore",
            "meteorite_gold_ore",
            "meteorite_iron_ore",
            "meteorite_lapis_ore",
            "meteorite_zircon_ore");

    private static final List<String> SCULK_CLUSTERS = List.of(
            "small_sculk_crystal_bud", "medium_sculk_crystal_bud", "large_sculk_crystal_bud", "sculk_crystal_cluster");

    private static final List<String> ASSEMBLY_LINE_UNITS =
            List.of("unit", "charging_unit", "advanced_charging_unit", "parallel_unit", "speed_unit");

    private static final Map<String, String> FLUID_PARTICLES = Map.of(
            "alien_lava", "block/fluid/alien_lava_still",
            "certus_solution", "block/material_sets/fluid/liquid",
            "liquid_echo", "block/fluid/liquid_echo_still",
            "liquid_sculk", "block/fluid/liquid_sculk_still",
            "matter_glue", "block/material_sets/metallic/liquid");

    private static final List<MachineSpec> MACHINES = List.of(
            new MachineSpec("applied_energy_battery_station", "powerstation"),
            new MachineSpec("crystal_assembly_line", "amethyst_process"),
            new MachineSpec("crystal_reaction_chamber", "certus_react"),
            new MachineSpec("crystal_workstation", "certus_process"),
            new MachineSpec("filter_press", "certus_process"),
            new MachineSpec("high_reactivity_lava_smelter", "lava_process"),
            new MachineSpec("integrated_mass_fabricator", "mass_fabricator"),
            new MachineSpec("jig", "certus_process"),
            new MachineSpec("matter_energy_conversion_tower", "amethyst_react"),
            new MachineSpec("matter_phase_transformer", "lava_process"),
            new MachineSpec("matter_refining_pool", "lava_process"),
            new MachineSpec("multi_factory", "amethyst_process"),
            new MachineSpec("ore_processing_terminal", "terminal"));

    public ModBlockModelProvider(PackOutput output, String modId, ExistingFileHelper existingFileHelper) {
        super(output, modId, existingFileHelper);
    }

    @Override
    protected void registerModels() {
        registerCubeAllModels();
        registerSpecialParents();
        registerFluidModels();
        registerAssemblyLineModels();
        registerFeatureStateModels();
        registerEnergyCellModels();
        registerControllerModels();
        registerMachinePartModels();
        registerMachineModels();
        registerPipeModels();
    }

    private void registerCubeAllModels() {
        cubeAllGroup("casing", CASINGS);
        cubeAllGroup("energy_core", ENERGY_CORES);
        cubeAllGroup("budding", BUDDING_SCULK);
        cubeAllGroup("storage_block", STORAGE_BLOCKS);
        cubeAllGroup("feature", SIMPLE_FEATURES);
        cubeAllGroup("device", DEVICES);
        cubeAllGroup("meteorite_ore", METEORITE_ORES);

        for (String name : GLASS_BLOCKS) {
            cubeAll("block/" + name, modLoc("block/glass/" + name)).ao(false).renderType(CUTOUT_MIPPED);
        }
    }

    private void cubeAllGroup(String folder, List<String> names) {
        for (String name : names) {
            cubeAll("block/" + name, modLoc("block/" + folder + "/" + name));
        }
    }

    private void registerSpecialParents() {
        for (String name : SCULK_CLUSTERS) {
            cross("block/" + name, modLoc("block/budding/" + name)).renderType(MC_CUTOUT);
        }
        cubeBottomTop(
                        "block/budding_accelerator",
                        modLoc("block/device/budding_accelerator/side"),
                        modLoc("block/device/budding_accelerator/back"),
                        modLoc("block/device/budding_accelerator/front"))
                .texture("particle", modLoc("block/device/budding_accelerator/side"));

        getBuilder("block/drive/collapsed_item_storage_cell")
                .parent(new ModelFile.UncheckedModelFile("ae2:block/drive/drive_cell"))
                .texture("cell", modLoc("block/drive/collapsed_item_storage_cell"));

        withExistingParent("block/rebirth_cauldron", mcLoc("block/template_cauldron_full"))
                .texture("bottom", mcLoc("block/cauldron_bottom"))
                .texture("content", modLoc("block/fluid/rebirth_catalyst_still"))
                .texture("inside", mcLoc("block/cauldron_inner"))
                .texture("particle", mcLoc("block/cauldron_side"))
                .texture("side", mcLoc("block/cauldron_side"))
                .texture("top", mcLoc("block/cauldron_top"));
    }

    private void registerFluidModels() {
        for (Map.Entry<String, String> entry : FLUID_PARTICLES.entrySet()) {
            getBuilder("block/" + entry.getKey()).texture("particle", modLoc(entry.getValue()));
        }
    }

    private void registerAssemblyLineModels() {
        String prefix = "block/crystal_assembly_line/";
        cubeAll(prefix + "crystal_assembly_line_casing", modLoc(prefix + "casing"));
        cubeAll(prefix + "crystal_assembly_line_grating", modLoc(prefix + "grating"));

        String unitTemplate = prefix + "crystal_assembly_line_unit_active";
        emissiveOverlayCube(unitTemplate)
                .texture("all", modLoc(prefix + "unit"))
                .texture("overlay", modLoc(prefix + "unit_bloom"));

        for (String unit : ASSEMBLY_LINE_UNITS) {
            cubeAll(prefix + "crystal_assembly_line_" + unit, modLoc(prefix + unit))
                    .renderType(CUTOUT_MIPPED);
            if (!unit.equals("unit")) {
                withExistingParent(prefix + "crystal_assembly_line_" + unit + "_active", modLoc(unitTemplate))
                        .renderType(CUTOUT_MIPPED)
                        .texture("particle", "#all")
                        .texture("all", modLoc(prefix + unit))
                        .texture("overlay", modLoc(prefix + unit + "_bloom"));
            }
        }
    }

    private void registerFeatureStateModels() {
        for (String name : List.of("dense_matter_frame", "matter_energy_resonance_coil")) {
            String base = "block/" + name;
            String texture = "block/feature/" + name;
            cubeAll(base, modLoc(texture)).renderType(CUTOUT_MIPPED);
            emissiveOverlayCube(base + "_formed")
                    .texture("all", modLoc(texture))
                    .texture("overlay", modLoc(texture + "_formed_emissive"));
            emissiveOverlayCube(base + "_active")
                    .texture("all", modLoc(texture))
                    .texture("overlay", modLoc(texture + "_active_emissive"));
        }

        String focusing = "block/focusing_unit";
        String focusingTex = "block/feature/focusing_unit";
        ResourceLocation focusingFront = modLoc(focusingTex);
        ResourceLocation focusingSide = modLoc(focusingTex + "_side");
        facingFrontCube(focusing, focusingFront, focusingSide);
        facingFrontEmissiveCube(
                focusing + "_formed", focusingFront, focusingSide, modLoc(focusingTex + "_formed_emissive"));
        facingFrontEmissiveCube(
                focusing + "_active", focusingFront, focusingSide, modLoc(focusingTex + "_active_emissive"));
    }

    private void registerEnergyCellModels() {
        String template = "block/energy_cell/energy_cell_overlay";
        emissiveOverlayCube(template);
        registerEnergyCellTier(ModBlocks.STABLE_APPLIED_ENERGY_CELL, template);
        registerEnergyCellTier(ModBlocks.SEQUENCE_FOLDING_APPLIED_ENERGY_CELL, template);
    }

    private void registerEnergyCellTier(BlockSet<?> cell, String template) {
        String base = cell.assets().modelPath();
        if (base == null) {
            throw new IllegalStateException("Missing model path for energy cell " + cell.id());
        }
        String texture = "block/device/energy_cell/" + cell.id();
        cubeAll(base + "_0", modLoc(texture));
        for (int level = 1; level <= EnergyCellBlock.MAX_FULLNESS; level++) {
            withExistingParent(base + "_" + level, modLoc(template))
                    .renderType(CUTOUT_MIPPED)
                    .texture("particle", "#all")
                    .texture("all", modLoc(texture))
                    .texture("overlay", modLoc(texture + "_overlay_" + level));
        }
    }

    private void registerControllerModels() {
        String base = "block/controller/computation_controller";
        String tex = "block/controller/controller";

        controllerLightsTemplate(base + "_block_lights", tex, "#lights", "#block");
        controllerLightsTemplate(base + "_column_lights", tex, "#end_lights", "#end_block");

        cubeAll(base + "_block_offline", modLoc(tex));
        controllerBlockState(base + "_block_online", base + "_block_lights", tex + "_powered", tex + "_lights");
        controllerBlockState(base + "_block_conflicted", base + "_block_lights", tex + "_powered", tex + "_conflict");

        cubeColumn(base + "_column_offline", modLoc(tex + "_column"), modLoc(tex));
        controllerColumnState(base + "_column_online", base + "_column_lights", "_powered", "_lights");
        controllerColumnState(base + "_column_conflicted", base + "_column_lights", "_powered", "_conflict");

        cubeAll(base + "_inside_a", modLoc(tex + "_inside_a"));
        cubeAll(base + "_inside_b", modLoc(tex + "_inside_b"));
        controllerBlockState(
                base + "_inside_a_conflicted",
                base + "_block_lights",
                tex + "_inside_a_powered",
                tex + "_inside_a_conflict");
        controllerBlockState(
                base + "_inside_b_conflicted",
                base + "_block_lights",
                tex + "_inside_b_powered",
                tex + "_inside_b_conflict");
    }

    private void controllerLightsTemplate(String path, String particleTex, String endLights, String endBlock) {
        BlockModelBuilder builder = withExistingParent(path, mcLoc("block/block"))
                .renderType(MC_CUTOUT)
                .texture("particle", modLoc(particleTex));
        ModelBuilder<BlockModelBuilder>.ElementBuilder lights =
                builder.element().from(0, 0, 0).to(16, 16, 16).shade(false);
        ModelBuilder<BlockModelBuilder>.ElementBuilder block =
                builder.element().from(0, 0, 0).to(16, 16, 16);
        for (Direction dir : Direction.values()) {
            boolean isEnd = dir == Direction.UP || dir == Direction.DOWN;
            lights.face(dir)
                    .texture(isEnd ? endLights : "#lights")
                    .uvs(0, 0, 16, 16)
                    .emissivity(15, 15)
                    .end();
            block.face(dir)
                    .texture(isEnd ? endBlock : "#block")
                    .uvs(0, 0, 16, 16)
                    .end();
        }
        lights.end();
        block.end();
    }

    private void controllerBlockState(String path, String parent, String blockTex, String lightsTex) {
        withExistingParent(path, modLoc(parent))
                .texture("block", modLoc(blockTex))
                .texture("lights", modLoc(lightsTex));
    }

    private void controllerColumnState(String path, String parent, String blockSuffix, String lightsSuffix) {
        String tex = "block/controller/controller";
        withExistingParent(path, modLoc(parent))
                .texture("block", modLoc(tex + "_column" + blockSuffix))
                .texture("lights", modLoc(tex + "_column" + lightsSuffix))
                .texture("end_block", modLoc(tex + blockSuffix))
                .texture("end_lights", modLoc(tex + lightsSuffix));
    }

    private void registerMachinePartModels() {
        String tpl = "block/machine_part/";
        busOrHatchTemplate(tpl + "input_bus", "item_hatch_input", "pipe_in_emissive");
        busOrHatchTemplate(tpl + "output_bus", "item_hatch_output", "pipe_out_emissive");
        busOrHatchTemplate(tpl + "input_hatch", "fluid_hatch_input", "pipe_in_emissive");
        busOrHatchTemplate(tpl + "output_hatch", "fluid_hatch_output", "pipe_out_emissive");

        frontOverlayCube(tpl + "network_access_hatch", "overlay", "overlay_emissive")
                .texture("all", modLoc("block/casing/me_hatch"))
                .texture("overlay", modLoc("block/overlay/network_access_hatch"))
                .texture("overlay_emissive", modLoc("block/overlay/network_access_hatch_emissive"));

        machinePartVariants(ModBlocks.QUARTZ_PARTS, "block/casing/crystal_reinforced_composite_machine_casing");
        machinePartVariants(ModBlocks.AEV_PARTS, "block/casing/aev_machine_casing");
        machinePartVariants(ModBlocks.XPV_PARTS, "block/casing/xpv_machine_casing");

        String hatchBase = "block/me_network_access_hatch/me_network_access_hatch";
        withExistingParent(hatchBase, modLoc(tpl + "network_access_hatch"));
        withExistingParent(hatchBase + "_formed", modLoc(tpl + "network_access_hatch"))
                .texture("all", modLoc("block/casing/crystal_reinforced_composite_machine_casing"));

        withExistingParent("block/me_data_link_hatch", modLoc(hatchBase))
                .texture("overlay", modLoc("block/overlay/data_link_hatch"))
                .texture("overlay_emissive", modLoc("block/overlay/data_link_hatch_emissive"));
        withExistingParent("block/me_data_link_hatch_formed", modLoc(hatchBase + "_formed"))
                .texture("overlay", modLoc("block/overlay/data_link_hatch"))
                .texture("overlay_emissive", modLoc("block/overlay/data_link_hatch_emissive"));

        withExistingParent("block/me_pattern_buffer", modLoc(hatchBase))
                .texture("overlay", modLoc("block/overlay/pattern_buffer"))
                .texture("overlay_emissive", modLoc("block/overlay/pattern_buffer_emissive"));
        withExistingParent("block/me_pattern_buffer_formed", modLoc(hatchBase + "_formed"))
                .texture("overlay", modLoc("block/overlay/pattern_buffer"))
                .texture("overlay_emissive", modLoc("block/overlay/pattern_buffer_emissive"));

        withExistingParent("block/me_pattern_buffer_mirror", modLoc(hatchBase))
                .texture("overlay", modLoc("block/overlay/pattern_buffer_mirror"))
                .texture("overlay_emissive", modLoc("block/overlay/pattern_buffer_mirror_emissive"));
        withExistingParent("block/me_pattern_buffer_mirror_formed", modLoc(hatchBase + "_formed"))
                .texture("overlay", modLoc("block/overlay/pattern_buffer_mirror"))
                .texture("overlay_emissive", modLoc("block/overlay/pattern_buffer_mirror_emissive"));
    }

    private void busOrHatchTemplate(String path, String overlay, String emissive) {
        BlockModelBuilder builder = withExistingParent(path, mcLoc("block/block"))
                .renderType(CUTOUT_MIPPED)
                .texture("particle", "#all")
                .texture("overlay_pipe", modLoc("block/overlay/pipe"))
                .texture("overlay", modLoc("block/overlay/" + overlay))
                .texture("overlay_emissive", modLoc("block/overlay/" + emissive));
        addFullCube(builder, "#all");
        addNorthOverlay(builder, -OVERLAY_OUTSET, "#overlay_pipe", false);
        addNorthOverlay(builder, -SECOND_OVERLAY_OUTSET, "#overlay", false);
        addNorthOverlay(builder, -THIRD_OVERLAY_OUTSET, "#overlay_emissive", true);
    }

    private void machinePartVariants(MachinePartSet parts, String casing) {
        String tpl = "block/machine_part/";
        withExistingParent("block/" + parts.inputBus().id(), modLoc(tpl + "input_bus"))
                .texture("all", modLoc(casing));
        withExistingParent("block/" + parts.outputBus().id(), modLoc(tpl + "output_bus"))
                .texture("all", modLoc(casing));
        withExistingParent("block/" + parts.inputHatch().id(), modLoc(tpl + "input_hatch"))
                .texture("all", modLoc(casing));
        withExistingParent("block/" + parts.outputHatch().id(), modLoc(tpl + "output_hatch"))
                .texture("all", modLoc(casing));
        if (parts.dualInputHatch() != null) {
            withExistingParent("block/" + parts.dualInputHatch().id(), modLoc(tpl + "input_hatch"))
                    .texture("all", modLoc(casing))
                    .texture("overlay", modLoc("block/overlay/dual_hatch_input"));
        }
        if (parts.dualOutputHatch() != null) {
            withExistingParent("block/" + parts.dualOutputHatch().id(), modLoc(tpl + "output_hatch"))
                    .texture("all", modLoc(casing))
                    .texture("overlay", modLoc("block/overlay/dual_hatch_output"));
        }
    }

    private void registerMachineModels() {
        for (MachineSpec machine : MACHINES) {
            String base = "block/" + machine.id() + "/" + machine.id();
            String front = "block/controller_front/" + machine.front();
            frontOverlayCube(base, "overlay_front", "overlay_front_emissive")
                    .texture("all", modLoc("block/controller_casing/" + machine.id()))
                    .texture("overlay_front", modLoc(front))
                    .texture("overlay_front_emissive", modLoc(front + "_emissive"));
            machineStateVariants(base, front);
        }
    }

    private void machineStateVariants(String base, String front) {
        for (String state : List.of("active", "paused")) {
            withExistingParent(base + "_" + state, modLoc(base))
                    .texture("overlay_front", modLoc(front + "_" + state))
                    .texture("overlay_front_emissive", modLoc(front + "_" + state + "_emissive"));
        }
    }

    private void registerPipeModels() {
        registerPipe("meteor_steel", true);
        registerPipe("strontium", false);
    }

    private void registerPipe(String material, boolean hasOverlay) {
        String base = "block/pipe/" + material;
        for (Direction.Axis axis : Direction.Axis.values()) {
            BlockModelBuilder builder = withExistingParent(base + "/pipe_axis_" + axis.getName(), mcLoc("block/block"))
                    .renderType(CUTOUT_MIPPED)
                    .texture("particle", modLoc("block/pipe/particle/" + material))
                    .texture("l0_side", modLoc(base + "/side"))
                    .texture("l0_end", modLoc(base + "/end"));
            if (hasOverlay) {
                builder.texture("l1_side", modLoc("block/pipe/overlay/" + material));
            }
            ModelBuilder<BlockModelBuilder>.ElementBuilder core =
                    builder.element().from(0, 0, 0).to(16, 16, 16);
            ModelBuilder<BlockModelBuilder>.ElementBuilder overlay = hasOverlay
                    ? builder.element()
                            .from(-OVERLAY_OUTSET, -OVERLAY_OUTSET, -OVERLAY_OUTSET)
                            .to(16 + OVERLAY_OUTSET, 16 + OVERLAY_OUTSET, 16 + OVERLAY_OUTSET)
                    : null;
            for (Direction dir : Direction.values()) {
                boolean isEnd = dir.getAxis() == axis;
                core.face(dir)
                        .texture(isEnd ? "#l0_end" : "#l0_side")
                        .tintindex(0)
                        .cullface(dir)
                        .end();
                if (overlay != null && !isEnd) {
                    overlay.face(dir)
                            .texture("#l1_side")
                            .tintindex(2)
                            .cullface(dir)
                            .end();
                }
            }
            core.end();
            if (overlay != null) {
                overlay.end();
            }
        }
    }

    private BlockModelBuilder facingFrontCube(String path, ResourceLocation front, ResourceLocation side) {
        BlockModelBuilder builder = withExistingParent(path, mcLoc("block/block"))
                .renderType(CUTOUT_MIPPED)
                .texture("particle", side)
                .texture("front", front)
                .texture("side", side);
        ModelBuilder<BlockModelBuilder>.ElementBuilder cube =
                builder.element().from(0, 0, 0).to(16, 16, 16);
        for (Direction dir : Direction.values()) {
            cube.face(dir)
                    .texture(dir == Direction.NORTH ? "#front" : "#side")
                    .cullface(dir)
                    .end();
        }
        cube.end();
        return builder;
    }

    private BlockModelBuilder facingFrontEmissiveCube(
            String path, ResourceLocation front, ResourceLocation side, ResourceLocation overlay) {
        BlockModelBuilder builder = facingFrontCube(path, front, side).texture("overlay", overlay);
        addNorthOverlay(builder, -OVERLAY_OUTSET, "#overlay", true);
        return builder;
    }

    private BlockModelBuilder emissiveOverlayCube(String path) {
        BlockModelBuilder builder = withExistingParent(path, mcLoc("block/block"))
                .renderType(CUTOUT_MIPPED)
                .texture("particle", "#all");
        addFullCube(builder, "#all");
        ModelBuilder<BlockModelBuilder>.ElementBuilder overlay = builder.element()
                .from(-OVERLAY_OUTSET, -OVERLAY_OUTSET, -OVERLAY_OUTSET)
                .to(16 + OVERLAY_OUTSET, 16 + OVERLAY_OUTSET, 16 + OVERLAY_OUTSET)
                .shade(false)
                .emissivity(15, 15);
        for (Direction dir : Direction.values()) {
            overlay.face(dir).texture("#overlay").cullface(dir).end();
        }
        overlay.end();
        return builder;
    }

    private BlockModelBuilder frontOverlayCube(String path, String overlayKey, String emissiveKey) {
        BlockModelBuilder builder = withExistingParent(path, mcLoc("block/block"))
                .renderType(CUTOUT_MIPPED)
                .texture("particle", "#all");
        addFullCube(builder, "#all");
        addNorthOverlay(builder, -OVERLAY_OUTSET, "#" + overlayKey, false);
        addNorthOverlay(builder, -SECOND_OVERLAY_OUTSET, "#" + emissiveKey, true);
        return builder;
    }

    private static void addFullCube(BlockModelBuilder builder, String texture) {
        ModelBuilder<BlockModelBuilder>.ElementBuilder cube =
                builder.element().from(0, 0, 0).to(16, 16, 16);
        for (Direction dir : Direction.values()) {
            cube.face(dir).texture(texture).cullface(dir).end();
        }
        cube.end();
    }

    private static void addNorthOverlay(BlockModelBuilder builder, float z, String texture, boolean emissive) {
        ModelBuilder<BlockModelBuilder>.ElementBuilder plane =
                builder.element().from(0, 0, z).to(16, 16, z);
        if (emissive) {
            plane.shade(false).emissivity(15, 15);
        }
        plane.face(Direction.NORTH).texture(texture).cullface(Direction.NORTH).end();
        plane.end();
    }

    @Override
    public String getName() {
        return "AE2PR Block Models";
    }

    private record MachineSpec(String id, String front) {}
}
