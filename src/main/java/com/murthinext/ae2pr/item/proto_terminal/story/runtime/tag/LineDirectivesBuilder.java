package com.murthinext.ae2pr.item.proto_terminal.story.runtime.tag;

import com.murthinext.ae2pr.item.proto_terminal.story.model.Progress;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;

final class LineDirectivesBuilder {

    private static final int AUTO_DELAY_MILLIS = 1000;

    @Nullable
    private String id;
    @Nullable
    private String speaker;
    @Nullable
    private Integer explicitDelay;
    private boolean auto;
    private boolean option;
    private final List<Progress.ToolCall> toolCalls = new ArrayList<>();

    @Nullable
    String id() {
        return id;
    }

    void setId(String id) {
        if (this.id == null) {
            this.id = id;
        }
    }

    @Nullable
    String speaker() {
        return speaker;
    }

    void setSpeaker(String speaker) {
        if (this.speaker == null) {
            this.speaker = speaker;
        }
    }

    void setDelay(int millis) {
        if (this.explicitDelay == null) {
            this.explicitDelay = millis;
        }
    }

    boolean auto() {
        return auto;
    }

    void setAuto() {
        this.auto = true;
    }

    boolean option() {
        return option;
    }

    void setOption() {
        this.option = true;
    }

    boolean canAddToolCall() {
        return toolCalls.size() < Progress.MAX_STEP_TOOL_CALLS;
    }

    void addToolCall(Progress.ToolCall call) {
        if (canAddToolCall()) {
            toolCalls.add(call);
        }
    }

    LineDirectives build() {
        int delay = explicitDelay != null
                ? explicitDelay
                : auto ? AUTO_DELAY_MILLIS : Progress.Line.UNSET_DELAY;
        return new LineDirectives(id, speaker, delay, auto, option, toolCalls);
    }
}
