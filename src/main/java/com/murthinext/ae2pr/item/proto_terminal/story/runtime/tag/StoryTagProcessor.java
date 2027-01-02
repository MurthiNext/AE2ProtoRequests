package com.murthinext.ae2pr.item.proto_terminal.story.runtime.tag;

import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.story.dsl.ParseMode;
import com.murthinext.ae2pr.story.dsl.StoryTag;
import com.murthinext.ae2pr.story.dsl.StoryTagRegistry;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class StoryTagProcessor {

    private final StoryTagRegistry registry;
    private final Map<Class<? extends StoryTag>, StoryTagHandler<?>> handlers = new HashMap<>();

    public StoryTagProcessor() {
        this(StoryTagRegistry.standard());
    }

    StoryTagProcessor(StoryTagRegistry registry) {
        this.registry = registry;
        BuiltinTagHandlers.registerAll(this);
    }

    <T extends StoryTag> void register(StoryTagHandler<T> handler) {
        StoryTagHandler<?> existing = handlers.putIfAbsent(handler.type(), handler);
        if (existing != null) {
            throw new IllegalStateException("Duplicate story tag handler: " + handler.type().getName());
        }
    }

    public LineDirectives process(List<String> rawTags) {
        LineDirectivesBuilder builder = new LineDirectivesBuilder();
        if (rawTags == null || rawTags.isEmpty()) {
            return builder.build();
        }
        for (String rawTag : rawTags) {
            if (rawTag == null) {
                continue;
            }
            StoryTag tag;
            try {
                tag = registry.parse(rawTag, ParseMode.RUNTIME);
            } catch (RuntimeException exception) {
                ae2pr.LOGGER.warn("Ignoring invalid story tag '{}': {}", rawTag, exception.getMessage());
                continue;
            }
            if (tag instanceof StoryTag.Unknown) {
                continue;
            }
            dispatch(tag, builder);
        }
        return builder.build();
    }

    @SuppressWarnings("unchecked")
    private <T extends StoryTag> void dispatch(StoryTag tag, LineDirectivesBuilder builder) {
        StoryTagHandler<T> handler = (StoryTagHandler<T>) handlers.get(tag.getClass());
        if (handler != null) {
            handler.apply((T) tag, builder);
        }
    }
}
