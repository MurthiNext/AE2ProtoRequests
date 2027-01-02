package com.murthinext.ae2pr.story.dsl;

import java.util.regex.Pattern;

final class ToolCallTagType implements TagType<StoryTag.ToolCall> {

    private static final int MAX_NAME_LENGTH = 128;
    private static final int MAX_TEXT_LENGTH = 256;
    private static final Pattern NAME_PATTERN = Pattern.compile("[A-Za-z_][A-Za-z0-9_.-]*");
    private static final Pattern NAME_PART_PATTERN = Pattern.compile("[A-Za-z0-9_.-]*");

    @Override
    public String name() {
        return "toolcall";
    }

    @Override
    public StoryTag.ToolCall parse(String rawTag, String value, ParseMode mode) {
        if (value == null || value.isEmpty()) {
            throw new StoryTagParseException("Empty toolcall tag: " + StoryTagSyntax.display(rawTag));
        }
        boolean allowDynamic = mode == ParseMode.VALIDATE;
        ParsedSpec spec = parseSpec(value, StoryTagSyntax.display(rawTag), allowDynamic);
        if (mode == ParseMode.RUNTIME) {
            return new StoryTag.ToolCall(
                    rawTag,
                    spec.failed(),
                    spec.name(),
                    StoryTagSyntax.truncate(spec.args(), MAX_TEXT_LENGTH),
                    StoryTagSyntax.truncate(spec.result(), MAX_TEXT_LENGTH));
        }
        return new StoryTag.ToolCall(rawTag, spec.failed(), spec.name(), spec.args(), spec.result());
    }

    private static ParsedSpec parseSpec(String body, String displayTag, boolean allowDynamic) {
        if (body.isEmpty()) {
            throw new StoryTagParseException("Empty toolcall tag: " + displayTag);
        }
        int openParen = body.indexOf('(');
        if (openParen <= 0) {
            throw new StoryTagParseException(
                    "Toolcall tag must use '[ok|fail] name(args) => result': " + displayTag);
        }
        String head = body.substring(0, openParen).strip();
        if (head.isEmpty()) {
            throw new StoryTagParseException("Missing function name in toolcall tag: " + displayTag);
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
            } else if (!allowDynamic || !StoryTagSyntax.hasDynamic(status)) {
                throw new StoryTagParseException(
                        "Unsupported toolcall status '" + status + "' (expected 'ok' or 'fail'): " + displayTag);
            }
            name = headParts[1];
        } else {
            throw new StoryTagParseException(
                    "Invalid header before '(' in toolcall tag (expected '[ok|fail] name'): " + displayTag);
        }

        validateName(name, displayTag, allowDynamic);

        int closeParen = findClosingParen(body, openParen);
        if (closeParen < 0) {
            throw new StoryTagParseException("Unclosed argument list in toolcall tag: " + displayTag);
        }
        String args = body.substring(openParen + 1, closeParen).strip();
        if (allowDynamic && !StoryTagSyntax.hasDynamic(args) && args.length() > MAX_TEXT_LENGTH) {
            throw new StoryTagParseException("Toolcall arguments exceed 256 characters: " + displayTag);
        }

        String afterArgs = body.substring(closeParen + 1).strip();
        if (!afterArgs.startsWith("=>")) {
            throw new StoryTagParseException("Toolcall tag must use '=>' before result: " + displayTag);
        }
        String result = afterArgs.substring(2).strip();
        if (result.isEmpty()) {
            throw new StoryTagParseException("Missing result after '=>' in toolcall tag: " + displayTag);
        }
        if (allowDynamic && !StoryTagSyntax.hasDynamic(result) && result.length() > MAX_TEXT_LENGTH) {
            throw new StoryTagParseException("Toolcall result exceeds 256 characters: " + displayTag);
        }
        return new ParsedSpec(failed, name, args, result);
    }

    private static void validateName(String name, String displayTag, boolean allowDynamic) {
        if (name.isEmpty()) {
            throw new StoryTagParseException("Missing function name in toolcall tag: " + displayTag);
        }
        if (allowDynamic && StoryTagSyntax.hasDynamic(name)) {
            String stripped = name.replace(String.valueOf(StoryTagSyntax.DYNAMIC_MARKER), "");
            if (!NAME_PART_PATTERN.matcher(stripped).matches() || stripped.length() > MAX_NAME_LENGTH) {
                throw new StoryTagParseException("Invalid toolcall function name: " + displayTag);
            }
            return;
        }
        if (name.length() > MAX_NAME_LENGTH || !NAME_PATTERN.matcher(name).matches()) {
            throw new StoryTagParseException("Invalid toolcall function name '" + name + "': " + displayTag);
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

    private record ParsedSpec(boolean failed, String name, String args, String result) {}
}
