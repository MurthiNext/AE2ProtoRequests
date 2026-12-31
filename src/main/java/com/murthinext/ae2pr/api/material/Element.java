package com.murthinext.ae2pr.api.material;

import java.util.Objects;

/**
 * 化学元素：材料组成与化学式的最小单位。
 * 虚构元素可用 {@link #unknown(String, String)} 将质子数与中子数置零。
 */
public record Element(String symbol, String name, int protons, int neutrons) {

    public Element {
        Objects.requireNonNull(symbol, "symbol");
        Objects.requireNonNull(name, "name");
        if (symbol.isBlank()) {
            throw new IllegalArgumentException("Element symbol must not be blank");
        }
        if (protons < 0 || neutrons < 0) {
            throw new IllegalArgumentException("Element nucleon counts must not be negative");
        }
        if (name.isBlank()) {
            name = symbol;
        }
    }

    public static Element unknown(String symbol, String name) {
        return new Element(symbol, name, 0, 0);
    }

    public int massNumber() {
        return protons + neutrons;
    }

    public boolean hasAtomicStructure() {
        return protons > 0 || neutrons > 0;
    }

    // 元素以符号作为唯一身份，便于跨来源（本地常量与外部模组）合并同一种元素
    @Override
    public boolean equals(Object object) {
        return this == object || object instanceof Element other && symbol.equals(other.symbol);
    }

    @Override
    public int hashCode() {
        return symbol.hashCode();
    }
}
