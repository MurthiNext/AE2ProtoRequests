package com.murthinext.ae2pr.item.proto_terminal.story.model;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * 玩家阅读进度。
 *
 * <p>数据分两层：
 * <ul>
 * <li>权威态——{@code variables}、{@code decisions}、{@code finished}、{@code log}，
 * 以及服务端锁存的 {@code revealedNodes}、{@code unlockedNodes}。</li>
 * <li>派生态——{@code inkState}（Ink 执行位置快照）。</li>
 * </ul>
 */
public final class Progress {

    static final int SCHEMA_VERSION = 5;
    static final int MAX_JSON_BYTES = 1048576;
    public static final int MAX_UPDATE_BYTES = 30000;
    public static final int MAX_SNAPSHOT_BYTES = 1000000;
    public static final int MAX_LOG_LINES = 1024;
    public static final int MAX_DECISIONS = 8192;
    private static final Gson GSON = new Gson();

    public int schemaVersion = SCHEMA_VERSION;
    public long epoch;
    public String programId = "";
    // 派生态
    public String inkState = "";
    // 权威态
    public Map<String, JsonPrimitive> variables = new LinkedHashMap<>();
    public Map<String, NodeProgress> nodes = new LinkedHashMap<>();
    // 服务端持久锁存态
    public Set<String> revealedNodes = new LinkedHashSet<>();
    public Set<String> unlockedNodes = new LinkedHashSet<>();

    public record Line(String id, String speaker, String text, int delay, boolean option, boolean reply) {

        public static final int UNSET_DELAY = -1;

        public String prefix() {
            return speaker.isBlank() ? "" : "<" + speaker + "> ";
        }
    }

    public static final class NodeProgress {

        public String entry = "";
        public List<String> decisions = new ArrayList<>();
        public boolean finished;
        public List<Line> log = new ArrayList<>();
        public Playback playback = new Playback();
    }

    public static final class Playback {

        public boolean typing;
        public int typed;
        public int delay;
        public Line pendingLine;
        public boolean held;
    }

    static Progress fromJson(String json) {
        if (json == null || json.isBlank()) {
            return new Progress();
        }
        if (json.length() > MAX_JSON_BYTES) {
            throw new IllegalArgumentException("Story snapshot is too large");
        }
        Progress progress = GSON.fromJson(json, Progress.class);
        if (progress == null
                || progress.schemaVersion != SCHEMA_VERSION
                || progress.epoch < 0
                || progress.programId == null
                || progress.inkState == null
                || progress.variables == null
                || progress.nodes == null
                || progress.revealedNodes == null
                || progress.unlockedNodes == null
                || progress.variables.size() > 256
                || progress.nodes.size() > 128
                || progress.revealedNodes.size() > 128
                || progress.unlockedNodes.size() > 128
                || !progress.programId.isEmpty() && !progress.programId.matches("[0-9a-f]{64}")) {
            throw new IllegalArgumentException("Invalid story snapshot");
        }
        validateNodeIdSet(progress.revealedNodes);
        validateNodeIdSet(progress.unlockedNodes);
        progress.revealedNodes.addAll(progress.unlockedNodes);
        for (Map.Entry<String, JsonPrimitive> entry : progress.variables.entrySet()) {
            JsonPrimitive value = entry.getValue();
            if (entry.getKey().isBlank()
                    || entry.getKey().length() > 256
                    || value == null
                    || value.isNumber() && !Double.isFinite(value.getAsDouble())) {
                throw new IllegalArgumentException("Invalid story variable: " + entry.getKey());
            }
        }
        for (Map.Entry<String, NodeProgress> entry : progress.nodes.entrySet()) {
            NodeProgress node = entry.getValue();
            if (entry.getKey().isBlank()
                    || entry.getKey().length() > 256
                    || node == null
                    || node.entry == null
                    || node.entry.isBlank()
                    || node.entry.length() > 256
                    || node.decisions == null
                    || node.decisions.size() > MAX_DECISIONS
                    || node.decisions.stream()
                            .anyMatch(decision -> decision == null || decision.isBlank() || decision.length() > 256)
                    || node.log == null
                    || node.log.size() > MAX_LOG_LINES) {
                throw new IllegalArgumentException("Invalid story node progress: " + entry.getKey());
            }
            node.playback = node.playback == null ? new Playback() : node.playback;
            for (Line line : node.log) {
                validate(line);
            }
            Playback playback = node.playback;
            if (playback.delay < 0
                    || playback.delay > 60000
                    || playback.typed < 0
                    || playback.typed > 17000
                    || playback.pendingLine != null && playback.typing
                    || playback.pendingLine == null && playback.held) {
                throw new IllegalArgumentException("Invalid story playback state: " + entry.getKey());
            }
            if (playback.pendingLine != null) {
                validate(playback.pendingLine);
            }
        }
        if (!progress.inkState.isEmpty()) {
            JsonObject state = JsonParser.parseString(progress.inkState).getAsJsonObject();
            if (!state.has("flows")
                    || !state.get("flows").isJsonObject()
                    || !state.has("visitCounts")
                    || !state.get("visitCounts").isJsonObject()
                    || !state.has("turnIndices")
                    || !state.get("turnIndices").isJsonObject()
                    || !state.has("currentFlowName")
                    || !state.get("currentFlowName").isJsonPrimitive()
                    || !state.getAsJsonObject("flows")
                            .has(state.get("currentFlowName").getAsString())
                    || !state.getAsJsonObject("flows").has("DEFAULT_FLOW")
                    || !state.has("inkSaveVersion")) {
                throw new IllegalArgumentException("Invalid Ink snapshot");
            }
        }
        return progress;
    }

    private static void validateNodeIdSet(Set<String> ids) {
        for (String id : ids) {
            if (id == null || id.isBlank() || id.length() > 256) {
                throw new IllegalArgumentException("Invalid story lock node id: " + id);
            }
        }
    }

    public static void validate(Line line) {
        if (line == null
                || line.id() == null
                || line.speaker() == null
                || line.text() == null
                || line.id().isBlank()
                || line.id().length() > 256
                || line.speaker().length() > 256
                || line.text().length() > 16384
                || line.delay() < Line.UNSET_DELAY
                || line.delay() > 60000) {
            throw new IllegalArgumentException("Invalid story line");
        }
    }

    public String toJson() {
        return GSON.toJson(this);
    }

    public byte[] compress() throws IOException {
        byte[] json = toJson().getBytes(StandardCharsets.UTF_8);
        if (json.length > MAX_JSON_BYTES) {
            throw new IOException("Story snapshot exceeds 1 MiB");
        }
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (GZIPOutputStream gzip = new GZIPOutputStream(output)) {
            gzip.write(json);
        }
        if (output.size() > MAX_SNAPSHOT_BYTES) {
            throw new IOException("Compressed story snapshot exceeds the network limit");
        }
        return output.toByteArray();
    }

    public static Progress decompress(byte[] bytes) throws IOException {
        if (bytes.length > MAX_SNAPSHOT_BYTES) {
            throw new IOException("Story packet is too large");
        }
        try (GZIPInputStream gzip = new GZIPInputStream(new ByteArrayInputStream(bytes))) {
            byte[] json = gzip.readNBytes(MAX_JSON_BYTES + 1);
            if (json.length > MAX_JSON_BYTES) {
                throw new IOException("Decompressed story snapshot exceeds 1 MiB");
            }
            return fromJson(new String(json, StandardCharsets.UTF_8));
        }
    }

    public boolean resetNode(String id) {
        boolean removed = nodes.remove(id) != null;
        removed |= revealedNodes.remove(id);
        removed |= unlockedNodes.remove(id);
        if (!removed) {
            return false;
        }
        inkState = "";
        return true;
    }
}
