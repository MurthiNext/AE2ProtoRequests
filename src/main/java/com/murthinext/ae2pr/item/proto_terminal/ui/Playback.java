package com.murthinext.ae2pr.item.proto_terminal.ui;

import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.item.proto_terminal.story.StoryRunner;
import com.murthinext.ae2pr.item.proto_terminal.story.StoryRunner.Choice;
import com.murthinext.ae2pr.item.proto_terminal.story.StoryRunner.Step;
import com.murthinext.ae2pr.item.proto_terminal.story.StoryRunner.StepPreview;
import com.murthinext.ae2pr.item.proto_terminal.story.client.StoryClient;
import com.murthinext.ae2pr.item.proto_terminal.story.model.Progress;
import com.murthinext.ae2pr.item.proto_terminal.story.model.Progress.Line;
import com.murthinext.ae2pr.item.proto_terminal.story.model.Progress.NodeProgress;
import com.murthinext.ae2pr.item.proto_terminal.story.model.Progress.ToolCall;
import com.murthinext.ae2pr.item.proto_terminal.story.model.StoryTree;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
final class Playback {

    static final long OPTION_ENTER_DURATION = 320;
    static final long LINE_ENTER_DURATION = 190;
    static final long TOOL_RUNNING_DURATION = 620;
    static final long TOOL_SETTLE_DURATION = 260;
    static final long TOOL_FAIL_SETTLE_DURATION = 380;

    static long toolSettleDuration(@Nullable ToolCall call) {
        return call != null && call.failed() ? TOOL_FAIL_SETTLE_DURATION : TOOL_SETTLE_DURATION;
    }

    static long toolTotalDuration(@Nullable ToolCall call) {
        return TOOL_RUNNING_DURATION + toolSettleDuration(call);
    }

    private final StoryRunner runner;
    private final String nodeId;
    private final Consumer<String> narrator;
    private final List<Entry> log = new ArrayList<>();
    private final List<Entry> logView = Collections.unmodifiableList(log);
    private final Deque<ToolCall> queuedToolCalls = new ArrayDeque<>();
    private NodeProgress progress;
    private List<Choice> choices = List.of();
    private long choiceStarted = -1;
    private Line queuedLine;
    private long stepDelayUntil = -1;
    private long autoAdvanceAt = -1;
    private boolean playingToolCall;
    private long toolCallStarted = -1;
    private boolean typing;
    private int typedGlyphs;
    private long typingStarted;
    private boolean failed;

    static final class Entry {

        private final ScriptText text;
        private final String speaker;
        private final String prefix;
        private final boolean option;

        @Nullable
        private final ToolCall toolCall;

        private List<String> wrapped = List.of();
        private int wrappedWidth = -1;
        private final long enteredAt;
        private long toolCompletedAt;
        private long pastStarted = -1;

        private Entry(Line line, long now) {
            toolCall = line.toolCall();
            option = line.option();
            speaker = toolCall == null ? line.speaker() : "";
            text = toolCall == null ? ScriptText.of(line.text()) : ScriptText.of("");
            prefix = toolCall == null ? ScriptText.plainOf(line.prefix()) : "";
            enteredAt = now;
            toolCompletedAt = now < 0 ? 0 : -1;
        }

        boolean isToolCall() {
            return toolCall != null;
        }

        @Nullable
        ToolCall toolCall() {
            return toolCall;
        }

        String speaker() {
            return speaker;
        }

        boolean isOption() {
            return option;
        }

        List<String> wrappedBody(Font font, int width) {
            if (wrappedWidth != width) {
                wrapped = ScriptText.wrap(font, text.plain(), width);
                wrappedWidth = width;
            }
            return wrapped;
        }

        int bodyLength() {
            return text.length();
        }

        String body() {
            return text.plain();
        }

        String narration() {
            if (toolCall != null) {
                return toolCall.signature() + " -> " + toolCall.result();
            }
            return prefix + text.plain();
        }

        long enteredAt() {
            return enteredAt;
        }

        long toolCompletedAt() {
            return toolCompletedAt;
        }

        long pastStarted() {
            return pastStarted;
        }

        boolean isToolRunning(long now) {
            return toolCall != null && enteredAt >= 0 && toolCompletedAt < 0 && now - enteredAt < TOOL_RUNNING_DURATION;
        }

        int bodyGlyphsAt(long elapsedMillis) {
            return text.glyphsAt(elapsedMillis / 1000.0);
        }

        long durationAt(int bodyGlyphs) {
            return Math.round(text.durationAt(bodyGlyphs) * 1000);
        }

        long totalDuration() {
            return Math.round(text.totalDuration() * 1000);
        }

        boolean hasTrailingDelay() {
            return text.hasTrailingDelay();
        }
    }

    Playback(StoryRunner runner, StoryTree.Node node, Consumer<String> narrator) {
        this.runner = runner;
        this.nodeId = node.id();
        this.narrator = narrator;
        try {
            long now = Util.getMillis();
            progress = runner.open(node.id(), node.entry());
            for (Line line : progress.log) {
                log.add(new Entry(line, -1));
            }
            Progress.Playback saved = progress.playback;
            Entry current = current();
            if (current != null && !current.isToolCall()) {
                typedGlyphs = Mth.clamp(saved.typed, 0, current.bodyLength());
                typing = saved.typing && (typedGlyphs < current.bodyLength() || current.hasTrailingDelay());
                if (typing) {
                    typingStarted = now - current.durationAt(typedGlyphs);
                }
            }
            if (saved.pendingAuto) {
                autoAdvanceAt = now + Mth.clamp(saved.delay, 0, 60000);
            } else if (!saved.pendingToolCalls.isEmpty() || saved.pendingLine != null) {
                queuedToolCalls.addAll(saved.pendingToolCalls);
                queuedLine = saved.pendingLine;
                if (saved.delay > 0) {
                    stepDelayUntil = now + Mth.clamp(saved.delay, 0, 60000);
                } else {
                    playQueued(now);
                }
            } else if (log.isEmpty() && !progress.finished) {
                advanceStep(now, true);
            } else {
                refreshChoicesAndCompletion(now);
            }
        } catch (RuntimeException exception) {
            fail(exception);
        }
    }

    List<Entry> log() {
        return logView;
    }

    Entry current() {
        return log.isEmpty() ? null : log.get(log.size() - 1);
    }

    List<Choice> choices() {
        return choices;
    }

    long choiceStarted() {
        return choiceStarted;
    }

    boolean typing() {
        return typing;
    }

    boolean playingToolCall() {
        return playingToolCall;
    }

    boolean finished() {
        return progress != null && progress.finished;
    }

    int typedGlyphs() {
        return typedGlyphs;
    }

    boolean failed() {
        return failed;
    }

    boolean waitingForAdvance() {
        return !failed
                && !typing
                && !playingToolCall
                && autoAdvanceAt < 0
                && stepDelayUntil < 0
                && queuedToolCalls.isEmpty()
                && queuedLine == null
                && choices.isEmpty()
                && runner.canContinue();
    }

    void update(long now) {
        if (failed) {
            return;
        }
        try {
            if (autoAdvanceAt >= 0 && now >= autoAdvanceAt) {
                autoAdvanceAt = -1;
                advanceStep(now, false);
            }
            if (stepDelayUntil >= 0 && now >= stepDelayUntil) {
                playQueued(now);
            }
            if (playingToolCall) {
                Entry current = current();
                long elapsed = now - toolCallStarted;
                if (current != null && current.toolCompletedAt < 0 && elapsed >= TOOL_RUNNING_DURATION) {
                    current.toolCompletedAt = toolCallStarted + TOOL_RUNNING_DURATION;
                }
                ToolCall activeCall = current == null ? null : current.toolCall();
                if (elapsed >= toolTotalDuration(activeCall)) {
                    playingToolCall = false;
                    toolCallStarted = -1;
                    playQueued(now);
                }
            }
            Entry current = current();
            if (typing && current != null) {
                long elapsed = now - typingStarted;
                typedGlyphs = Math.min(current.bodyLength(), Math.max(typedGlyphs, current.bodyGlyphsAt(elapsed)));
                if (typedGlyphs >= current.bodyLength() && elapsed >= current.totalDuration()) {
                    finishTyping(now);
                }
            }
        } catch (RuntimeException exception) {
            fail(exception);
        }
    }

    void advance() {
        if (failed || autoAdvanceAt >= 0 || stepDelayUntil >= 0) {
            return;
        }
        try {
            long now = Util.getMillis();
            if (playingToolCall) {
                Entry current = current();
                if (current != null && current.toolCompletedAt < 0) {
                    current.toolCompletedAt = now;
                }
                playingToolCall = false;
                toolCallStarted = -1;
                playQueued(now);
            } else if (typing) {
                finishTyping(now);
            } else if (waitingForAdvance()) {
                advanceStep(now, true);
            }
        } catch (RuntimeException exception) {
            fail(exception);
        }
    }

    void choose(Choice choice) {
        if (failed || typing || playingToolCall || !choices.contains(choice)) {
            return;
        }
        try {
            choices = List.of();
            choiceStarted = -1;
            runner.choose(choice.id());
            advanceStep(Util.getMillis(), true);
        } catch (RuntimeException exception) {
            fail(exception);
        }
    }

    void save() {
        if (failed || progress == null) {
            return;
        }
        try {
            persist(Util.getMillis());
        } catch (RuntimeException exception) {
            fail(exception);
        }
    }

    private void persist(long now) {
        Progress.Playback saved = progress.playback;
        saved.typing = typing;
        saved.typed = typedGlyphs;
        saved.pendingAuto = autoAdvanceAt >= 0;
        saved.pendingLine = queuedLine;
        saved.pendingToolCalls = new ArrayList<>(queuedToolCalls);
        if (autoAdvanceAt >= 0) {
            saved.delay = (int) Mth.clamp(autoAdvanceAt - now, 0L, 60000L);
        } else if (stepDelayUntil >= 0) {
            saved.delay = (int) Mth.clamp(stepDelayUntil - now, 0L, 60000L);
        } else {
            saved.delay = 0;
        }
        StoryClient.recordProgress(runner.snapshot(), nodeId);
    }

    private void advanceStep(long now, boolean honorLineDelay) {
        typing = false;
        choices = List.of();
        Step step = runner.advance();
        if (step.isEmpty()) {
            refreshChoicesAndCompletion(now);
            persist(now);
            return;
        }
        queuedToolCalls.clear();
        queuedToolCalls.addAll(step.toolCalls());
        queuedLine = step.line();
        if (honorLineDelay && queuedLine != null && queuedLine.delay() > 0) {
            stepDelayUntil = now + queuedLine.delay();
            persist(now);
            return;
        }
        playQueued(now);
    }

    private void playQueued(long now) {
        stepDelayUntil = -1;
        if (!queuedToolCalls.isEmpty()) {
            startToolCall(queuedToolCalls.pollFirst(), now);
            return;
        }
        if (queuedLine != null) {
            Line next = queuedLine;
            queuedLine = null;
            startLine(next, now);
            return;
        }
        refreshChoicesAndCompletion(now);
        if (choices.isEmpty() && runner.canContinue()) {
            scheduleNext(now);
        } else {
            persist(now);
        }
    }

    private void startToolCall(ToolCall call, long now) {
        markPreviousPast(now);
        Line toolLine = Line.toolCall(nodeId, call, log.size());
        appendLog(new Entry(toolLine, now), toolLine);
        playingToolCall = true;
        toolCallStarted = now;
        persist(now);
    }

    private void startLine(Line line, long now) {
        markPreviousPast(now);
        Entry entry = new Entry(line, now);
        appendLog(entry, line);
        typing = !line.option();
        typedGlyphs = typing ? 0 : entry.bodyLength();
        typingStarted = now;
        narrator.accept(entry.narration());
        if (line.option()) {
            scheduleNext(now);
        } else {
            persist(now);
        }
    }

    private void markPreviousPast(long now) {
        if (!log.isEmpty()) {
            Entry previous = current();
            if (previous.pastStarted < 0) {
                previous.pastStarted = now;
            }
        }
    }

    private void appendLog(Entry entry, Line line) {
        log.add(entry);
        runner.append(line);
        if (log.size() > Progress.MAX_LOG_LINES) {
            log.remove(0);
        }
    }

    private void finishTyping(long now) {
        typing = false;
        Entry current = current();
        typedGlyphs = current == null ? 0 : current.bodyLength();
        scheduleNext(now);
    }

    private void scheduleNext(long now) {
        if (!runner.canContinue()) {
            refreshChoicesAndCompletion(now);
            persist(now);
            return;
        }
        StepPreview preview = runner.previewNext();
        switch (preview.action()) {
            case AUTO -> {
                if (preview.delay() <= 0) {
                    advanceStep(now, false);
                } else {
                    autoAdvanceAt = now + preview.delay();
                    persist(now);
                }
            }
            case CONTINUE -> advanceStep(now, false);
            case WAIT -> persist(now);
        }
    }

    private void refreshChoicesAndCompletion(long now) {
        if (typing
                || playingToolCall
                || autoAdvanceAt >= 0
                || stepDelayUntil >= 0
                || !queuedToolCalls.isEmpty()
                || queuedLine != null) {
            return;
        }
        List<Choice> available = runner.choices();
        if (!available.equals(choices)) {
            choices = available;
            choiceStarted = now;
        }
        if (!progress.finished && choices.isEmpty() && !runner.canContinue()) {
            runner.finish();
        }
    }

    private void fail(RuntimeException exception) {
        ae2pr.LOGGER.error("Failed to play proto terminal story node {}", nodeId, exception);
        failed = true;
        choices = List.of();
        typing = false;
        playingToolCall = false;
        queuedToolCalls.clear();
        queuedLine = null;
        stepDelayUntil = -1;
        autoAdvanceAt = -1;
    }
}
