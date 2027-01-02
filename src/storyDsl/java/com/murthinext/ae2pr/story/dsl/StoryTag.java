package com.murthinext.ae2pr.story.dsl;

public sealed interface StoryTag {

    String raw();

    record Id(String raw, String value) implements StoryTag {}

    record Speaker(String raw, String value) implements StoryTag {}

    record Delay(String raw, int millis) implements StoryTag {}

    record Auto(String raw) implements StoryTag {}

    record Option(String raw) implements StoryTag {}

    record ToolCall(String raw, boolean failed, String name, String args, String result) implements StoryTag {}

    record Unknown(String raw) implements StoryTag {}
}
