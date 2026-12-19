package com.murthinext.ae2pr.api.material;

import com.murthinext.ae2pr.api.def.FluidBlockFactory;
import com.murthinext.ae2pr.api.def.FluidBuilder;
import com.murthinext.ae2pr.api.def.FluidSet;
import com.murthinext.ae2pr.api.def.type.SimpleFluidType;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.registries.RegistryObject;

/**
 * 材料构建器：所有标准形态在链式调用中直接注册物品，{@link #register()} 为唯一终点。
 */
public final class MaterialBuilder {

    private static final String TEXTURE_ROOT = "block/material_sets/";

    private final MaterialRegistry registry;
    private final String id;
    private final Map<Form, MaterialForm> forms = new LinkedHashMap<>();
    private final Map<Form, List<ResourceLocation>> extraLayers = new LinkedHashMap<>();
    private final Map<Form, String> formModelSets = new LinkedHashMap<>();
    private final List<ResourceLocation> fluidExtraLayers = new ArrayList<>();
    private int color = 0xFFFFFF;
    private String modelSet = "metallic";
    private FluidSpec fluidSpec;
    private BlockSpec fluidBlockSpec;
    private FluidBlockFactory fluidBlockFactory = LiquidBlock::new;
    private String stillTexture;
    private String flowingTexture;

    private Material material;
    private boolean registered;

    MaterialBuilder(MaterialRegistry registry, String id) {
        this.registry = registry;
        this.id = id;
    }

    public MaterialBuilder ingot() {
        return own(Form.INGOT);
    }

    public MaterialBuilder plate() {
        return own(Form.PLATE);
    }

    public MaterialBuilder dust() {
        return own(Form.DUST);
    }

    public MaterialBuilder gem() {
        return own(Form.GEM);
    }

    public MaterialBuilder gem(RegistryObject<? extends Item> item) {
        return addForm(new MaterialForm(
                Form.GEM, new MaterialForm.Origin.Own(item, Form.GEM.tag(id)), Form.GEM.defaultAmountMb()));
    }

    public MaterialBuilder storageBlock(RegistryObject<? extends Item> item) {
        return storageBlock(new MaterialForm.Origin.Own(item, Form.BLOCK.tag(id)));
    }

    public MaterialBuilder storageBlock(String itemId) {
        return storageBlock(new MaterialForm.Origin.ExternalItem(ResourceLocation.parse(itemId)));
    }

    public MaterialBuilder storageBlockTag(String tagId) {
        return storageBlockTag(tagId, false);
    }

    public MaterialBuilder optionalStorageBlockTag(String tagId) {
        return storageBlockTag(tagId, true);
    }

    private MaterialBuilder storageBlockTag(String tagId, boolean optional) {
        return storageBlock(new MaterialForm.Origin.ExternalTag(
                TagKey.create(Registries.ITEM, ResourceLocation.parse(tagId)), optional));
    }

    // 宝石 4 件、锭 9 件一块，流体量随基础形态自动推导
    private MaterialBuilder storageBlock(MaterialForm.Origin origin) {
        MaterialForm unit = forms.get(Form.GEM);
        int itemsPerBlock = 4;
        if (unit == null) {
            unit = forms.get(Form.INGOT);
            itemsPerBlock = 9;
        }
        if (unit == null) {
            throw new IllegalStateException("Storage block requires a gem or ingot form: " + id);
        }
        return addForm(new MaterialForm(Form.BLOCK, origin, itemsPerBlock * unit.amountMb()));
    }

    public MaterialBuilder item(Form form, String itemId) {
        return item(form, itemId, form.defaultAmountMb());
    }

    public MaterialBuilder item(Form form, String itemId, int amountMb) {
        return addForm(
                new MaterialForm(form, new MaterialForm.Origin.ExternalItem(ResourceLocation.parse(itemId)), amountMb));
    }

    public MaterialBuilder tag(Form form, String tagId) {
        return tag(form, tagId, form.defaultAmountMb());
    }

    public MaterialBuilder tag(Form form, String tagId, int amountMb) {
        return addForm(new MaterialForm(
                form,
                new MaterialForm.Origin.ExternalTag(
                        TagKey.create(Registries.ITEM, ResourceLocation.parse(tagId)), false),
                amountMb));
    }

    public MaterialBuilder optionalTag(Form form, String tagId) {
        return optionalTag(form, tagId, form.defaultAmountMb());
    }

    public MaterialBuilder optionalTag(Form form, String tagId, int amountMb) {
        return addForm(new MaterialForm(
                form,
                new MaterialForm.Origin.ExternalTag(
                        TagKey.create(Registries.ITEM, ResourceLocation.parse(tagId)), true),
                amountMb));
    }

    public MaterialBuilder color(int rgb) {
        color = rgb & 0xFFFFFF;
        return this;
    }

    public MaterialBuilder modelSet(String modelSet) {
        this.modelSet = modelSet;
        return this;
    }

    public MaterialBuilder modelSet(Form form, String modelSet) {
        ensureNotRegistered();
        formModelSets.put(form, modelSet);
        return this;
    }

    public MaterialBuilder extraLayer(Form form, String... textures) {
        ensureNotRegistered();
        List<ResourceLocation> layers = extraLayers.computeIfAbsent(form, key -> new ArrayList<>());
        for (String texture : textures) {
            layers.add(ResourceLocation.parse(texture));
        }
        return this;
    }

    public MaterialBuilder fluidExtraLayer(String... textures) {
        ensureNotRegistered();
        for (String texture : textures) {
            fluidExtraLayers.add(ResourceLocation.parse(texture));
        }
        return this;
    }

    public MaterialBuilder fluid(FluidSpec fluidSpec) {
        this.fluidSpec = fluidSpec;
        return this;
    }

    public MaterialBuilder fluidTextures(String still, String flowing) {
        this.stillTexture = still;
        this.flowingTexture = flowing;
        return this;
    }

    public MaterialBuilder fluidBlock(BlockSpec blockSpec) {
        this.fluidBlockSpec = blockSpec;
        return this;
    }

    public MaterialBuilder fluidBlock(BlockSpec blockSpec, FluidBlockFactory blockFactory) {
        this.fluidBlockSpec = blockSpec;
        this.fluidBlockFactory = blockFactory;
        return this;
    }

    public Material register() {
        ensureNotRegistered();
        registered = true;
        if (forms.isEmpty() && fluidSpec == null) {
            throw new IllegalStateException("Material must declare at least one form or fluid: " + id);
        }
        if (fluidBlockSpec != null && fluidSpec == null) {
            throw new IllegalStateException("Fluid block requires a fluid: " + id);
        }
        if (!fluidExtraLayers.isEmpty() && fluidSpec == null) {
            throw new IllegalStateException("Fluid extra layers require a fluid: " + id);
        }

        FluidTextures fluidTextures = null;
        if (fluidSpec != null) {
            String defaultTexture = TEXTURE_ROOT + modelSet + "/liquid";
            fluidTextures = new FluidTextures(
                    fluidSpec.id(),
                    stillTexture != null ? stillTexture : defaultTexture,
                    flowingTexture != null ? flowingTexture : defaultTexture,
                    fluidExtraLayers);
        }
        material = new Material(id, forms, color, modelSet, extraLayers, formModelSets, fluidTextures);
        if (fluidTextures != null) {
            FluidTextures textures = fluidTextures;
            int tint = textures.layered() || stillTexture != null ? SimpleFluidType.NO_TINT : material.argb(0);
            String fluidId = fluidSpec.id();
            Supplier<FluidType> typeFactory = () -> SimpleFluidType.of(
                    SimpleFluidType.fluidProperties(
                            fluidSpec.lavaLike(),
                            fluidSpec.lightLevel(),
                            fluidSpec.density(),
                            fluidSpec.viscosity(),
                            fluidSpec.temperature()),
                    textures.still(),
                    textures.flowing(),
                    tint);
            FluidBuilder fluidBuilder =
                    registry.fluids().define(fluidId).type(typeFactory).flow(fluidSpec.flow());
            if (fluidBlockSpec != null) {
                fluidBuilder.block(fluidBlockSpec.mapColor(), fluidBlockSpec.lightLevel(), fluidBlockFactory);
            }
            FluidSet fluidSet = fluidBuilder.register();
            material.attachFluid(fluidSet);
        }
        return registry.add(material);
    }

    private MaterialBuilder own(Form form) {
        ensureNotRegistered();
        RegistryObject<Item> item = registry.items()
                .register(form.itemId(id), () -> new MaterialItem(new Item.Properties(), requireMaterial()));
        return addForm(new MaterialForm(form, new MaterialForm.Origin.Own(item, form.tag(id)), form.defaultAmountMb()));
    }

    private MaterialBuilder addForm(MaterialForm form) {
        ensureNotRegistered();
        if (forms.putIfAbsent(form.form(), form) != null) {
            throw new IllegalArgumentException(
                    "Duplicate material form %s for %s".formatted(form.form().suffix(), id));
        }
        return this;
    }

    private Material requireMaterial() {
        if (material == null) {
            throw new IllegalStateException("Material was not registered: " + id);
        }
        return material;
    }

    private void ensureNotRegistered() {
        if (registered) {
            throw new IllegalStateException("Material builder already registered: " + id);
        }
    }
}
