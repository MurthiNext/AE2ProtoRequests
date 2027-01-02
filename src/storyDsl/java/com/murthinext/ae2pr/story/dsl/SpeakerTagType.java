package com.murthinext.ae2pr.story.dsl;

final class SpeakerTagType implements TagType<StoryTag.Speaker> {

    private static final int MAX_LENGTH = 256;

    @Override
    public String name() {
        return "speaker";
    }

    @Override
    public StoryTag.Speaker parse(String rawTag, String value, ParseMode mode) {
        String display = StoryTagSyntax.display(rawTag);
        if (value == null || value.isEmpty()) {
            throw new StoryTagParseException("Missing speaker in tag: " + display);
        }
        if (mode == ParseMode.RUNTIME) {
            return new StoryTag.Speaker(rawTag, StoryTagSyntax.truncate(value, MAX_LENGTH));
        }
        if (!StoryTagSyntax.hasDynamic(value) && value.length() > MAX_LENGTH) {
            throw new StoryTagParseException("Speaker exceeds 256 characters: " + display);
        }
        return new StoryTag.Speaker(rawTag, value);
    }
}
