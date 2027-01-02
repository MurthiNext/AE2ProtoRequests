package com.murthinext.ae2pr.story.dsl.compiled;

import com.murthinext.ae2pr.story.dsl.ParseMode;
import com.murthinext.ae2pr.story.dsl.StoryTag;
import com.murthinext.ae2pr.story.dsl.StoryTagRegistry;
import com.murthinext.ae2pr.story.dsl.validate.ValidationReport;
import java.util.HashSet;
import java.util.Set;

public final class CompiledInkValidator {

    private CompiledInkValidator() {}

    public static ValidationReport inspectProgram(String compiledInkJson, String langName) {
        return inspectProgram(compiledInkJson, langName, StoryTagRegistry.standard());
    }

    public static ValidationReport inspectProgram(String compiledInkJson, String langName, StoryTagRegistry registry) {
        ValidationReport report = new ValidationReport();
        Set<String> ids = new HashSet<>();
        for (CompiledInkTagExtractor.CompiledTag tag : CompiledInkTagExtractor.extract(compiledInkJson)) {
            StoryTag parsed;
            try {
                parsed = registry.parse(tag.text(), ParseMode.VALIDATE);
            } catch (IllegalArgumentException exception) {
                report.error(langName, tag.display(), exception.getMessage());
                continue;
            }
            if (parsed instanceof StoryTag.Id id) {
                if (!ids.add(id.value())) {
                    report.error(langName, tag.display(), "Duplicate story id: " + id.value());
                }
            } else if (parsed instanceof StoryTag.Unknown && !tag.text().isBlank()) {
                report.warning(langName, tag.display(), "Unknown story tag");
            }
        }
        return report;
    }

    public static void validateProgram(String compiledInkJson, String langName) {
        validateProgram(compiledInkJson, langName, StoryTagRegistry.standard());
    }

    public static void validateProgram(String compiledInkJson, String langName, StoryTagRegistry registry) {
        ValidationReport report = inspectProgram(compiledInkJson, langName, registry);
        if (report.hasErrors()) {
            throw new IllegalArgumentException(String.join("\n", report.formatted()));
        }
    }
}
