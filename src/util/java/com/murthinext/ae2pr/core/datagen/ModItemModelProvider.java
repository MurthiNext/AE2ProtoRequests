package com.murthinext.ae2pr.core.datagen;

import appeng.block.networking.EnergyCellBlock;
import com.murthinext.ae2pr.api.def.BlockSet;
import com.murthinext.ae2pr.api.material.Material;
import com.murthinext.ae2pr.api.material.MaterialForm;
import com.murthinext.ae2pr.api.material.MaterialItem;
import com.murthinext.ae2pr.core.registry.ModBlocks;
import com.murthinext.ae2pr.core.registry.ModItems;
import com.murthinext.ae2pr.core.registry.ModMaterials;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.client.model.generators.ItemModelBuilder;
import net.minecraftforge.client.model.generators.ItemModelProvider;
import net.minecraftforge.common.data.ExistingFileHelper;
import net.minecraftforge.registries.RegistryObject;

/**
 * 物品模型：优先读取 BlockSet 元数据，机器等未接入的方块走旧集合。
 * 自定义模型与桶由手写文件或 MaterialModelProvider 负责。
 */
public final class ModItemModelProvider extends ItemModelProvider {

    private static final Set<String> NESTED = Set.of(
            "crystal_assembly_line",
            "crystal_reaction_chamber",
            "crystal_workstation",
            "filter_press",
            "high_reactivity_lava_smelter",
            "integrated_mass_fabricator",
            "jig",
            "matter_energy_conversion_tower",
            "matter_phase_transformer",
            "matter_refining_pool",
            "applied_energy_battery_station",
            "multi_factory",
            "naming_factory");

    private static final Set<String> BESPOKE = Set.of(
            "alien_lava_bucket",
            "coarse_meteorite_slurry_bucket",
            "coarse_meteorite_solution_bucket",
            "angel_halo",
            "dense_matter_cannon",
            "matter_confinement_frame",
            "maybe_singularity",
            "multi_level_emitter",
            "multi_threshold_level_emitter",
            "quantum_entanglement_interface_part",
            "sky_dome_annihilation_plane");

    private static final Map<String, String> ITEM_TEXTURE_FOLDERS = buildItemTextureFolders();

    private static Map<String, String> buildItemTextureFolders() {
        Map<String, String> folders = new HashMap<>();
        putFolder(
                folders,
                "upgrade",
                List.of(
                        "super_stack_card",
                        "past_base_card",
                        "past_speed_card",
                        "past_parallel_card",
                        "past_energy_card",
                        "aev_base_card",
                        "aev_speed_card",
                        "aev_parallel_card",
                        "aev_energy_card"));
        putFolder(folders, "cell", List.of("filter_cell", "advanced_filter_cell", "collapsed_item_storage_cell"));
        putFolder(
                folders,
                "circuit",
                List.of(
                        "computation_cell_component_1tops",
                        "computation_cell_component_4tops",
                        "computation_cell_component_16tops",
                        "computation_cell_component_64tops",
                        "computation_cell_component_256tops",
                        "crystal_processor",
                        "crystal_processor_assembly",
                        "crystal_processor_computer",
                        "crystal_processor_mainframe"));
        putFolder(
                folders,
                "singularity",
                List.of(
                        "uncharged_singularity",
                        "high_energy_singularity",
                        "hyper_energy_singularity",
                        "stellar_energy_singularity"));
        putFolder(
                folders,
                "equipment",
                List.of("matter_helmet", "matter_chestplate", "matter_leggings", "matter_boots", "proto_terminal"));
        putFolder(
                folders,
                "gem",
                List.of("zircon", "sculk_crystal", "deep_dark_sculk_crystal", "echo_crystal", "resonant_echo_crystal"));
        putFolder(
                folders,
                "stuff",
                List.of(
                        "carbon_fiber",
                        "carbon_fiber_plate",
                        "anti_reaction_stabilizing_plate",
                        "fine_fluix_wire",
                        "crystaline",
                        "zircon_brick",
                        "single_plate_press",
                        "logistics_processor",
                        "printed_logistics_processor",
                        "logistics_processor_press",
                        "diamond_wafer",
                        "diamond_soc_wafer",
                        "diamond_soc",
                        "zircon_circuit_board",
                        "zircon_printed_circuit_board"));
        return Map.copyOf(folders);
    }

    private static void putFolder(Map<String, String> folders, String folder, List<String> ids) {
        for (String id : ids) {
            if (folders.put(id, folder) != null) {
                throw new IllegalStateException("Duplicate item texture folder mapping for " + id);
            }
        }
    }

    public ModItemModelProvider(PackOutput output, String modId, ExistingFileHelper existingFileHelper) {
        super(output, modId, existingFileHelper);
    }

    @Override
    protected void registerModels() {
        for (RegistryObject<Block> entry : ModBlocks.BLOCKS.getEntries()) {
            String path = entry.getId().getPath();
            if (entry.get().asItem() == Items.AIR) {
                continue;
            }
            BlockSet<?> def = ModBlocks.byId(path);
            if (def != null) {
                registerTrackedModel(path, def);
                continue;
            }
            registerLegacyModel(path);
        }

        Set<String> materialModelPaths = materialModelPaths();
        for (RegistryObject<Item> entry : ModItems.ITEMS.getEntries()) {
            Item item = entry.get();
            String id = entry.getId().getPath();
            if (item instanceof BlockItem || materialModelPaths.contains(id) || BESPOKE.contains(id)) {
                continue;
            }
            String folder = ITEM_TEXTURE_FOLDERS.get(id);
            if (folder == null) {
                throw new IllegalStateException("Missing item texture folder mapping for " + id);
            }
            withExistingParent(id, mcLoc("item/generated")).texture("layer0", modLoc("item/" + folder + "/" + id));
        }
    }

    private void registerTrackedModel(String path, BlockSet<?> def) {
        switch (def.assets().itemModel()) {
            case NONE -> {}
            case DEFAULT -> withExistingParent(path, modLoc("block/" + blockParent(path)));
            case NESTED -> withExistingParent(path, modLoc("block/" + path + "/" + path));
            case CROSS ->
                withExistingParent(path, mcLoc("item/generated")).texture("layer0", modLoc("block/budding/" + path));
            case PARENT -> {
                String parent = def.assets().itemParent();
                if (parent == null) {
                    throw new IllegalStateException("Missing item parent for " + path);
                }
                withExistingParent(path, modLoc(parent));
            }
            case ENERGY_CELL -> {
                String base = def.assets().modelPath();
                if (base == null) {
                    throw new IllegalStateException("Missing model path for energy cell " + path);
                }
                ItemModelBuilder builder = withExistingParent(path, modLoc(base + "_0"));
                ResourceLocation predicate = ResourceLocation.fromNamespaceAndPath("ae2", "fill_level");
                for (int level = 1; level <= EnergyCellBlock.MAX_FULLNESS; level++) {
                    float threshold = level / (float) (EnergyCellBlock.MAX_FULLNESS + 1);
                    builder.override()
                            .predicate(predicate, threshold)
                            .model(getExistingFile(modLoc(base + "_" + level)))
                            .end();
                }
            }
        }
    }

    private void registerLegacyModel(String path) {
        if (BESPOKE.contains(path)) {
            return;
        }
        withExistingParent(path, modLoc("block/" + blockParent(path)));
    }

    private static String blockParent(String path) {
        if (path.startsWith("crystal_assembly_line_")) {
            return "crystal_assembly_line/" + path;
        }
        return NESTED.contains(path) ? path + "/" + path : path;
    }

    private static Set<String> materialModelPaths() {
        Set<String> paths = new HashSet<>();
        for (Material material : ModMaterials.ALL) {
            for (MaterialForm form : material.forms()) {
                if (form.origin() instanceof MaterialForm.Origin.Own own
                        && own.item().get() instanceof MaterialItem) {
                    paths.add(form.form().itemId(material.id()));
                }
            }
            material.fluid().ifPresent(fluid -> paths.add(fluid.id() + "_bucket"));
        }
        return paths;
    }

    @Override
    public String getName() {
        return "AE2PR Item Models";
    }
}
