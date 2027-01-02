package com.murthinext.ae2pr.story.dsl.compiled;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.murthinext.ae2pr.story.dsl.StoryTagSyntax;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public final class CompiledInkTagExtractor {

    public record CompiledTag(String text) {

        public String display() {
            return StoryTagSyntax.display(text);
        }
    }

    private CompiledInkTagExtractor() {}

    public static List<CompiledTag> extract(String compiledInkJson) {
        return extract(JsonParser.parseString(compiledInkJson));
    }

    public static List<CompiledTag> extract(JsonElement root) {
        List<CompiledTag> tags = new ArrayList<>();
        collect(root, tags);
        return Collections.unmodifiableList(tags);
    }

    private static void collect(JsonElement node, List<CompiledTag> tags) {
        if (node == null || node.isJsonNull() || node.isJsonPrimitive()) {
            return;
        }
        if (node.isJsonArray()) {
            JsonArray array = node.getAsJsonArray();
            for (int i = 0; i < array.size(); i++) {
                JsonElement child = array.get(i);
                if (isString(child, "#")) {
                    i = collectTagSequence(array, i, tags);
                } else {
                    collect(child, tags);
                }
            }
            return;
        }
        if (node.isJsonObject()) {
            JsonObject object = node.getAsJsonObject();
            for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
                collect(entry.getValue(), tags);
            }
        }
    }

    private static int collectTagSequence(JsonArray array, int startIndex, List<CompiledTag> tags) {
        StringBuilder builder = new StringBuilder();
        boolean inEval = false;
        int cursor = startIndex + 1;
        while (cursor < array.size()) {
            JsonElement token = array.get(cursor);
            if (isString(token, "/#")) {
                break;
            }
            if (token.isJsonPrimitive() && token.getAsJsonPrimitive().isString()) {
                String value = token.getAsString();
                if ("ev".equals(value)) {
                    inEval = true;
                    builder.append(StoryTagSyntax.DYNAMIC_MARKER);
                } else if ("/ev".equals(value)) {
                    inEval = false;
                } else if (!inEval && value.startsWith("^")) {
                    builder.append(value.substring(1));
                }
            } else if (!inEval) {
                builder.append(StoryTagSyntax.DYNAMIC_MARKER);
                collect(token, tags);
            }
            cursor++;
        }
        tags.add(new CompiledTag(builder.toString()));
        return cursor;
    }

    private static boolean isString(JsonElement element, String expected) {
        if (element == null || !element.isJsonPrimitive()) {
            return false;
        }
        JsonPrimitive primitive = element.getAsJsonPrimitive();
        return primitive.isString() && expected.equals(primitive.getAsString());
    }
}
