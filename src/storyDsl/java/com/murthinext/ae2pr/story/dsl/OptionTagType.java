package com.murthinext.ae2pr.story.dsl;

final class OptionTagType implements TagType<StoryTag.Option> {

    @Override
    public String name() {
        return "option";
    }

    @Override
    public StoryTag.Option parse(String rawTag, String value, ParseMode mode) {
        if (value != null) {
            throw new StoryTagParseException(
                    "Story tag option does not take a value: " + StoryTagSyntax.display(rawTag));
        }
        return new StoryTag.Option(rawTag);
    }
}
