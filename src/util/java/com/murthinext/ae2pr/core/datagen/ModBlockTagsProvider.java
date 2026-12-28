package com.murthinext.ae2pr.core.datagen;

import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.api.def.BlockAssets;
import com.murthinext.ae2pr.api.def.BlockSet;
import com.murthinext.ae2pr.api.def.ToolTier;
import com.murthinext.ae2pr.api.material.Form;
import com.murthinext.ae2pr.api.material.Material;
import com.murthinext.ae2pr.api.material.MaterialForm;
import com.murthinext.ae2pr.core.registry.ModBlocks;
import com.murthinext.ae2pr.core.registry.ModMaterials;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraftforge.common.Tags;
import net.minecraftforge.common.data.BlockTagsProvider;
import net.minecraftforge.common.data.ExistingFileHelper;
import net.minecraftforge.registries.RegistryObject;

/**
 * 工具标签：优先读取 BlockSet 元数据，机器等未接入的方块走旧表。
 */
public final class ModBlockTagsProvider extends BlockTagsProvider {

    private static final Map<String, ToolTier> LEGACY_TOOL_TIERS = Map.ofEntries(
            Map.entry("high_reactivity_lava_smelter", ToolTier.STONE),
            Map.entry("matter_phase_transformer", ToolTier.STONE),
            Map.entry("matter_refining_pool", ToolTier.STONE),
            Map.entry("applied_energy_battery_station", ToolTier.STONE),
            Map.entry("matter_energy_conversion_tower", ToolTier.STONE),
            Map.entry("crystal_reaction_chamber", ToolTier.STONE),
            Map.entry("crystal_workstation", ToolTier.STONE),
            Map.entry("jig", ToolTier.STONE),
            Map.entry("filter_press", ToolTier.STONE));

    public ModBlockTagsProvider(
            PackOutput output,
            CompletableFuture<HolderLookup.Provider> lookupProvider,
            ExistingFileHelper existingFileHelper) {
        super(output, lookupProvider, ae2pr.MODID, existingFileHelper);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        for (RegistryObject<Block> entry : ModBlocks.BLOCKS.getEntries()) {
            Block block = entry.get();
            String path = entry.getId().getPath();
            BlockSet<?> def = ModBlocks.byId(path);
            if (def != null) {
                addTrackedTags(block, def);
                continue;
            }
            addLegacyTags(block, path);
        }

        for (Material material : ModMaterials.ALL) {
            material.form(Form.BLOCK).flatMap(MaterialForm::ownItem).ifPresent(holder -> {
                if (holder.get() instanceof BlockItem blockItem) {
                    Block block = blockItem.getBlock();
                    var storageBlockTag = BlockTags.create(
                            ResourceLocation.fromNamespaceAndPath("forge", "storage_blocks/" + material.id()));
                    tag(storageBlockTag).add(block);
                    tag(Tags.Blocks.STORAGE_BLOCKS).addTag(storageBlockTag);
                }
            });
        }
    }

    private void addTrackedTags(Block block, BlockSet<?> def) {
        BlockAssets assets = def.assets();
        if (!assets.automaticToolTags()) {
            return;
        }
        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(block);
        switch (assets.toolTier()) {
            case STONE -> tag(BlockTags.NEEDS_STONE_TOOL).add(block);
            case IRON -> tag(BlockTags.NEEDS_IRON_TOOL).add(block);
            case NONE -> {}
        }
        for (TagKey<Block> key : assets.tags()) {
            tag(key).add(block);
        }
    }

    private void addLegacyTags(Block block, String path) {
        if (block instanceof LiquidBlock) {
            return;
        }
        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(block);
        switch (LEGACY_TOOL_TIERS.getOrDefault(path, ToolTier.NONE)) {
            case STONE -> tag(BlockTags.NEEDS_STONE_TOOL).add(block);
            case IRON -> tag(BlockTags.NEEDS_IRON_TOOL).add(block);
            case NONE -> {}
        }
    }
}
