package com.murthinext.ae2pr.api.material;

import com.murthinext.ae2pr.api.def.FluidSet;
import com.murthinext.ae2pr.api.util.ColorUtils;
import com.murthinext.ae2pr.api.util.FormulaUtils;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

/**
 * 材质数据：描述“这个材质存在哪些形态”以及运行时着色。
 * 物品与流体的注册由 {@link MaterialBuilder} 在 {@link MaterialRegistry} 中完成。
 */
public final class Material {

    private final String id;
    private final Map<Form, MaterialForm> forms;
    private final Map<Form, List<ResourceLocation>> extraLayers;
    private final Map<Form, String> formModelSets;
    private final int color;
    private final String modelSet;

    @Nullable
    private final FluidTextures fluidTextures;

    @Nullable
    private final Element element;

    private final Composition declaredComposition;

    @Nullable
    private final String formulaOverride;

    @Nullable
    private volatile MaterialDataHook.ExternalData externalData;

    private FluidSet fluidSet;

    Material(
            String id,
            Map<Form, MaterialForm> forms,
            int color,
            String modelSet,
            Map<Form, List<ResourceLocation>> extraLayers,
            Map<Form, String> formModelSets,
            @Nullable FluidTextures fluidTextures,
            @Nullable Element element,
            Composition declaredComposition,
            @Nullable String formulaOverride) {
        this.id = id;
        this.forms = Collections.unmodifiableMap(new LinkedHashMap<>(forms));
        this.color = color;
        this.modelSet = modelSet;
        this.extraLayers = copyLayers(extraLayers);
        this.formModelSets = Collections.unmodifiableMap(new LinkedHashMap<>(formModelSets));
        this.fluidTextures = fluidTextures;
        this.element = element;
        this.declaredComposition = declaredComposition;
        this.formulaOverride = formulaOverride;
    }

    private static Map<Form, List<ResourceLocation>> copyLayers(Map<Form, List<ResourceLocation>> source) {
        Map<Form, List<ResourceLocation>> copy = new LinkedHashMap<>();
        source.forEach((form, layers) -> copy.put(form, List.copyOf(layers)));
        return Collections.unmodifiableMap(copy);
    }

    public String id() {
        return id;
    }

    public Collection<MaterialForm> forms() {
        return forms.values();
    }

    public Optional<MaterialForm> form(Form form) {
        return Optional.ofNullable(forms.get(form));
    }

    public boolean has(Form form) {
        return forms.containsKey(form);
    }

    public boolean owns(Form form) {
        return form(form).map(MaterialForm::ownsItem).orElse(false);
    }

    public Optional<RegistryObject<? extends Item>> item(Form form) {
        return form(form).flatMap(MaterialForm::ownItem);
    }

    public String modelSet() {
        return modelSet;
    }

    public String modelSet(Form form) {
        return formModelSets.getOrDefault(form, modelSet);
    }

    public List<ResourceLocation> extraLayers(Form form) {
        return extraLayers.getOrDefault(form, List.of());
    }

    public int color() {
        return color;
    }

    public boolean hasFluid() {
        return fluidSet != null;
    }

    public Optional<FluidSet> fluid() {
        return Optional.ofNullable(fluidSet);
    }

    public Optional<FluidTextures> fluidTextures() {
        return Optional.ofNullable(fluidTextures);
    }

    void attachFluid(FluidSet fluidSet) {
        if (this.fluidSet != null) {
            throw new IllegalStateException("Fluid already attached to material " + id);
        }
        this.fluidSet = fluidSet;
    }

    public boolean isElement() {
        return element != null;
    }

    public Optional<Element> element() {
        if (element != null) {
            return Optional.of(element);
        }
        MaterialDataHook.ExternalData data = externalData();
        return data == null ? Optional.empty() : Optional.ofNullable(data.element());
    }

    public Composition composition() {
        if (!declaredComposition.isEmpty()) {
            return declaredComposition;
        }
        MaterialDataHook.ExternalData data = externalData();
        if (data == null) {
            return declaredComposition;
        }
        if (data.composition() != null) {
            return data.composition();
        }
        return data.element() != null ? Composition.ofElement(data.element()) : declaredComposition;
    }

    public boolean hasComposition() {
        return !composition().isEmpty();
    }

    public List<Composition.Component> components() {
        return composition().components();
    }

    public Optional<Map<Element, Long>> elementCounts() {
        Set<Material> visiting = Collections.newSetFromMap(new IdentityHashMap<>());
        visiting.add(this);
        return composition().elementCounts(visiting);
    }

    public String formula() {
        if (formulaOverride != null) {
            return formulaOverride;
        }
        if (!declaredComposition.isEmpty()) {
            return declaredComposition.formula();
        }
        MaterialDataHook.ExternalData data = externalData();
        if (data == null) {
            return "";
        }
        if (data.formula() != null && !data.formula().isEmpty()) {
            return data.formula();
        }
        if (data.composition() != null) {
            return data.composition().formula();
        }
        return data.element() != null ? data.element().symbol() : "";
    }

    public boolean hasFormula() {
        return !formula().isEmpty();
    }

    public String formattedFormula() {
        return FormulaUtils.format(formula());
    }

    boolean isSimpleFormula() {
        if (isElement()) {
            return true;
        }
        List<Composition.Component> parts = composition().components();
        return parts.size() == 1 && parts.get(0) instanceof Composition.Component.ElementPart;
    }

    @Nullable
    private MaterialDataHook.ExternalData externalData() {
        if (hasLocalChemicalData()) {
            return null;
        }
        MaterialDataHook.ExternalData cached = externalData;
        if (cached != null) {
            return cached;
        }
        MaterialDataHook.ExternalData resolved = MaterialDataHook.resolve(id);
        if (resolved != null) {
            externalData = resolved;
        }
        return resolved;
    }

    private boolean hasLocalChemicalData() {
        return element != null || !declaredComposition.isEmpty() || formulaOverride != null;
    }

    /**
     * layer 0：材料主色；layer 1：副色（包边与暗部）；layer 2+：不染色（高光、彩点等预烘焙图层）。
     */
    public int argb(int layer) {
        if (layer >= 2) {
            return -1;
        }
        return 0xFF000000 | (layer == 1 ? secondaryColor() : color);
    }

    // 包边色：与 GTM 的 secondaryColor 同一量级，约为主色的一半并略微提亮
    private int secondaryColor() {
        int sr = (int) (ColorUtils.red(color) * 0.55) + 8;
        int sg = (int) (ColorUtils.green(color) * 0.55) + 9;
        int sb = (int) (ColorUtils.blue(color) * 0.55) + 10;
        return ColorUtils.rgb(sr, sg, sb);
    }
}
