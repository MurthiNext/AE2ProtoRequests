package com.murthinext.ae2pr.story.dsl.compiled;

import com.murthinext.ae2pr.story.dsl.ParseMode;
import com.murthinext.ae2pr.story.dsl.StoryTagRegistry;

public final class CompiledInkValidator {

    private CompiledInkValidator() {}

    public static void validateProgram(String compiledInkJson, String langName) {
        validateProgram(compiledInkJson, langName, StoryTagRegistry.standard());
    }

    public static void validateProgram(String compiledInkJson, String langName, StoryTagRegistry registry) {
        for (CompiledInkTagExtractor.CompiledTag tag : CompiledInkTagExtractor.extract(compiledInkJson)) {
            try {
                registry.parse(tag.text(), ParseMode.VALIDATE);
            } catch (IllegalArgumentException exception) {
                String label = tagName(tag.text());
                throw new IllegalArgumentException(
                        "Invalid # " + label + " tag in " + langName + ": " + exception.getMessage(), exception);
            }
        }
    }

    private static String tagName(String rawTag) {
        String trimmed = rawTag == null ? "" : rawTag.strip();
        int colon = trimmed.indexOf(':');
        String name = (colon < 0 ? trimmed : trimmed.substring(0, colon)).strip();
        return name.isEmpty() ? "story" : name;
    }
}
