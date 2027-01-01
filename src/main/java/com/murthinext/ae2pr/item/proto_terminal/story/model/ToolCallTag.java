package com.murthinext.ae2pr.item.proto_terminal.story.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.murthinext.ae2pr.item.proto_terminal.story.model.Progress.ToolCall;
import java.util.Map;
import java.util.regex.Pattern;

public final class ToolCallTag {

    public static final String PREFIX = "toolcall:";
    private static final int MAX_NAME_LENGTH = 128;
    private static final int MAX_TEXT_LENGTH = 256;
    private static final char DYNAMIC_MARKER = '\u0001';
    private static final Pattern NAME_PATTERN = Pattern.compile("[A-Za-z_][A-Za-z0-9_.-]*");
    private static final Pattern NAME_PART_PATTERN = Pattern.compile("[A-Za-z0-9_.-]*");

    private ToolCallTag() {}

    public static boolean isToolCallTag(String rawTag) {
        return rawTag != null && rawTag.strip().startsWith(PREFIX);
    }

    public static ToolCall parse(String rawTag) {
        if (rawTag == null) {
            throw new IllegalArgumentException("Toolcall tag must not be null");
        }
        String trimmed = rawTag.strip();
        if (!trimmed.startsWith(PREFIX)) {
            throw new IllegalArgumentException("Not a toolcall tag: " + rawTag);
        }
        ParsedSpec spec = parseSpec(trimmed.substring(PREFIX.length()).strip(), rawTag, false);
        String args = truncate(spec.args(), MAX_TEXT_LENGTH);
        String result = truncate(spec.result(), MAX_TEXT_LENGTH);
        ToolCall call = new ToolCall(spec.name(), args, result, spec.failed());
        Progress.validate(call);
        return call;
    }

    static void validateCompiledProgram(String compiledInkJson, String langName) {
        validateElement(JsonParser.parseString(compiledInkJson), langName);
    }

    private static void validateElement(JsonElement node, String langName) {
        if (node == null || node.isJsonNull() || node.isJsonPrimitive()) {
            return;
        }
        if (node.isJsonArray()) {
            JsonArray array = node.getAsJsonArray();
            for (int i = 0; i < array.size(); i++) {
                JsonElement child = array.get(i);
                if (isString(child, "#")) {
                    i = validateTagSequence(array, i, langName);
                } else {
                    validateElement(child, langName);
                }
            }
            return;
        }
        if (node.isJsonObject()) {
            JsonObject object = node.getAsJsonObject();
            for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
                validateElement(entry.getValue(), langName);
            }
        }
    }

    private static int validateTagSequence(JsonArray array, int startIndex, String langName) {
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
                    builder.append(DYNAMIC_MARKER);
                } else if ("/ev".equals(value)) {
                    inEval = false;
                } else if (!inEval && value.startsWith("^")) {
                    builder.append(value.substring(1));
                }
            } else if (!inEval) {
                builder.append(DYNAMIC_MARKER);
                validateElement(token, langName);
            }
            cursor++;
        }
        String rawTag = builder.toString();
        if (isToolCallTag(rawTag)) {
            try {
                String body = rawTag.strip().substring(PREFIX.length()).strip();
                parseSpec(body, rawTag.replace(String.valueOf(DYNAMIC_MARKER), "{...}"), true);
            } catch (IllegalArgumentException exception) {
                throw new IllegalArgumentException(
                        "Invalid # toolcall tag in " + langName + ": " + exception.getMessage(), exception);
            }
        }
        return cursor;
    }

    private static boolean isString(JsonElement element, String expected) {
        if (element == null || !element.isJsonPrimitive()) {
            return false;
        }
        JsonPrimitive primitive = element.getAsJsonPrimitive();
        return primitive.isString() && expected.equals(primitive.getAsString());
    }

    private static ParsedSpec parseSpec(String body, String displayTag, boolean allowDynamic) {
        if (body.isEmpty()) {
            throw new IllegalArgumentException("Empty toolcall tag: " + displayTag);
        }
        int openParen = body.indexOf('(');
        if (openParen <= 0) {
            throw new IllegalArgumentException("Toolcall tag must use '[ok|fail] name(args) => result': " + displayTag);
        }
        String head = body.substring(0, openParen).strip();
        if (head.isEmpty()) {
            throw new IllegalArgumentException("Missing function name in toolcall tag: " + displayTag);
        }

        boolean failed = false;
        String name;
        String[] headParts = head.split("\\s+");
        if (headParts.length == 1) {
            name = headParts[0];
        } else if (headParts.length == 2) {
            String status = headParts[0];
            if ("ok".equals(status)) {
                failed = false;
            } else if ("fail".equals(status)) {
                failed = true;
            } else if (!allowDynamic || !hasDynamic(status)) {
                throw new IllegalArgumentException(
                        "Unsupported toolcall status '" + status + "' (expected 'ok' or 'fail'): " + displayTag);
            }
            name = headParts[1];
        } else {
            throw new IllegalArgumentException(
                    "Invalid header before '(' in toolcall tag (expected '[ok|fail] name'): " + displayTag);
        }

        validateName(name, displayTag, allowDynamic);

        int closeParen = findClosingParen(body, openParen);
        if (closeParen < 0) {
            throw new IllegalArgumentException("Unclosed argument list in toolcall tag: " + displayTag);
        }
        String args = body.substring(openParen + 1, closeParen).strip();
        if (allowDynamic && !hasDynamic(args) && args.length() > MAX_TEXT_LENGTH) {
            throw new IllegalArgumentException("Toolcall arguments exceed 256 characters: " + displayTag);
        }

        String afterArgs = body.substring(closeParen + 1).strip();
        if (!afterArgs.startsWith("=>")) {
            throw new IllegalArgumentException("Toolcall tag must use '=>' before result: " + displayTag);
        }
        String result = afterArgs.substring(2).strip();
        if (result.isEmpty()) {
            throw new IllegalArgumentException("Missing result after '=>' in toolcall tag: " + displayTag);
        }
        if (allowDynamic && !hasDynamic(result) && result.length() > MAX_TEXT_LENGTH) {
            throw new IllegalArgumentException("Toolcall result exceeds 256 characters: " + displayTag);
        }
        return new ParsedSpec(failed, name, args, result);
    }

    private static void validateName(String name, String displayTag, boolean allowDynamic) {
        if (name.isEmpty()) {
            throw new IllegalArgumentException("Missing function name in toolcall tag: " + displayTag);
        }
        if (allowDynamic && hasDynamic(name)) {
            String stripped = name.replace(String.valueOf(DYNAMIC_MARKER), "");
            if (!NAME_PART_PATTERN.matcher(stripped).matches() || stripped.length() > MAX_NAME_LENGTH) {
                throw new IllegalArgumentException("Invalid toolcall function name: " + displayTag);
            }
            return;
        }
        if (name.length() > MAX_NAME_LENGTH || !NAME_PATTERN.matcher(name).matches()) {
            throw new IllegalArgumentException("Invalid toolcall function name '" + name + "': " + displayTag);
        }
    }

    private static int findClosingParen(String text, int openIndex) {
        int depth = 0;
        char quote = 0;
        boolean escaped = false;
        for (int i = openIndex; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quote != 0) {
                if (escaped) {
                    escaped = false;
                } else if (c == '\\') {
                    escaped = true;
                } else if (c == quote) {
                    quote = 0;
                }
                continue;
            }
            if (c == '"' || c == '\'') {
                quote = c;
            } else if (c == '(') {
                depth++;
            } else if (c == ')') {
                depth--;
                if (depth == 0) {
                    return i;
                }
            }
        }
        return -1;
    }

    private static boolean hasDynamic(String text) {
        return text.indexOf(DYNAMIC_MARKER) >= 0;
    }

    private static String truncate(String text, int maxLength) {
        if (text.length() <= maxLength) {
            return text;
        }
        return maxLength <= 3 ? text.substring(0, maxLength) : text.substring(0, maxLength - 3) + "...";
    }

    private record ParsedSpec(boolean failed, String name, String args, String result) {}
}
