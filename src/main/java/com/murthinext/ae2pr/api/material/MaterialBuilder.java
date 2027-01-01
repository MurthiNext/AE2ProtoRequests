package com.murthinext.ae2pr.api.material;

import com.murthinext.ae2pr.api.def.FluidBlockFactory;
import com.murthinext.ae2pr.api.def.FluidBuilder;
import com.murthinext.ae2pr.api.def.FluidSet;
import com.murthinext.ae2pr.api.util.ColorUtils;
import com.murthinext.ae2pr.api.util.FormulaUtils;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

/**
 * 材料构建器：所有标准形态在 {@link #register()} 统一注册物品与流体，避免链式中间步骤产生注册副作用。
 */
public final class MaterialBuilder {

    private static final String TEXTURE_ROOT = "block/material_sets/";

    private sealed interface PendingForm
            permits PendingForm.OwnGenerated, PendingForm.Direct, PendingForm.StorageBlock {

        record OwnGenerated() implements PendingForm {}

        record Direct(MaterialForm form) implements PendingForm {}

        record StorageBlock(MaterialForm.Origin origin) implements PendingForm {}
    }

    private final MaterialRegistry registry;
    private final String id;
    private final Map<Form, PendingForm> pendingForms = new LinkedHashMap<>();
    private final Map<Form, List<ResourceLocation>> extraLayers = new LinkedHashMap<>();
    private final Map<Form, String> formModelSets = new LinkedHashMap<>();
    private final List<ResourceLocation> fluidExtraLayers = new ArrayList<>();
    private final List<Composition.Component> components = new ArrayList<>();
    private int color = 0xFFFFFF;
    private String modelSet = "metallic";

    @Nullable
    private Element element;

    @Nullable
    private String formula;

    @Nullable
    private FluidSpec fluidSpec;

    @Nullable
    private MapColor fluidBlockColor;

    private int fluidBlockLight;
    private FluidBlockFactory fluidBlockFactory = LiquidBlock::new;

    @Nullable
    private String stillTexture;

    @Nullable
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

    public MaterialBuilder ingot(RegistryObject<? extends Item> item) {
        return addForm(new MaterialForm(
                Form.INGOT, new MaterialForm.Origin.Own(item, Form.INGOT.tag(id)), Form.INGOT.defaultAmountMb()));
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

    private MaterialBuilder storageBlock(MaterialForm.Origin origin) {
        return addPending(Form.BLOCK, new PendingForm.StorageBlock(origin));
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
        ensureNotRegistered();
        color = ColorUtils.stripAlpha(rgb);
        return this;
    }

    public MaterialBuilder modelSet(String modelSet) {
        ensureNotRegistered();
        this.modelSet = Objects.requireNonNull(modelSet, "modelSet");
        return this;
    }

    public MaterialBuilder modelSet(Form form, String modelSet) {
        ensureNotRegistered();
        formModelSets.put(form, Objects.requireNonNull(modelSet, "modelSet"));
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

    public MaterialBuilder element(Element element) {
        ensureNotRegistered();
        Objects.requireNonNull(element, "element");
        if (this.element != null) {
            throw new IllegalStateException("Duplicate element declaration for " + id);
        }
        if (!components.isEmpty()) {
            throw new IllegalStateException("Cannot declare element and components together: " + id);
        }
        this.element = element;
        return this;
    }

    public MaterialBuilder component(Element element, long amount) {
        ensureNotRegistered();
        if (this.element != null) {
            throw new IllegalStateException("Cannot declare components on elemental material: " + id);
        }
        components.add(new Composition.Component.ElementPart(element, amount));
        return this;
    }

    public MaterialBuilder component(Material material, long amount) {
        ensureNotRegistered();
        if (this.element != null) {
            throw new IllegalStateException("Cannot declare components on elemental material: " + id);
        }
        components.add(new Composition.Component.MaterialPart(material, amount));
        return this;
    }

    public MaterialBuilder formula(String formula) {
        ensureNotRegistered();
        String plain =
                FormulaUtils.plain(Objects.requireNonNull(formula, "formula")).trim();
        if (plain.isEmpty()) {
            throw new IllegalArgumentException("Material formula must not be blank: " + id);
        }
        this.formula = plain;
        return this;
    }

    public MaterialBuilder fluid(FluidSpec fluidSpec) {
        ensureNotRegistered();
        this.fluidSpec = Objects.requireNonNull(fluidSpec, "fluidSpec");
        return this;
    }

    public MaterialBuilder fluidTextures(String still, String flowing) {
        ensureNotRegistered();
        this.stillTexture = Objects.requireNonNull(still, "still");
        this.flowingTexture = Objects.requireNonNull(flowing, "flowing");
        return this;
    }

    public MaterialBuilder fluidBlock(MapColor mapColor, int lightLevel) {
        return fluidBlock(mapColor, lightLevel, LiquidBlock::new);
    }

    public MaterialBuilder fluidBlock(MapColor mapColor, int lightLevel, FluidBlockFactory blockFactory) {
        ensureNotRegistered();
        this.fluidBlockColor = Objects.requireNonNull(mapColor, "mapColor");
        this.fluidBlockLight = lightLevel;
        this.fluidBlockFactory = Objects.requireNonNull(blockFactory, "blockFactory");
        return this;
    }

    public Material register() {
        ensureNotRegistered();
        registered = true;
        if (pendingForms.isEmpty() && fluidSpec == null) {
            throw new IllegalStateException("Material must declare at least one form or fluid: " + id);
        }
        if (fluidBlockColor != null && fluidSpec == null) {
            throw new IllegalStateException("Fluid block requires a fluid: " + id);
        }
        if (!fluidExtraLayers.isEmpty() && fluidSpec == null) {
            throw new IllegalStateException("Fluid extra layers require a fluid: " + id);
        }

        // 先校验存储块的基础形态（宝石 4 件、锭 9 件一块），不依赖链式声明顺序
        int storageBlockAmountMb = 0;
        if (pendingForms.containsKey(Form.BLOCK)) {
            storageBlockAmountMb = resolveStorageBlockAmountMb();
        }

        Map<Form, MaterialForm> resolvedForms = new LinkedHashMap<>();
        for (Map.Entry<Form, PendingForm> entry : pendingForms.entrySet()) {
            Form form = entry.getKey();
            PendingForm pending = entry.getValue();
            if (pending instanceof PendingForm.Direct direct) {
                resolvedForms.put(form, direct.form());
            } else if (pending instanceof PendingForm.OwnGenerated) {
                RegistryObject<Item> item = registry.items()
                        .register(form.itemId(id), () -> new MaterialItem(new Item.Properties(), requireMaterial()));
                resolvedForms.put(
                        form,
                        new MaterialForm(
                                form, new MaterialForm.Origin.Own(item, form.tag(id)), form.defaultAmountMb()));
            } else if (pending instanceof PendingForm.StorageBlock storageBlock) {
                resolvedForms.put(form, new MaterialForm(Form.BLOCK, storageBlock.origin(), storageBlockAmountMb));
            }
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
        Composition declaredComposition = element != null
                ? Composition.ofElement(element)
                : components.isEmpty() ? Composition.empty() : Composition.of(components);
        material = new Material(
                id,
                resolvedForms,
                color,
                modelSet,
                extraLayers,
                formModelSets,
                fluidTextures,
                element,
                declaredComposition,
                formula);
        if (fluidTextures != null) {
            int tint = fluidTextures.layered() || stillTexture != null ? FluidBuilder.NO_TINT : material.argb(0);
            FluidBuilder fluidBuilder = registry.fluids()
                    .define(fluidSpec.id())
                    .simpleType(
                            fluidSpec.lavaLike(),
                            fluidSpec.lightLevel(),
                            fluidSpec.density(),
                            fluidSpec.viscosity(),
                            fluidSpec.temperature(),
                            fluidTextures.still(),
                            fluidTextures.flowing(),
                            tint)
                    .flow(fluidSpec.flow());
            if (fluidBlockColor != null) {
                fluidBuilder.block(fluidBlockColor, fluidBlockLight, fluidBlockFactory);
            }
            FluidSet fluidSet = fluidBuilder.register();
            material.attachFluid(fluidSet);
        }
        return registry.add(material);
    }

    private int resolveStorageBlockAmountMb() {
        PendingForm unit = pendingForms.get(Form.GEM);
        int itemsPerBlock = 4;
        Form unitForm = Form.GEM;
        if (unit == null) {
            unit = pendingForms.get(Form.INGOT);
            itemsPerBlock = 9;
            unitForm = Form.INGOT;
        }
        if (unit == null) {
            throw new IllegalStateException("Storage block requires a gem or ingot form: " + id);
        }
        int unitAmount =
                unit instanceof PendingForm.Direct direct ? direct.form().amountMb() : unitForm.defaultAmountMb();
        return itemsPerBlock * unitAmount;
    }

    private MaterialBuilder own(Form form) {
        return addPending(form, new PendingForm.OwnGenerated());
    }

    private MaterialBuilder addForm(MaterialForm form) {
        return addPending(form.form(), new PendingForm.Direct(form));
    }

    private MaterialBuilder addPending(Form form, PendingForm pending) {
        ensureNotRegistered();
        if (pendingForms.putIfAbsent(form, pending) != null) {
            throw new IllegalArgumentException("Duplicate material form %s for %s".formatted(form.suffix(), id));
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
