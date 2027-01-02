package com.murthinext.ae2pr.story.dsl;

public final class StoryTagSyntax {

    public static final char DYNAMIC_MARKER = '\u0001';

    private StoryTagSyntax() {}

    public static boolean hasDynamic(String text) {
        return text != null && text.indexOf(DYNAMIC_MARKER) >= 0;
    }

    public static String display(String rawTag) {
        return rawTag == null ? "null" : rawTag.replace(String.valueOf(DYNAMIC_MARKER), "{...}");
    }

    public static String truncate(String text, int maxLength) {
        if (text.length() <= maxLength) {
            return text;
        }
        return maxLength <= 3 ? text.substring(0, maxLength) : text.substring(0, maxLength - 3) + "...";
    }
}
