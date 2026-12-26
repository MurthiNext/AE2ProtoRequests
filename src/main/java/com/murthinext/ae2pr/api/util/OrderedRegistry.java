package com.murthinext.ae2pr.api.util;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.jetbrains.annotations.Nullable;

// 按声明顺序保存并按唯一 id 索引的注册表容器
public final class OrderedRegistry<T> {

    private final String label;
    private final Function<T, String> idExtractor;
    private final List<T> all = new ArrayList<>();
    private final Map<String, T> byId = new LinkedHashMap<>();

    public OrderedRegistry(String label, Function<T, String> idExtractor) {
        this.label = label;
        this.idExtractor = idExtractor;
    }

    public List<T> all() {
        return List.copyOf(all);
    }

    @Nullable
    public T byId(String id) {
        return byId.get(id);
    }

    public T add(T value) {
        String id = idExtractor.apply(value);
        if (byId.putIfAbsent(id, value) != null) {
            throw new IllegalStateException("Duplicate " + label + " id: " + id);
        }
        all.add(value);
        return value;
    }
}
