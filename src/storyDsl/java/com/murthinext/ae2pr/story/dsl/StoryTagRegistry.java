package com.murthinext.ae2pr.story.dsl;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class StoryTagRegistry {

    private static final StoryTagRegistry STANDARD = createStandard();

    private final Map<String, TagType<?>> types;

    private StoryTagRegistry(Map<String, TagType<?>> types) {
        this.types = types;
    }

    public static StoryTagRegistry standard() {
        return STANDARD;
    }

    private static StoryTagRegistry createStandard() {
        Map<String, TagType<?>> types = new LinkedHashMap<>();
        register(types, new IdTagType());
        register(types, new SpeakerTagType());
        register(types, new DelayTagType());
        register(types, new AutoTagType());
        register(types, new OptionTagType());
        register(types, new ToolCallTagType());
        return new StoryTagRegistry(Collections.unmodifiableMap(types));
    }

    private static void register(Map<String, TagType<?>> types, TagType<?> type) {
        TagType<?> existing = types.put(type.name(), type);
        if (existing != null) {
            throw new IllegalStateException("Duplicate story tag type: " + type.name());
        }
    }

    public Optional<TagType<?>> type(String name) {
        return Optional.ofNullable(types.get(name));
    }

    public StoryTag parse(String rawTag, ParseMode mode) {
        if (rawTag == null) {
            throw new StoryTagParseException("Story tag must not be null");
        }
        String trimmed = rawTag.strip();
        int colon = trimmed.indexOf(':');
        String name = (colon < 0 ? trimmed : trimmed.substring(0, colon)).strip();
        String value = colon < 0 ? null : trimmed.substring(colon + 1).strip();
        TagType<?> type = types.get(name);
        if (type == null) {
            return new StoryTag.Unknown(rawTag);
        }
        return type.parse(rawTag, value, mode);
    }

    public List<StoryTag> parseAll(Collection<String> rawTags, ParseMode mode) {
        if (rawTags == null || rawTags.isEmpty()) {
            return List.of();
        }
        List<StoryTag> parsed = new ArrayList<>(rawTags.size());
        for (String rawTag : rawTags) {
            if (rawTag != null) {
                parsed.add(parse(rawTag, mode));
            }
        }
        return Collections.unmodifiableList(parsed);
    }
}
