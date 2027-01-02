package com.murthinext.ae2pr.story.dsl;

public interface TagType<T extends StoryTag> {

    String name();

    T parse(String rawTag, String value, ParseMode mode);
}
