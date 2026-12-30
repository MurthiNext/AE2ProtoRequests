package com.murthinext.ae2pr.item.proto_terminal.story.model;

import java.util.Locale;

public enum StoryNodeKind {
    STORY("story"),
    DOCUMENT("document");

    private final String serializedName;

    StoryNodeKind(String serializedName) {
        this.serializedName = serializedName;
    }

    public String serializedName() {
        return serializedName;
    }

    public static StoryNodeKind parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return STORY;
        }
        String normalized = raw.strip().toLowerCase(Locale.ROOT);
        for (StoryNodeKind kind : values()) {
            if (kind.serializedName.equals(normalized)) {
                return kind;
            }
        }
        throw new IllegalArgumentException("Invalid story node type: " + raw);
    }
}
