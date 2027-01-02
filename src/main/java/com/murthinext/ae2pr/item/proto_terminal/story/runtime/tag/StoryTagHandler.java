package com.murthinext.ae2pr.item.proto_terminal.story.runtime.tag;

import com.murthinext.ae2pr.story.dsl.StoryTag;

interface StoryTagHandler<T extends StoryTag> {

    Class<T> type();

    void apply(T tag, LineDirectivesBuilder builder);
}
