package com.murthinext.ae2pr.story.dsl;

final class DelayTagType implements TagType<StoryTag.Delay> {

    private static final int MIN_DELAY = 0;
    private static final int MAX_DELAY = 60000;

    @Override
    public String name() {
        return "delay";
    }

    @Override
    public StoryTag.Delay parse(String rawTag, String value, ParseMode mode) {
        String display = StoryTagSyntax.display(rawTag);
        if (value == null || value.isEmpty()) {
            throw new StoryTagParseException("Missing delay value in tag: " + display);
        }
        if (StoryTagSyntax.hasDynamic(value)) {
            throw new StoryTagParseException("Story delay must be a literal number: " + display);
        }
        int delay;
        try {
            delay = Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            throw new StoryTagParseException("Invalid story delay in tag: " + display);
        }
        if (delay < MIN_DELAY || delay > MAX_DELAY) {
            throw new StoryTagParseException("Story delay must be between 0 and 60000 ms: " + display);
        }
        return new StoryTag.Delay(rawTag, delay);
    }
}
