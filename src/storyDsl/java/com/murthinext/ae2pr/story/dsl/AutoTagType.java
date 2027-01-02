package com.murthinext.ae2pr.story.dsl;

final class AutoTagType implements TagType<StoryTag.Auto> {

    @Override
    public String name() {
        return "auto";
    }

    @Override
    public StoryTag.Auto parse(String rawTag, String value, ParseMode mode) {
        if (value != null) {
            throw new StoryTagParseException(
                    "Story tag auto does not take a value: " + StoryTagSyntax.display(rawTag));
        }
        return new StoryTag.Auto(rawTag);
    }
}
