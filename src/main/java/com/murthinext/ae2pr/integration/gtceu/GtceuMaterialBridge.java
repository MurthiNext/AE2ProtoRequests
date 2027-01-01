package com.murthinext.ae2pr.integration.gtceu;

import com.murthinext.ae2pr.api.material.Composition;
import com.murthinext.ae2pr.api.material.Element;
import com.murthinext.ae2pr.api.material.MaterialDataHook;
import com.murthinext.ae2pr.api.util.FormulaUtils;
import com.murthinext.ae2pr.api.util.ReflectionUtils;
import com.murthinext.ae2pr.api.util.ReflectiveBridge;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

/**
 * 从 GregTech Modern 材料注册表按同名路径读取元素、组成与化学式，供本模组未声明化学数据的材料镜像使用。
 */
final class GtceuMaterialBridge {

    private static final String GTCEU_NAMESPACE = "gtceu";
    private static final ReflectiveBridge<Handles> BRIDGE = new ReflectiveBridge<>(GtceuMaterialBridge::createHandles);

    private GtceuMaterialBridge() {}

    @Nullable
    static String displayedFormula(ItemStack stack) {
        if (!GtceuCompat.isLoaded() || stack.isEmpty()) {
            return null;
        }
        Handles handles = BRIDGE.get();
        if (handles == null) {
            return null;
        }
        try {
            Object entry = handles.getMaterialEntry.invoke(null, stack.getItem());
            if (entry != null) {
                String formula = handles.formulaOf(handles.entryMaterial.invoke(entry));
                if (formula != null) {
                    return formula;
                }
            }
            if (stack.getItem() instanceof BucketItem bucket) {
                return handles.formulaOf(handles.getMaterial.invoke(null, bucket.getFluid()));
            }
            return null;
        } catch (Throwable throwable) {
            BRIDGE.failOnce("Failed to inspect GTCEu material tooltip for " + stack.getItem(), throwable);
            return null;
        }
    }

    @Nullable
    static MaterialDataHook.ExternalData resolve(String materialId) {
        if (!GtceuCompat.isLoaded()) {
            return null;
        }
        Handles handles = BRIDGE.get();
        if (handles == null) {
            return null;
        }
        try {
            Object gtMaterial = handles.findMaterial(materialId);
            if (gtMaterial == null) {
                return null;
            }
            return read(handles, gtMaterial);
        } catch (Throwable throwable) {
            BRIDGE.failOnce("Failed to read GTCEu material " + materialId, throwable);
            return null;
        }
    }

    @Nullable
    private static Handles createHandles() {
        try {
            Class<?> registriesClass = ReflectionUtils.findClass("com.gregtechceu.gtceu.api.registry.GTRegistries");
            Class<?> registryClass = ReflectionUtils.findClass(
                    "com.gregtechceu.gtceu.api.data.chemical.material.registry.MaterialRegistry");
            Class<?> materialClass =
                    ReflectionUtils.findClass("com.gregtechceu.gtceu.api.data.chemical.material.Material");
            Class<?> elementClass = ReflectionUtils.findClass("com.gregtechceu.gtceu.api.data.chemical.Element");
            Class<?> stackClass =
                    ReflectionUtils.findClass("com.gregtechceu.gtceu.api.data.chemical.material.stack.MaterialStack");
            Class<?> entryClass =
                    ReflectionUtils.findClass("com.gregtechceu.gtceu.api.data.chemical.material.stack.MaterialEntry");
            Class<?> chemicalHelperClass =
                    ReflectionUtils.findClass("com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper");
            if (registriesClass == null
                    || registryClass == null
                    || materialClass == null
                    || elementClass == null
                    || stackClass == null
                    || entryClass == null
                    || chemicalHelperClass == null) {
                BRIDGE.failOnce("GTCEu material classes were not found; material integration disabled", null);
                return null;
            }

            Field materialsField = ReflectionUtils.findField(registriesClass, "MATERIALS");
            Method registryGet = ReflectionUtils.findMethod(registryClass, "get", String.class);
            Method getFormula = ReflectionUtils.findMethod(materialClass, "getChemicalFormula");
            Method getElement = ReflectionUtils.findMethod(materialClass, "getElement");
            Method getComponents = ReflectionUtils.findMethod(materialClass, "getMaterialComponents");
            Field elementSymbol = ReflectionUtils.findField(elementClass, "symbol");
            Field elementName = ReflectionUtils.findField(elementClass, "name");
            Field elementProtons = ReflectionUtils.findField(elementClass, "protons");
            Field elementNeutrons = ReflectionUtils.findField(elementClass, "neutrons");
            Method stackMaterial = ReflectionUtils.findMethod(stackClass, "material");
            Method stackAmount = ReflectionUtils.findMethod(stackClass, "amount");
            Method entryMaterial = ReflectionUtils.findMethod(entryClass, "material");
            Method getMaterialEntry =
                    ReflectionUtils.findMethod(chemicalHelperClass, "getMaterialEntry", ItemLike.class);
            Method getMaterial = ReflectionUtils.findMethod(chemicalHelperClass, "getMaterial", Fluid.class);
            if (materialsField == null
                    || registryGet == null
                    || getFormula == null
                    || getElement == null
                    || getComponents == null
                    || elementSymbol == null
                    || elementName == null
                    || elementProtons == null
                    || elementNeutrons == null
                    || stackMaterial == null
                    || stackAmount == null
                    || entryMaterial == null
                    || getMaterialEntry == null
                    || getMaterial == null) {
                BRIDGE.failOnce("GTCEu material members were not found; material integration disabled", null);
                return null;
            }

            Object registry = materialsField.get(null);
            if (registry == null) {
                BRIDGE.failOnce("GTCEu material registry was null; material integration disabled", null);
                return null;
            }
            return new Handles(
                    registry,
                    registryGet,
                    getFormula,
                    getElement,
                    getComponents,
                    elementSymbol,
                    elementName,
                    elementProtons,
                    elementNeutrons,
                    stackMaterial,
                    stackAmount,
                    entryMaterial,
                    getMaterialEntry,
                    getMaterial);
        } catch (Throwable throwable) {
            BRIDGE.failOnce("Failed to initialize GTCEu material integration", throwable);
            return null;
        }
    }

    @Nullable
    private static MaterialDataHook.ExternalData read(Handles handles, Object gtMaterial) throws Exception {
        Element element = readElement(handles, handles.getElement.invoke(gtMaterial));
        String formula = normalizeFormula((String) handles.getFormula.invoke(gtMaterial));
        Composition composition =
                element != null ? Composition.ofElement(element) : readComposition(handles, gtMaterial);
        if (element == null && formula == null && composition == null) {
            return null;
        }
        return new MaterialDataHook.ExternalData(element, composition, formula);
    }

    @Nullable
    private static Composition readComposition(Handles handles, Object root) throws Exception {
        Map<Element, Long> counts = new LinkedHashMap<>();
        Set<Object> visiting = Collections.newSetFromMap(new IdentityHashMap<>());
        if (!collectElements(handles, root, 1L, counts, visiting) || counts.isEmpty()) {
            return null;
        }
        return Composition.ofElements(counts);
    }

    private static boolean collectElements(
            Handles handles, Object gtMaterial, long multiplier, Map<Element, Long> counts, Set<Object> visiting)
            throws Exception {
        if (gtMaterial == null || multiplier < 1 || !visiting.add(gtMaterial)) {
            return false;
        }
        try {
            Element element = readElement(handles, handles.getElement.invoke(gtMaterial));
            if (element != null) {
                return merge(counts, element, multiplier);
            }
            Object rawComponents = handles.getComponents.invoke(gtMaterial);
            if (!(rawComponents instanceof List<?> stacks) || stacks.isEmpty()) {
                return false;
            }
            for (Object stack : stacks) {
                if (stack == null) {
                    return false;
                }
                Object child = handles.stackMaterial.invoke(stack);
                long amount = ((Number) handles.stackAmount.invoke(stack)).longValue();
                if (child == null || amount < 1) {
                    return false;
                }
                long scaled;
                try {
                    scaled = Math.multiplyExact(multiplier, amount);
                } catch (ArithmeticException exception) {
                    return false;
                }
                if (!collectElements(handles, child, scaled, counts, visiting)) {
                    return false;
                }
            }
            return true;
        } finally {
            visiting.remove(gtMaterial);
        }
    }

    @Nullable
    private static Element readElement(Handles handles, @Nullable Object gtElement) throws Exception {
        if (gtElement == null) {
            return null;
        }
        String symbol = (String) handles.elementSymbol.get(gtElement);
        if (symbol == null || symbol.isBlank()) {
            return null;
        }
        String name = (String) handles.elementName.get(gtElement);
        int protons = toNonNegativeInt(handles.elementProtons.get(gtElement));
        int neutrons = toNonNegativeInt(handles.elementNeutrons.get(gtElement));
        return new Element(symbol, name == null ? symbol : name, protons, neutrons);
    }

    private static int toNonNegativeInt(@Nullable Object value) {
        if (!(value instanceof Number number)) {
            return 0;
        }
        long raw = number.longValue();
        return (int) Math.max(0L, Math.min(Integer.MAX_VALUE, raw));
    }

    @Nullable
    private static String normalizeFormula(@Nullable String formula) {
        if (formula == null) {
            return null;
        }
        String plain = FormulaUtils.plain(formula).trim();
        return plain.isEmpty() ? null : plain;
    }

    private static boolean merge(Map<Element, Long> counts, Element element, long amount) {
        Long existing = counts.get(element);
        if (existing == null) {
            counts.put(element, amount);
            return true;
        }
        try {
            counts.put(element, Math.addExact(existing, amount));
            return true;
        } catch (ArithmeticException exception) {
            return false;
        }
    }

    private record Handles(
            Object registry,
            Method registryGet,
            Method getFormula,
            Method getElement,
            Method getComponents,
            Field elementSymbol,
            Field elementName,
            Field elementProtons,
            Field elementNeutrons,
            Method stackMaterial,
            Method stackAmount,
            Method entryMaterial,
            Method getMaterialEntry,
            Method getMaterial) {

        @Nullable
        Object findMaterial(String materialId) throws Exception {
            String key = materialId.indexOf(':') >= 0 ? materialId : GTCEU_NAMESPACE + ":" + materialId;
            return registryGet.invoke(registry, key);
        }

        @Nullable
        String formulaOf(@Nullable Object material) throws Exception {
            if (material == null) {
                return null;
            }
            String formula = (String) getFormula.invoke(material);
            return formula == null || formula.isEmpty() ? null : formula;
        }
    }
}
