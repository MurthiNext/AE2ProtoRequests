package com.murthinext.ae2pr.api.material;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/**
 * 材料的形态模板：决定默认物品 ID、Forge 标签目录与每件物品对应的流体量。
 */
public enum Form {

    INGOT("ingot", "ingots", 144),
    PLATE("plate", "plates", 144),
    DUST("dust", "dusts", 144),
    GEM("gem", "gems", 144),
    BLOCK("block", "storage_blocks", 1296);

    private static final String FORGE_NAMESPACE = "forge";

    private final String suffix;
    private final String tagDirectory;
    private final int defaultAmountMb;

    Form(String suffix, String tagDirectory, int defaultAmountMb) {
        this.suffix = suffix;
        this.tagDirectory = tagDirectory;
        this.defaultAmountMb = defaultAmountMb;
    }

    public String suffix() {
        return suffix;
    }

    public String itemId(String materialId) {
        return materialId + "_" + suffix;
    }

    public int defaultAmountMb() {
        return defaultAmountMb;
    }

    public TagKey<Item> tag(String materialId) {
        return TagKey.create(
                Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath(FORGE_NAMESPACE, tagDirectory + "/" + materialId));
    }

    public TagKey<Item> aggregateTag() {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(FORGE_NAMESPACE, tagDirectory));
    }
}
