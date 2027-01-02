package com.murthinext.ae2pr.story.dsl;

import java.util.regex.Pattern;

final class IdTagType implements TagType<StoryTag.Id> {

    private static final int MAX_LENGTH = 256;
    private static final Pattern VALID_ID = Pattern.compile("[A-Za-z0-9_./-]+");

    @Override
    public String name() {
        return "id";
    }

    @Override
    public StoryTag.Id parse(String rawTag, String value, ParseMode mode) {
        String display = StoryTagSyntax.display(rawTag);
        if (value == null || value.isEmpty()) {
            throw new StoryTagParseException("Missing story id in tag: " + display);
        }
        if (StoryTagSyntax.hasDynamic(value)) {
            throw new StoryTagParseException("Story id must not contain dynamic expressions: " + display);
        }
        if (value.length() > MAX_LENGTH || !VALID_ID.matcher(value).matches()) {
            throw new StoryTagParseException("Invalid story id: " + display);
        }
        return new StoryTag.Id(rawTag, value);
    }
}
