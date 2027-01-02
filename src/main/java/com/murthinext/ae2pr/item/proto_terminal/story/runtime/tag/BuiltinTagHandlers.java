package com.murthinext.ae2pr.item.proto_terminal.story.runtime.tag;

import com.murthinext.ae2pr.item.proto_terminal.story.model.Progress;
import com.murthinext.ae2pr.story.dsl.StoryTag;

final class BuiltinTagHandlers {

    private BuiltinTagHandlers() {}

    static void registerAll(StoryTagProcessor processor) {
        processor.register(new IdHandler());
        processor.register(new SpeakerHandler());
        processor.register(new DelayHandler());
        processor.register(new AutoHandler());
        processor.register(new OptionHandler());
        processor.register(new ToolCallHandler());
    }

    private static final class IdHandler implements StoryTagHandler<StoryTag.Id> {

        @Override
        public Class<StoryTag.Id> type() {
            return StoryTag.Id.class;
        }

        @Override
        public void apply(StoryTag.Id tag, LineDirectivesBuilder builder) {
            builder.setId(tag.value());
        }
    }

    private static final class SpeakerHandler implements StoryTagHandler<StoryTag.Speaker> {

        @Override
        public Class<StoryTag.Speaker> type() {
            return StoryTag.Speaker.class;
        }

        @Override
        public void apply(StoryTag.Speaker tag, LineDirectivesBuilder builder) {
            builder.setSpeaker(tag.value());
        }
    }

    private static final class DelayHandler implements StoryTagHandler<StoryTag.Delay> {

        @Override
        public Class<StoryTag.Delay> type() {
            return StoryTag.Delay.class;
        }

        @Override
        public void apply(StoryTag.Delay tag, LineDirectivesBuilder builder) {
            builder.setDelay(tag.millis());
        }
    }

    private static final class AutoHandler implements StoryTagHandler<StoryTag.Auto> {

        @Override
        public Class<StoryTag.Auto> type() {
            return StoryTag.Auto.class;
        }

        @Override
        public void apply(StoryTag.Auto tag, LineDirectivesBuilder builder) {
            builder.setAuto();
        }
    }

    private static final class OptionHandler implements StoryTagHandler<StoryTag.Option> {

        @Override
        public Class<StoryTag.Option> type() {
            return StoryTag.Option.class;
        }

        @Override
        public void apply(StoryTag.Option tag, LineDirectivesBuilder builder) {
            builder.setOption();
        }
    }

    private static final class ToolCallHandler implements StoryTagHandler<StoryTag.ToolCall> {

        @Override
        public Class<StoryTag.ToolCall> type() {
            return StoryTag.ToolCall.class;
        }

        @Override
        public void apply(StoryTag.ToolCall tag, LineDirectivesBuilder builder) {
            if (!builder.canAddToolCall()) {
                return;
            }
            Progress.ToolCall call = new Progress.ToolCall(tag.name(), tag.args(), tag.result(), tag.failed());
            Progress.validate(call);
            builder.addToolCall(call);
        }
    }
}
