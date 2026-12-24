package com.murthinext.ae2pr.item.proto_terminal.story.runtime;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class StoryArgs {

    public static final StoryArgs EMPTY = new StoryArgs(List.of());

    private final List<Object> values;

    private StoryArgs(List<Object> values) {
        this.values = values;
    }

    public static StoryArgs of(Object... rawArgs) {
        if (rawArgs == null || rawArgs.length == 0) {
            return EMPTY;
        }
        List<Object> normalized = new ArrayList<>(rawArgs.length);
        for (Object raw : rawArgs) {
            normalized.add(StoryValue.normalize(raw));
        }
        return new StoryArgs(Collections.unmodifiableList(normalized));
    }

    public static StoryArgs ofList(List<Object> rawArgs) {
        if (rawArgs == null || rawArgs.isEmpty()) {
            return EMPTY;
        }
        List<Object> normalized = new ArrayList<>(rawArgs.size());
        for (Object raw : rawArgs) {
            normalized.add(StoryValue.normalize(raw));
        }
        return new StoryArgs(Collections.unmodifiableList(normalized));
    }

    public int size() {
        return values.size();
    }

    public List<Object> asList() {
        return values;
    }

    public Object raw(int index) {
        if (index < 0 || index >= values.size()) {
            throw new IllegalArgumentException("Missing argument at index " + index);
        }
        return values.get(index);
    }

    public String stringAt(int index) {
        Object value = raw(index);
        if (value == null) {
            return "";
        }
        return String.valueOf(value);
    }

    public int intAt(int index) {
        Object value = raw(index);
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof Boolean bool) {
            return bool ? 1 : 0;
        }
        if (value instanceof String text) {
            return Integer.parseInt(text.strip());
        }
        throw new IllegalArgumentException("Expected integer argument at index " + index);
    }

    public float floatAt(int index) {
        Object value = raw(index);
        if (value instanceof Number number) {
            return number.floatValue();
        }
        if (value instanceof Boolean bool) {
            return bool ? 1.0F : 0.0F;
        }
        if (value instanceof String text) {
            return Float.parseFloat(text.strip());
        }
        throw new IllegalArgumentException("Expected float argument at index " + index);
    }

    public double doubleAt(int index) {
        Object value = raw(index);
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        if (value instanceof Boolean bool) {
            return bool ? 1.0 : 0.0;
        }
        if (value instanceof String text) {
            return Double.parseDouble(text.strip());
        }
        throw new IllegalArgumentException("Expected numeric argument at index " + index);
    }

    public boolean boolAt(int index) {
        Object value = raw(index);
        if (value instanceof Boolean bool) {
            return bool;
        }
        if (value instanceof Number number) {
            return number.doubleValue() != 0.0;
        }
        if (value instanceof String text) {
            return Boolean.parseBoolean(text.strip());
        }
        return false;
    }
}
