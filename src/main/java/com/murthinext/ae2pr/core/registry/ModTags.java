package com.murthinext.ae2pr.core.registry;

import com.murthinext.ae2pr.api.Ids;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.material.Fluid;

public final class ModTags {

    private ModTags() {}

    public static final TagKey<Item> KNIFE =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("ae2", "knife"));

    public static final TagKey<Fluid> ALIEN_LAVA = TagKey.create(Registries.FLUID, Ids.of("alien_lava"));

    // 电路板

    public static final TagKey<Item> CIRCUITS = ItemTags.create(Ids.of("circuits"));

    public static final TagKey<Item> CIRCUIT_AEV = ItemTags.create(Ids.of("circuits/aev"));

    public static final TagKey<Item> CIRCUIT_PAST = ItemTags.create(Ids.of("circuits/past"));

    public static final TagKey<Item> CIRCUIT_PAST_EX0 = ItemTags.create(Ids.of("circuits/past/ex0"));

    public static final TagKey<Item> CIRCUIT_PAST_EX1 = ItemTags.create(Ids.of("circuits/past/ex1"));

    public static final TagKey<Item> CIRCUIT_PAST_EX2 = ItemTags.create(Ids.of("circuits/past/ex2"));

    public static final TagKey<Item> CIRCUIT_PAST_EX3 = ItemTags.create(Ids.of("circuits/past/ex3"));

    public static final TagKey<Item> CIRCUIT_XPV = ItemTags.create(Ids.of("circuits/xpv"));
}
