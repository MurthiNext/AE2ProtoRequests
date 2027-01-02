package com.murthinext.ae2pr.item.proto_terminal.story.model;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.item.proto_terminal.story.runtime.CompiledInkInspector;
import com.murthinext.ae2pr.item.proto_terminal.story.runtime.StoryFunction;
import com.murthinext.ae2pr.item.proto_terminal.story.runtime.StoryFunctionCall;
import com.murthinext.ae2pr.item.proto_terminal.story.runtime.StoryFunctions;
import com.murthinext.ae2pr.story.dsl.compiled.CompiledInkValidator;
import com.murthinext.ae2pr.story.dsl.compiled.ExternalCallScanner;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collections;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * 剧情包资源读取、覆盖合并、编译校验与 SHA-256 摘要计算。
 */
final class StoryPackLoader {

    private static final String STORY_ROOT = "story";
    private static final String BUILTIN_PREFIX = "assets/" + ae2pr.MODID + "/" + STORY_ROOT + "/";
    private static final String MANIFEST_RESOURCE = BUILTIN_PREFIX + "manifest.json";
    private static final int MAX_DOCUMENT_CHARS = 65536;
    private static final Pattern LANGUAGE_NAME = Pattern.compile("[a-z0-9_]+");
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    private static final class RawPack {
        final Map<String, JsonObject> nodes = new TreeMap<>();
        final Map<String, String> programs = new TreeMap<>();
        final Map<String, Map<String, String>> translations = new TreeMap<>();
        final Map<String, Map<String, String>> documents = new TreeMap<>();
    }

    private StoryPackLoader() {}

    static StoryPack loadBuiltIn() throws IOException {
        return compile(loadBuiltInRaw());
    }

    static StoryPack loadServer(ResourceManager dataResources) throws IOException {
        RawPack raw = loadBuiltInRaw();
        applyResourceOverlay(raw, dataResources, true);
        return compile(raw);
    }

    static StoryPack loadClient(ResourceManager clientResources) throws IOException {
        RawPack raw = new RawPack();
        applyResourceOverlay(raw, clientResources, false);
        return compile(raw);
    }

    private static RawPack loadBuiltInRaw() throws IOException {
        ClassLoader loader = StoryPackLoader.class.getClassLoader();
        JsonObject manifest;
        try (InputStream stream = loader.getResourceAsStream(MANIFEST_RESOURCE)) {
            if (stream == null) {
                throw new IOException(
                        "Missing built-in story manifest: " + MANIFEST_RESOURCE + " (run compileStories first)");
            }
            try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                manifest = JsonParser.parseReader(reader).getAsJsonObject();
            }
        }
        RawPack result = new RawPack();
        JsonArray nodes = manifest.getAsJsonArray("nodes");
        if (nodes == null || nodes.isEmpty()) {
            throw new IOException("Built-in story manifest contains no nodes");
        }
        for (JsonElement nodeElement : nodes) {
            String nodeKey = nodeElement.getAsString();
            String nodePath = BUILTIN_PREFIX + "nodes/" + nodeKey + ".json";
            JsonObject nodeJson = readClasspathJson(loader, nodePath).getAsJsonObject();
            result.nodes.put(ae2pr.MODID + ":" + nodeKey, nodeJson);
        }
        JsonArray langs = manifest.getAsJsonArray("langs");
        if (langs != null) {
            for (JsonElement langElement : langs) {
                String langName = langElement.getAsString();
                validateLanguageName(langName);
                String langPath = BUILTIN_PREFIX + "lang/" + langName + ".json";
                JsonObject langJson = readClasspathJson(loader, langPath).getAsJsonObject();
                result.translations.put(langName, parseTranslations(langJson, langPath));
            }
        }
        JsonObject documentsObj = manifest.getAsJsonObject("documents");
        if (documentsObj != null) {
            for (Map.Entry<String, JsonElement> entry : documentsObj.entrySet()) {
                String langName = entry.getKey();
                validateLanguageName(langName);
                Map<String, String> langDocs = result.documents.computeIfAbsent(langName, k -> new TreeMap<>());
                for (JsonElement docElement : entry.getValue().getAsJsonArray()) {
                    String relativePath = docElement.getAsString();
                    String docKey = stripDocumentExtension(relativePath);
                    if (docKey == null) {
                        throw new IOException("Unsupported built-in story document file: " + relativePath);
                    }
                    String docPath = BUILTIN_PREFIX + "content/" + langName + "/" + relativePath;
                    langDocs.put(docKey, readClasspathText(loader, docPath));
                }
            }
        }
        JsonObject languagesObj = manifest.getAsJsonObject("languages");
        if (languagesObj == null || languagesObj.size() == 0) {
            throw new IOException("Built-in story manifest contains no languages");
        }
        for (Map.Entry<String, JsonElement> entry : languagesObj.entrySet()) {
            String langName = entry.getKey();
            validateLanguageName(langName);
            String programPath = BUILTIN_PREFIX + "content/" + langName + "/main.ink.json";
            result.programs.put(langName, canonicalJson(readClasspathJson(loader, programPath)));
        }
        return result;
    }

    private static JsonElement readClasspathJson(ClassLoader loader, String resourcePath) throws IOException {
        try (InputStream stream = loader.getResourceAsStream(resourcePath)) {
            if (stream == null) {
                throw new IOException("Missing built-in story resource: " + resourcePath);
            }
            try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                return JsonParser.parseReader(reader);
            }
        }
    }

    private static String readClasspathText(ClassLoader loader, String resourcePath) throws IOException {
        try (InputStream stream = loader.getResourceAsStream(resourcePath)) {
            if (stream == null) {
                throw new IOException("Missing built-in story document: " + resourcePath);
            }
            return normalizeDocumentText(new String(stream.readAllBytes(), StandardCharsets.UTF_8), resourcePath);
        }
    }

    private static void applyResourceOverlay(RawPack target, ResourceManager resources, boolean allowReplaceMarker)
            throws IOException {
        Map<ResourceLocation, Resource> found = resources.listResources(
                STORY_ROOT,
                location ->
                        ae2pr.MODID.equals(location.getNamespace()) && isSupportedStoryResource(location.getPath()));

        if (allowReplaceMarker) {
            for (Map.Entry<ResourceLocation, Resource> entry : found.entrySet()) {
                String sub = stripStoryRoot(entry.getKey().getPath());
                if (sub == null) {
                    continue;
                }
                if ("nodes/replace.json".equals(sub)) {
                    if (isReplaceMarker(entry.getValue())) {
                        target.nodes.clear();
                    }
                } else if (sub.startsWith("content/") && sub.endsWith("/replace.json")) {
                    String langName = sub.substring("content/".length(), sub.length() - "/replace.json".length());
                    if (!langName.contains("/")) {
                        validateLanguageName(langName);
                        if (isReplaceMarker(entry.getValue())) {
                            target.programs.remove(langName);
                            target.documents.remove(langName);
                        }
                    }
                }
            }
        }

        for (Map.Entry<ResourceLocation, Resource> entry : found.entrySet()) {
            String sub = stripStoryRoot(entry.getKey().getPath());
            if (sub == null || "manifest.json".equals(sub) || sub.endsWith("/replace.json")) {
                continue;
            }
            if (sub.startsWith("nodes/") && sub.endsWith(".json")) {
                String nodeKey = sub.substring("nodes/".length(), sub.length() - 5);
                if (nodeKey.isBlank()) {
                    continue;
                }
                String nodeId = ae2pr.MODID + ":" + nodeKey;
                try (Reader reader = entry.getValue().openAsReader()) {
                    JsonObject nodeJson = JsonParser.parseReader(reader).getAsJsonObject();
                    if (nodeJson.has("removed") && nodeJson.get("removed").getAsBoolean()) {
                        target.nodes.remove(nodeId);
                    } else {
                        target.nodes.put(nodeId, nodeJson);
                    }
                } catch (RuntimeException exception) {
                    throw new IOException("Invalid story node JSON: " + entry.getKey(), exception);
                }
            } else if (sub.startsWith("lang/") && sub.endsWith(".json")) {
                String langName = sub.substring("lang/".length(), sub.length() - 5);
                if (langName.contains("/")) {
                    continue;
                }
                validateLanguageName(langName);
                try (Reader reader = entry.getValue().openAsReader()) {
                    JsonObject langJson = JsonParser.parseReader(reader).getAsJsonObject();
                    target.translations.put(
                            langName, parseTranslations(langJson, entry.getKey().toString()));
                } catch (RuntimeException exception) {
                    throw new IOException("Invalid story lang JSON: " + entry.getKey(), exception);
                }
            } else if (sub.startsWith("content/") && sub.endsWith("/main.ink.json")) {
                String langName = sub.substring("content/".length(), sub.length() - "/main.ink.json".length());
                if (langName.contains("/")) {
                    continue;
                }
                validateLanguageName(langName);
                try (Reader reader = entry.getValue().openAsReader()) {
                    target.programs.put(langName, canonicalJson(JsonParser.parseReader(reader)));
                } catch (RuntimeException exception) {
                    throw new IOException("Invalid story program JSON: " + entry.getKey(), exception);
                }
            } else if (sub.startsWith("content/")) {
                String rest = sub.substring("content/".length());
                int slash = rest.indexOf('/');
                if (slash <= 0 || slash >= rest.length() - 1) {
                    continue;
                }
                String langName = rest.substring(0, slash);
                String relativePath = rest.substring(slash + 1);
                String docKey = stripDocumentExtension(relativePath);
                if (docKey == null) {
                    continue;
                }
                validateLanguageName(langName);
                try (InputStream stream = entry.getValue().open()) {
                    String content = normalizeDocumentText(
                            new String(stream.readAllBytes(), StandardCharsets.UTF_8),
                            entry.getKey().toString());
                    target.documents
                            .computeIfAbsent(langName, k -> new TreeMap<>())
                            .put(docKey, content);
                } catch (RuntimeException exception) {
                    throw new IOException("Invalid story document: " + entry.getKey(), exception);
                }
            }
        }
    }

    private static boolean isSupportedStoryResource(String path) {
        if (path.endsWith(".json")) {
            return true;
        }
        String sub = stripStoryRoot(path);
        return sub != null && sub.startsWith("content/") && (sub.endsWith(".md") || sub.endsWith(".txt"));
    }

    @Nullable
    private static String stripDocumentExtension(String relativePath) {
        if (relativePath == null || relativePath.contains("..") || relativePath.startsWith("/")) {
            return null;
        }
        if (relativePath.endsWith(".md")) {
            String key = relativePath.substring(0, relativePath.length() - 3);
            return key.isBlank() ? null : key;
        }
        if (relativePath.endsWith(".txt")) {
            String key = relativePath.substring(0, relativePath.length() - 4);
            return key.isBlank() ? null : key;
        }
        return null;
    }

    private static String normalizeDocumentText(String raw, String source) throws IOException {
        String normalized = raw.startsWith("\uFEFF") ? raw.substring(1) : raw;
        normalized = normalized.replace("\r\n", "\n").replace('\r', '\n');
        if (normalized.length() > MAX_DOCUMENT_CHARS) {
            throw new IOException("Story document exceeds size limit: " + source);
        }
        return normalized;
    }

    @Nullable
    private static String stripStoryRoot(String path) {
        return path.startsWith(STORY_ROOT + "/") ? path.substring(STORY_ROOT.length() + 1) : null;
    }

    private static boolean isReplaceMarker(Resource resource) throws IOException {
        try (Reader reader = resource.openAsReader()) {
            JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
            return json.has("replace") && json.get("replace").getAsBoolean();
        }
    }

    private static Map<String, String> parseTranslations(JsonObject json, String source) throws IOException {
        Map<String, String> result = new TreeMap<>();
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            JsonElement value = entry.getValue();
            if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
                throw new IOException("Story lang entry must be a string: " + source + " / " + entry.getKey());
            }
            result.put(entry.getKey(), value.getAsString());
        }
        return Collections.unmodifiableMap(result);
    }

    private static StoryPack compile(RawPack raw) throws IOException {
        if (raw.programs.isEmpty() || raw.programs.size() > StoryDigest.MAX_LANGUAGES) {
            throw new IOException("Story pack must contain 1-" + StoryDigest.MAX_LANGUAGES + " languages");
        }
        if (raw.nodes.isEmpty() || raw.nodes.size() > 128) {
            throw new IOException("Story node directory must contain 1-128 nodes");
        }

        List<StoryPack.NodeDefinition> definitions = NodeLayoutParser.parse(raw.nodes);
        Set<String> nodeIds = new LinkedHashSet<>();
        Set<String> inventoryKeys = new LinkedHashSet<>();
        for (StoryPack.NodeDefinition node : definitions) {
            nodeIds.add(node.id());
            inventoryKeys.addAll(node.visibleWhen().inventoryKeys());
            inventoryKeys.addAll(node.availableWhen().inventoryKeys());
        }
        if (inventoryKeys.size() > 128) {
            throw new IOException("Inventory conditions must not exceed 128 entries");
        }

        Map<String, String> canonicalNodes = new TreeMap<>();
        for (Map.Entry<String, JsonObject> nodeEntry : raw.nodes.entrySet()) {
            canonicalNodes.put(nodeEntry.getKey(), canonicalJson(nodeEntry.getValue()));
        }
        String nodesDigest = computeNodesDigest(canonicalNodes);

        Map<String, StoryPack.LanguagePack> compiled = new TreeMap<>();
        Map<String, String> languageDigests = new TreeMap<>();
        Map<String, Object> defaultVariables = null;

        for (Map.Entry<String, String> entry : raw.programs.entrySet()) {
            String langName = entry.getKey();
            String programJson = entry.getValue();
            if (programJson == null || programJson.isBlank()) {
                throw new IOException("Story language is missing main.ink.json: " + langName);
            }
            ExternalCallScanner.ScanResult scan = ExternalCallScanner.scan(programJson);
            try {
                StoryFunctions.validateCalls(scan.arities());
                CompiledInkValidator.validateProgram(programJson, langName);
            } catch (RuntimeException exception) {
                throw new IOException("Invalid Ink script metadata in language " + langName, exception);
            }

            CompiledInkInspector inspector = CompiledInkInspector.inspect(programJson);
            validateNodes(definitions, nodeIds, raw.documents, inspector, langName);
            if (defaultVariables == null) {
                defaultVariables = inspector.defaultVariables();
            }

            Set<StoryFunctionCall> scriptServerCalls = new LinkedHashSet<>();
            for (ExternalCallScanner.ExternalCall call : scan.staticCalls()) {
                StoryFunctionCall functionCall = new StoryFunctionCall(call.name(), call.args());
                Optional<StoryFunction> fn = StoryFunctions.get(functionCall.name());
                if (fn.isPresent() && fn.get().requiresServer()) {
                    scriptServerCalls.add(functionCall);
                }
            }

            String programId = sha256(programJson);
            Map<String, String> langTranslations = raw.translations.getOrDefault(langName, Map.of());
            Map<String, String> langDocuments = raw.documents.getOrDefault(langName, Map.of());
            String langDigest = computeLanguageDigest(programJson, langTranslations, langDocuments);
            compiled.put(
                    langName,
                    new StoryPack.LanguagePack(
                            langName,
                            programJson,
                            programId,
                            langDigest,
                            List.copyOf(scriptServerCalls),
                            scan.arities()));
            languageDigests.put(langName, langDigest);
        }

        Map<String, Map<String, String>> frozenDocuments = new TreeMap<>();
        for (Map.Entry<String, Map<String, String>> entry : raw.documents.entrySet()) {
            frozenDocuments.put(entry.getKey(), Collections.unmodifiableMap(new TreeMap<>(entry.getValue())));
        }
        String bundleDigest = computeBundleDigest(nodesDigest, raw.translations, frozenDocuments, languageDigests);
        return new StoryPack(
                definitions,
                nodeIds,
                compiled,
                raw.translations,
                frozenDocuments,
                defaultVariables == null ? Map.of() : defaultVariables,
                new StoryDigest(bundleDigest, languageDigests));
    }

    private static void validateNodes(
            List<StoryPack.NodeDefinition> definitions,
            Set<String> nodeIds,
            Map<String, Map<String, String>> documents,
            CompiledInkInspector inspector,
            String langName)
            throws IOException {
        for (StoryPack.NodeDefinition node : definitions) {
            if (node.isDocument()) {
                if (!hasAnyDocument(documents, node.entry())) {
                    throw new IOException("Story document does not exist for node " + node.id() + ": " + node.entry());
                }
            } else if (!inspector.hasEntry(node.entry())) {
                throw new IOException("Story entry does not exist in " + langName + ": " + node.entry());
            }
            try {
                node.visibleWhen().validate(nodeIds, inspector::variable);
                node.availableWhen().validate(nodeIds, inspector::variable);
            } catch (RuntimeException exception) {
                throw new IOException("Invalid story condition in " + node.id() + " (" + langName + ")", exception);
            }
        }
    }

    private static boolean hasAnyDocument(Map<String, Map<String, String>> documents, String docKey) {
        for (Map<String, String> langDocs : documents.values()) {
            if (langDocs.containsKey(docKey)) {
                return true;
            }
        }
        return false;
    }

    private static void validateLanguageName(String langName) throws IOException {
        if (langName == null
                || langName.length() > 64
                || !LANGUAGE_NAME.matcher(langName).matches()) {
            throw new IOException("Invalid story language directory name: " + langName);
        }
    }

    private static String computeNodesDigest(Map<String, String> canonicalNodes) {
        StringBuilder payload = new StringBuilder();
        for (Map.Entry<String, String> entry : canonicalNodes.entrySet()) {
            payload.append("node:")
                    .append(entry.getKey())
                    .append('\n')
                    .append(entry.getValue())
                    .append('\n');
        }
        return sha256(payload.toString());
    }

    private static String computeLanguageDigest(
            String canonicalProgram, Map<String, String> translations, Map<String, String> documents) {
        StringBuilder payload = new StringBuilder();
        payload.append("program\n").append(canonicalProgram).append('\n');
        for (Map.Entry<String, String> entry : translations.entrySet()) {
            payload.append("lang:")
                    .append(entry.getKey())
                    .append('=')
                    .append(entry.getValue())
                    .append('\n');
        }
        for (Map.Entry<String, String> entry : documents.entrySet()) {
            payload.append("doc:")
                    .append(entry.getKey())
                    .append('=')
                    .append(sha256(entry.getValue()))
                    .append('\n');
        }
        return sha256(payload.toString());
    }

    private static String computeBundleDigest(
            String nodesDigest,
            Map<String, Map<String, String>> allTranslations,
            Map<String, Map<String, String>> allDocuments,
            Map<String, String> languageDigests) {
        StringBuilder payload = new StringBuilder();
        payload.append("nodes=").append(nodesDigest).append('\n');
        for (Map.Entry<String, Map<String, String>> langEntry : allTranslations.entrySet()) {
            payload.append("translation_file=").append(langEntry.getKey()).append('\n');
            for (Map.Entry<String, String> kv : langEntry.getValue().entrySet()) {
                payload.append(kv.getKey()).append('=').append(kv.getValue()).append('\n');
            }
        }
        for (Map.Entry<String, Map<String, String>> langEntry : allDocuments.entrySet()) {
            payload.append("document_lang=").append(langEntry.getKey()).append('\n');
            for (Map.Entry<String, String> kv : langEntry.getValue().entrySet()) {
                payload.append(kv.getKey())
                        .append('=')
                        .append(sha256(kv.getValue()))
                        .append('\n');
            }
        }
        for (Map.Entry<String, String> entry : languageDigests.entrySet()) {
            payload.append(entry.getKey()).append('=').append(entry.getValue()).append('\n');
        }
        return sha256(payload.toString());
    }

    private static String canonicalJson(JsonElement element) {
        StringBuilder out = new StringBuilder();
        writeCanonicalJson(out, element);
        return out.toString();
    }

    private static void writeCanonicalJson(StringBuilder out, JsonElement element) {
        if (element == null || element.isJsonNull()) {
            out.append("null");
        } else if (element.isJsonPrimitive()) {
            out.append(GSON.toJson(element));
        } else if (element.isJsonArray()) {
            JsonArray array = element.getAsJsonArray();
            out.append('[');
            for (int i = 0; i < array.size(); i++) {
                if (i > 0) {
                    out.append(',');
                }
                writeCanonicalJson(out, array.get(i));
            }
            out.append(']');
        } else if (element.isJsonObject()) {
            JsonObject object = element.getAsJsonObject();
            Map<String, JsonElement> sorted = new TreeMap<>();
            for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
                sorted.put(entry.getKey(), entry.getValue());
            }
            out.append('{');
            boolean first = true;
            for (Map.Entry<String, JsonElement> entry : sorted.entrySet()) {
                if (!first) {
                    out.append(',');
                }
                first = false;
                out.append(GSON.toJson(entry.getKey())).append(':');
                writeCanonicalJson(out, entry.getValue());
            }
            out.append('}');
        }
    }

    private static String sha256(String text) {
        try {
            return HexFormat.of()
                    .formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
