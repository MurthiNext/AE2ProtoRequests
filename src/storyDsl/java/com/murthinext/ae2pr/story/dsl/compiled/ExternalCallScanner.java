package com.murthinext.ae2pr.story.dsl.compiled;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

public final class ExternalCallScanner {

    public static final int MAX_ARGS = 16;

    public record ExternalCall(String name, List<Object> args) {

        public ExternalCall {
            args = List.copyOf(args);
        }
    }

    public record ScanResult(Map<String, Integer> arities, List<ExternalCall> staticCalls) {}

    private ExternalCallScanner() {}

    public static ScanResult scan(String compiledInkJson) {
        return scan(JsonParser.parseString(compiledInkJson));
    }

    public static ScanResult scan(JsonElement root) {
        Map<String, Integer> arities = new TreeMap<>();
        Set<ExternalCall> staticCalls = new LinkedHashSet<>();
        walk(root, arities, staticCalls);
        return new ScanResult(Collections.unmodifiableMap(arities), List.copyOf(staticCalls));
    }

    private static void walk(JsonElement node, Map<String, Integer> arities, Set<ExternalCall> staticCalls) {
        if (node == null || node.isJsonNull() || node.isJsonPrimitive()) {
            return;
        }
        if (node.isJsonArray()) {
            JsonArray array = node.getAsJsonArray();
            for (int i = 0; i < array.size(); i++) {
                JsonElement child = array.get(i);
                if (child.isJsonObject()) {
                    JsonObject object = child.getAsJsonObject();
                    if (object.has("x()") && object.get("x()").isJsonPrimitive()) {
                        String name = object.get("x()").getAsString();
                        int arity = object.has("exArgs") && object.get("exArgs").isJsonPrimitive()
                                ? object.get("exArgs").getAsInt()
                                : 0;
                        recordArity(arities, name, arity);
                        List<Object> literalArgs = extractStaticArgs(array, i, arity);
                        if (literalArgs != null) {
                            staticCalls.add(new ExternalCall(name, literalArgs));
                        }
                    }
                }
                walk(child, arities, staticCalls);
            }
            return;
        }
        if (node.isJsonObject()) {
            JsonObject object = node.getAsJsonObject();
            for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
                walk(entry.getValue(), arities, staticCalls);
            }
        }
    }

    private static void recordArity(Map<String, Integer> arities, String name, int arity) {
        Integer existing = arities.putIfAbsent(name, arity);
        if (existing != null && existing != arity) {
            throw new IllegalArgumentException(
                    "Inconsistent argument count for external function '" + name + "': " + existing + " vs " + arity);
        }
    }

    private static List<Object> extractStaticArgs(JsonArray array, int callIndex, int arity) {
        if (arity == 0) {
            return List.of();
        }
        if (arity < 0 || arity > MAX_ARGS) {
            return null;
        }
        List<Object> reversed = new ArrayList<>(arity);
        int cursor = callIndex - 1;
        for (int arg = 0; arg < arity; arg++) {
            if (cursor < 0) {
                return null;
            }
            JsonElement element = array.get(cursor);
            if (!element.isJsonPrimitive()) {
                return null;
            }
            JsonPrimitive primitive = element.getAsJsonPrimitive();
            if (primitive.isBoolean() || primitive.isNumber()) {
                reversed.add(DslValues.fromPrimitive(primitive));
                cursor--;
            } else if (primitive.isString() && "/str".equals(primitive.getAsString())) {
                StringBuilder text = new StringBuilder();
                List<String> parts = new ArrayList<>();
                cursor--;
                boolean matchedStart = false;
                while (cursor >= 0) {
                    JsonElement token = array.get(cursor);
                    if (!token.isJsonPrimitive() || !token.getAsJsonPrimitive().isString()) {
                        return null;
                    }
                    String raw = token.getAsString();
                    if ("str".equals(raw)) {
                        matchedStart = true;
                        cursor--;
                        break;
                    }
                    if (!raw.startsWith("^")) {
                        return null;
                    }
                    parts.add(raw.substring(1));
                    cursor--;
                }
                if (!matchedStart) {
                    return null;
                }
                for (int j = parts.size() - 1; j >= 0; j--) {
                    text.append(parts.get(j));
                }
                reversed.add(DslValues.normalize(text.toString()));
            } else {
                return null;
            }
        }
        Collections.reverse(reversed);
        return reversed;
    }
}
