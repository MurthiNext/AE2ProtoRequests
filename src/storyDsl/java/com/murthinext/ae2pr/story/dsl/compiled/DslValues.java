package com.murthinext.ae2pr.story.dsl.compiled;

import com.google.gson.JsonPrimitive;

final class DslValues {

    private static final int MAX_STRING_LENGTH = 4096;

    private DslValues() {}

    static Object normalize(Object raw) {
        if (raw == null) {
            return null;
        }
        if (raw instanceof Boolean || raw instanceof Integer) {
            return raw;
        }
        if (raw instanceof Byte || raw instanceof Short) {
            return ((Number) raw).intValue();
        }
        if (raw instanceof Long number) {
            if (number >= Integer.MIN_VALUE && number <= Integer.MAX_VALUE) {
                return number.intValue();
            }
            return number.floatValue();
        }
        if (raw instanceof Float number) {
            return Float.isFinite(number) ? number : 0.0F;
        }
        if (raw instanceof Double number) {
            return Double.isFinite(number) ? number.floatValue() : 0.0F;
        }
        if (raw instanceof Number number) {
            double value = number.doubleValue();
            return Double.isFinite(value) ? (float) value : 0.0F;
        }
        if (raw instanceof CharSequence text) {
            String value = text.toString();
            return value.length() <= MAX_STRING_LENGTH ? value : value.substring(0, MAX_STRING_LENGTH);
        }
        throw new IllegalArgumentException(
                "Unsupported Ink runtime value type: " + raw.getClass().getName());
    }

    static Object fromPrimitive(JsonPrimitive primitive) {
        if (primitive == null) {
            return null;
        }
        if (primitive.isBoolean()) {
            return primitive.getAsBoolean();
        }
        if (primitive.isNumber()) {
            String text = primitive.getAsString();
            if (text.contains(".") || text.contains("e") || text.contains("E")) {
                return normalize(primitive.getAsFloat());
            }
            return normalize(primitive.getAsLong());
        }
        return normalize(primitive.getAsString());
    }
}
