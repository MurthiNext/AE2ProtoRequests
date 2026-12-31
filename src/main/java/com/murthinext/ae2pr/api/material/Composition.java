package com.murthinext.ae2pr.api.material;

import com.murthinext.ae2pr.api.util.FormulaUtils;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * 材料组成：按声明顺序保存元素或子材料组分。
 * 组成不可变；空组成表示“未知成分”，而不是空物质。
 */
public final class Composition {

    public sealed interface Component permits Component.ElementPart, Component.MaterialPart {

        long amount();

        record ElementPart(Element element, long amount) implements Component {
            public ElementPart {
                Objects.requireNonNull(element, "element");
                requirePositive(amount);
            }
        }

        record MaterialPart(Material material, long amount) implements Component {
            public MaterialPart {
                Objects.requireNonNull(material, "material");
                requirePositive(amount);
            }
        }

        private static void requirePositive(long amount) {
            if (amount < 1) {
                throw new IllegalArgumentException("Component amount must be positive");
            }
        }
    }

    private static final Composition EMPTY = new Composition(List.of());

    private final List<Component> components;

    private Composition(List<Component> components) {
        this.components = components;
    }

    public static Composition empty() {
        return EMPTY;
    }

    public static Composition of(Component... components) {
        return of(List.of(components));
    }

    public static Composition of(List<Component> components) {
        Objects.requireNonNull(components, "components");
        if (components.isEmpty()) {
            return EMPTY;
        }
        return new Composition(List.copyOf(components));
    }

    public static Composition ofElement(Element element) {
        return of(new Component.ElementPart(element, 1));
    }

    public static Composition ofElements(Map<Element, Long> counts) {
        Objects.requireNonNull(counts, "counts");
        List<Component> components = new ArrayList<>(counts.size());
        counts.forEach((element, amount) -> components.add(new Component.ElementPart(element, amount)));
        return of(components);
    }

    public List<Component> components() {
        return components;
    }

    public boolean isEmpty() {
        return components.isEmpty();
    }

    /**
     * 纯文本化学式（ASCII 数字），如 {@code ZrSiO4}。
     */
    public String formula() {
        if (components.isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        for (Component component : components) {
            if (component instanceof Component.ElementPart part) {
                builder.append(part.element().symbol());
                appendAmount(builder, part.amount());
            } else if (component instanceof Component.MaterialPart part) {
                appendMaterial(builder, part);
            }
        }
        return builder.toString();
    }

    public String formattedFormula() {
        return FormulaUtils.format(formula());
    }

    /**
     * 递归展开为元素计量比；任一子材料成分未知时返回空。
     */
    public Optional<Map<Element, Long>> elementCounts() {
        return elementCounts(Collections.newSetFromMap(new IdentityHashMap<>()));
    }

    Optional<Map<Element, Long>> elementCounts(Set<Material> visiting) {
        if (components.isEmpty()) {
            return Optional.empty();
        }
        Map<Element, Long> counts = new LinkedHashMap<>();
        if (!flatten(1L, visiting, counts)) {
            return Optional.empty();
        }
        return Optional.of(Collections.unmodifiableMap(counts));
    }

    private boolean flatten(long multiplier, Set<Material> visiting, Map<Element, Long> counts) {
        for (Component component : components) {
            if (component instanceof Component.ElementPart part) {
                long amount = safeMultiply(multiplier, part.amount());
                if (amount < 1 || !merge(counts, part.element(), amount)) {
                    return false;
                }
            } else if (component instanceof Component.MaterialPart part) {
                long amount = safeMultiply(multiplier, part.amount());
                if (amount < 1 || !flattenMaterial(part.material(), amount, visiting, counts)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean flattenMaterial(
            Material material, long multiplier, Set<Material> visiting, Map<Element, Long> counts) {
        if (!visiting.add(material)) {
            return false;
        }
        try {
            Optional<Element> element = material.element();
            if (element.isPresent()) {
                return merge(counts, element.get(), multiplier);
            }
            Composition composition = material.composition();
            if (composition.isEmpty()) {
                return false;
            }
            return composition.flatten(multiplier, visiting, counts);
        } finally {
            visiting.remove(material);
        }
    }

    private static void appendMaterial(StringBuilder builder, Component.MaterialPart part) {
        Material child = part.material();
        String childFormula = child.formula();
        if (childFormula.isEmpty()) {
            builder.append('?');
            appendAmount(builder, part.amount());
            return;
        }
        if (part.amount() > 1 && !child.isSimpleFormula()) {
            builder.append('(').append(childFormula).append(')');
        } else {
            builder.append(childFormula);
        }
        appendAmount(builder, part.amount());
    }

    private static void appendAmount(StringBuilder builder, long amount) {
        if (amount > 1) {
            builder.append(amount);
        }
    }

    private static long safeMultiply(long left, long right) {
        try {
            return Math.multiplyExact(left, right);
        } catch (ArithmeticException exception) {
            return -1L;
        }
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
}
