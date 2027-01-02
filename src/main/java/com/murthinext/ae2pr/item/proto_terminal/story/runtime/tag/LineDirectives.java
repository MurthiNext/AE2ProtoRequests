package com.murthinext.ae2pr.item.proto_terminal.story.runtime.tag;

import com.murthinext.ae2pr.item.proto_terminal.story.model.Progress;
import java.util.List;
import javax.annotation.Nullable;

public record LineDirectives(
        @Nullable String id,
        @Nullable String speaker,
        int delayMillis,
        boolean auto,
        boolean option,
        List<Progress.ToolCall> toolCalls) {

    public LineDirectives {
        toolCalls = List.copyOf(toolCalls);
    }

    @Nullable
    public String resolvedId(String fallback) {
        return id != null ? id : fallback;
    }

    public String resolvedSpeaker() {
        return speaker != null ? speaker : "";
    }
}
