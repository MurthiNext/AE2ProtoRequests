package com.murthinext.ae2pr.item.proto_terminal.story;

import com.bladecoder.ink.runtime.Story;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.murthinext.ae2pr.item.proto_terminal.story.model.Progress;
import com.murthinext.ae2pr.item.proto_terminal.story.model.Progress.Line;
import com.murthinext.ae2pr.item.proto_terminal.story.model.Progress.NodeProgress;
import com.murthinext.ae2pr.item.proto_terminal.story.model.Progress.ToolCall;
import com.murthinext.ae2pr.item.proto_terminal.story.model.ToolCallTag;
import com.murthinext.ae2pr.item.proto_terminal.story.runtime.StoryFunctions;
import com.murthinext.ae2pr.item.proto_terminal.story.runtime.StoryRuntimeContext;
import com.murthinext.ae2pr.item.proto_terminal.story.runtime.StoryValue;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import javax.annotation.Nullable;

/**
 * 单玩家的 Ink 运行器。
 *
 * <p>存档里的 {@code variables}、{@code decisions}、{@code finished} 属于权威态，与编译产物无关。
 * {@code inkState} 与当前编译产物一致时直接加载；不一致时按选择记录在新程序上回放，
 * 重建各章执行位置与对话记录，再以存档变量为准。回放失败的章节退回本章开头，其余章节不受影响。
 */
public final class StoryRunner {

    // 决策 token：a<N> 连续推进 N 句，c<选项 ID> 选择某个选项
    private static final String ADVANCE = "a";
    private static final String CHOOSE = "c";
    private static final Pattern LINE_BREAK = Pattern.compile("<br\\s*/?\\s*>", Pattern.CASE_INSENSITIVE);
    private static final int MAX_FORMATTED_TEXT = 256;

    public record Choice(String id, String text, int index) {}

    public record Step(@Nullable Line line, List<ToolCall> toolCalls) {

        public boolean isEmpty() {
            return line == null && toolCalls.isEmpty();
        }
    }

    public enum NextAction {
        WAIT,
        AUTO,
        CONTINUE
    }

    public record StepPreview(NextAction action, int delay) {}

    private final Story story;
    private final Progress progress;
    private String activeNode;
    private boolean programChanged;
    private boolean peeking;
    private List<ToolCall> stepToolCalls;

    public StoryRunner(String program, Progress saved, StoryRuntimeContext runtime) {
        try {
            story = new Story(program);
            progress = saved;
            StoryRuntimeContext boundRuntime = runtime.withCompletedLookup(this::completed)
                    .withToolCallListener(this::captureToolCall)
                    .withSilentMode(() -> peeking);
            // 关闭 Ink 对外部函数的 lookahead，避免下一句前的 ~ temp 调用提前归属到上一句
            StoryFunctions.bindAll(story, boundRuntime, false);
            String programId = programId(program);
            boolean programDiffers = !saved.programId.isEmpty() && !saved.programId.equals(programId);
            if (!programDiffers && !saved.inkState.isEmpty()) {
                story.getState().loadJson(saved.inkState);
            } else if (!saved.nodes.isEmpty() || programDiffers) {
                rebuild(programDiffers);
            }
            progress.programId = programId;
            if (hasVariable("player_name")) {
                story.getVariablesState().set("player_name", boundRuntime.playerName());
            }
            snapshot();
        } catch (Exception exception) {
            throw new IllegalArgumentException("Failed to restore Ink story", exception);
        }
    }

    private static String programId(String program) {
        try {
            return HexFormat.of()
                    .formatHex(MessageDigest.getInstance("SHA-256").digest(program.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private boolean hasEntry(String entry) {
        return story.hasFunction(entry);
    }

    private boolean hasVariable(String name) {
        return variable(name) != null;
    }

    private Object variable(String name) {
        return story.getVariablesState().get(name);
    }

    private boolean completed(String id) {
        NodeProgress node = progress.nodes.get(id);
        return node != null && node.finished;
    }

    public boolean programChanged() {
        return programChanged;
    }

    public NodeProgress open(String id, String entry) {
        if (!hasEntry(entry)) {
            throw new IllegalArgumentException("Story entry does not exist: " + entry);
        }
        try {
            activeNode = id;
            NodeProgress node = progress.nodes.computeIfAbsent(id, key -> new NodeProgress());
            node.entry = entry;
            boolean started = story.aliveFlowNames().contains(id);
            story.switchFlow(id);
            if (node.finished) {
                story.getState().forceEnd();
                return node;
            }
            if (!started) {
                node.log = new ArrayList<>();
                node.decisions.clear();
                story.choosePathString(entry);
                snapshot();
            }
            return node;
        } catch (Exception exception) {
            throw new IllegalStateException("Failed to open story node: " + id, exception);
        }
    }

    public Step advance() {
        try {
            Step step = nextStep();
            if (!step.isEmpty()) {
                recordAdvance();
            }
            snapshot();
            return step;
        } catch (Exception exception) {
            throw new IllegalStateException("Failed to advance story: " + activeNode, exception);
        }
    }

    // 只读探测下一步是否带 #auto 或仅余通向选项/结束的逻辑，并在探测后原子回滚虚拟机状态
    public StepPreview previewNext() {
        if (!story.canContinue()) {
            return new StepPreview(NextAction.WAIT, 0);
        }
        String savedState;
        try {
            savedState = story.getState().toJson();
        } catch (Exception exception) {
            throw new IllegalStateException("Failed to snapshot story state before preview: " + activeNode, exception);
        }
        peeking = true;
        try {
            Step step = nextStep();
            if (step.line() == null) {
                return new StepPreview(NextAction.CONTINUE, 0);
            }
            if (step.line().auto()) {
                return new StepPreview(NextAction.AUTO, Math.max(0, step.line().delay()));
            }
            return new StepPreview(NextAction.WAIT, 0);
        } catch (Exception exception) {
            throw new IllegalStateException("Failed to preview next story step: " + activeNode, exception);
        } finally {
            peeking = false;
            try {
                story.getState().loadJson(savedState);
            } catch (Exception exception) {
                throw new IllegalStateException(
                        "Failed to restore story state after preview: " + activeNode, exception);
            }
        }
    }

    public List<Choice> choices() {
        if (story.getCurrentChoices().size() > 12) {
            throw new IllegalStateException("A single choice group must not exceed 12 options");
        }
        return story.getCurrentChoices().stream()
                .map(choice -> {
                    try {
                        return new Choice(
                                tag(
                                        choice.getTags() == null ? List.of() : choice.getTags(),
                                        "id",
                                        choice.getPathStringOnChoice()),
                                choice.getText(),
                                choice.getIndex());
                    } catch (Exception exception) {
                        throw new IllegalStateException(exception);
                    }
                })
                .toList();
    }

    public void choose(String id) {
        Choice selected = choices().stream()
                .filter(choice -> choice.id().equals(id))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Story choice does not exist: " + id));
        try {
            story.chooseChoiceIndex(selected.index());
            recordChoice(id);
            snapshot();
        } catch (Exception exception) {
            throw new IllegalStateException("Failed to choose story option: " + id, exception);
        }
    }

    public boolean canContinue() {
        return story.canContinue();
    }

    public void append(Line line) {
        NodeProgress node = progress.nodes.get(activeNode);
        node.log.add(line);
        if (node.log.size() > Progress.MAX_LOG_LINES) {
            node.log.remove(0);
        }
    }

    public void finish() {
        if (!canContinue() && choices().isEmpty()) {
            NodeProgress node = progress.nodes.get(activeNode);
            node.finished = true;
            node.decisions.clear();
        }
    }

    public boolean markDocumentRead(String id) {
        NodeProgress existing = progress.nodes.get(id);
        if (existing != null && existing.finished) {
            return false;
        }
        NodeProgress completed = existing != null ? existing : new NodeProgress();
        completed.entry = "";
        completed.finished = true;
        completed.decisions.clear();
        completed.log.clear();
        completed.playback = new Progress.Playback();
        progress.nodes.put(id, completed);
        return true;
    }

    public Progress snapshot() {
        try {
            progress.inkState = story.getState().toJson();
            progress.variables.clear();
            JsonElement variables =
                    JsonParser.parseString(progress.inkState).getAsJsonObject().get("variablesState");
            if (variables != null && variables.isJsonObject()) {
                for (String name : variables.getAsJsonObject().keySet()) {
                    JsonPrimitive primitive = primitive(variable(name));
                    if (primitive != null) {
                        progress.variables.put(name, primitive);
                    }
                }
            }
            return progress;
        } catch (Exception exception) {
            throw new IllegalStateException("Failed to save Ink story", exception);
        }
    }

    private static JsonPrimitive primitive(Object value) {
        if (value instanceof Boolean bool) {
            return new JsonPrimitive(bool);
        }
        if (value instanceof Number number) {
            return new JsonPrimitive(number);
        }
        return value instanceof String text ? new JsonPrimitive(text) : null;
    }

    private Step nextStep() throws Exception {
        List<ToolCall> calls = new ArrayList<>();
        stepToolCalls = calls;
        try {
            long deadline = System.nanoTime() + 100000000L;
            for (int i = 0; i < 256 && story.canContinue(); i++) {
                if (System.nanoTime() >= deadline) {
                    throw new IllegalStateException("Story execution timed out, check for loops without output");
                }
                story.continueAsync(20);
                if (!story.asyncContinueComplete()) {
                    throw new IllegalStateException("Story execution timed out, check for loops without output");
                }
                List<String> tags = story.getCurrentTags();
                collectToolCallTags(tags, calls);
                String output = story.getCurrentText().strip();
                if (output.isBlank()) {
                    continue;
                }
                String id = tag(tags, "id", story.getState().getCurrentPathString());
                String speaker = tag(tags, "speaker", "");
                int separator = output.indexOf(':');
                if (speaker.isEmpty()
                        && separator > 0
                        && separator <= 64
                        && !output.substring(0, separator).contains("\n")) {
                    speaker = output.substring(0, separator).strip();
                    output = output.substring(separator + 1).stripLeading();
                }
                boolean auto = hasTag(tags, "auto");
                String rawDelay = tag(tags, "delay", null);
                int delay = rawDelay != null ? Integer.parseInt(rawDelay) : auto ? 1000 : Line.UNSET_DELAY;
                if (rawDelay != null && (delay < 0 || delay > 60000)) {
                    throw new IllegalArgumentException("Story delay must be between 0 and 60000 ms");
                }
                Line line = Line.dialogue(
                        id == null ? activeNode + "/end" : id,
                        speaker,
                        LINE_BREAK.matcher(output).replaceAll("\n"),
                        delay,
                        hasTag(tags, "option"),
                        auto);
                Progress.validate(line);
                return new Step(line, List.copyOf(calls));
            }
            return new Step(null, List.copyOf(calls));
        } finally {
            stepToolCalls = null;
        }
    }

    private void collectToolCallTags(@Nullable List<String> tags, List<ToolCall> calls) {
        if (tags == null || tags.isEmpty()) {
            return;
        }
        for (String rawTag : tags) {
            if (!ToolCallTag.isToolCallTag(rawTag)) {
                continue;
            }
            ToolCall call = ToolCallTag.parse(rawTag);
            if (calls.size() < Progress.MAX_STEP_TOOL_CALLS) {
                calls.add(call);
            }
        }
    }

    private void captureToolCall(String name, List<Object> args, Object result) {
        if (stepToolCalls == null || stepToolCalls.size() >= Progress.MAX_STEP_TOOL_CALLS) {
            return;
        }
        ToolCall call = new ToolCall(name, formatArgs(args), formatValue(result));
        Progress.validate(call);
        stepToolCalls.add(call);
    }

    private static String formatArgs(List<Object> args) {
        if (args == null || args.isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < args.size(); i++) {
            if (i > 0) {
                builder.append(", ");
            }
            builder.append(formatValue(args.get(i)));
        }
        return truncate(builder.toString(), MAX_FORMATTED_TEXT);
    }

    private static String formatValue(Object value) {
        if (value == null) {
            return "null";
        }
        if (value instanceof Boolean || value instanceof Integer) {
            return String.valueOf(value);
        }
        if (value instanceof Float number) {
            return formatFloat(number);
        }
        if (value instanceof Number number) {
            return formatFloat(number.floatValue());
        }
        String escaped = String.valueOf(value)
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "");
        return "\"" + truncate(escaped, MAX_FORMATTED_TEXT - 2) + "\"";
    }

    private static String formatFloat(float value) {
        if (!Float.isFinite(value)) {
            return "0";
        }
        float rounded = Math.round(value);
        if (Math.abs(value - rounded) < 1.0E-4F && Math.abs(rounded) < 1.0E7F) {
            return String.valueOf(Math.round(value));
        }
        String formatted = String.format(Locale.ROOT, "%.2f", value);
        int end = formatted.length();
        while (end > 0 && formatted.charAt(end - 1) == '0') {
            end--;
        }
        if (end > 0 && formatted.charAt(end - 1) == '.') {
            end--;
        }
        return formatted.substring(0, end);
    }

    private static String truncate(String text, int maxLength) {
        if (text.length() <= maxLength) {
            return text;
        }
        return maxLength <= 3 ? text.substring(0, maxLength) : text.substring(0, maxLength - 3) + "...";
    }

    private static String tag(List<String> tags, String key, String fallback) {
        return tags.stream()
                .map(String::strip)
                .filter(tag -> tag.startsWith(key + ":"))
                .map(tag -> tag.substring(key.length() + 1).strip())
                .findFirst()
                .orElse(fallback);
    }

    private static boolean hasTag(List<String> tags, String name) {
        return tags.stream().map(String::strip).anyMatch(name::equals);
    }

    private void recordAdvance() {
        NodeProgress node = activeNode == null ? null : progress.nodes.get(activeNode);
        if (node == null) {
            return;
        }
        List<String> decisions = node.decisions;
        if (!decisions.isEmpty() && decisions.get(decisions.size() - 1).startsWith(ADVANCE)) {
            int count = Integer.parseInt(decisions.get(decisions.size() - 1).substring(ADVANCE.length()));
            decisions.set(decisions.size() - 1, ADVANCE + (count + 1));
            return;
        }
        append(node, ADVANCE + 1);
    }

    private void recordChoice(String id) {
        NodeProgress node = activeNode == null ? null : progress.nodes.get(activeNode);
        if (node != null) {
            append(node, CHOOSE + id);
        }
    }

    private void append(NodeProgress node, String decision) {
        if (node.decisions.size() >= Progress.MAX_DECISIONS) {
            node.decisions.clear();
            return;
        }
        node.decisions.add(decision);
    }

    private void rebuild(boolean programDiffers) {
        programChanged = programDiffers;
        Map<String, JsonPrimitive> savedVariables = new LinkedHashMap<>(progress.variables);
        progress.inkState = "";
        restoreVariables(savedVariables);
        for (Map.Entry<String, NodeProgress> entry : progress.nodes.entrySet()) {
            NodeProgress node = entry.getValue();
            node.playback = new Progress.Playback();
            if (node.finished) {
                node.decisions.clear();
                continue;
            }
            if (!node.decisions.isEmpty() && replay(entry.getKey(), node)) {
                continue;
            }
            node.decisions.clear();
            node.log = new ArrayList<>();
            try {
                story.removeFlow(entry.getKey());
            } catch (Exception ignored) {
                // 该 Flow 尚未建立
            }
        }
        restoreVariables(savedVariables);
    }

    private boolean replay(String id, NodeProgress node) {
        List<Line> replayed = new ArrayList<>();
        String previous = activeNode;
        activeNode = id;
        try {
            story.switchFlow(id);
            story.choosePathString(node.entry);
            for (String decision : node.decisions) {
                if (decision.startsWith(ADVANCE)) {
                    int count = Integer.parseInt(decision.substring(ADVANCE.length()));
                    for (int i = 0; i < count; i++) {
                        Step step = nextStep();
                        if (step.isEmpty()) {
                            return false;
                        }
                        for (ToolCall call : step.toolCalls()) {
                            replayed.add(Line.toolCall(id, call, replayed.size()));
                        }
                        if (step.line() != null) {
                            replayed.add(step.line());
                        }
                    }
                } else if (decision.startsWith(CHOOSE)) {
                    String choiceId = decision.substring(CHOOSE.length());
                    Choice selected = choices().stream()
                            .filter(choice -> choice.id().equals(choiceId))
                            .findFirst()
                            .orElse(null);
                    if (selected == null) {
                        return false;
                    }
                    story.chooseChoiceIndex(selected.index());
                } else {
                    return false;
                }
            }
            if (replayed.size() > Progress.MAX_LOG_LINES) {
                replayed = replayed.subList(replayed.size() - Progress.MAX_LOG_LINES, replayed.size());
            }
            node.log = replayed;
            return true;
        } catch (Exception exception) {
            return false;
        } finally {
            activeNode = previous;
        }
    }

    private void restoreVariables(Map<String, JsonPrimitive> variables) {
        for (Map.Entry<String, JsonPrimitive> entry : variables.entrySet()) {
            Object value = StoryValue.fromPrimitive(entry.getValue());
            if (value == null || variable(entry.getKey()) == null) {
                continue;
            }
            try {
                story.getVariablesState().set(entry.getKey(), value);
            } catch (Exception ignored) {
                // 新程序改变了该变量的类型，保留默认值
            }
        }
    }
}
