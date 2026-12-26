package com.murthinext.ae2pr.item.proto_terminal.story;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.item.proto_terminal.story.runtime.ExternalCallScanner;
import com.murthinext.ae2pr.item.proto_terminal.story.runtime.StoryFunction;
import com.murthinext.ae2pr.item.proto_terminal.story.runtime.StoryFunctionCall;
import com.murthinext.ae2pr.item.proto_terminal.story.runtime.StoryFunctions;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import javax.annotation.Nullable;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.GsonHelper;

/**
 * 统一的剧情包加载、规范化与摘要校验仓库。
 *
 * <p>目录结构为 {@code story/nodes/*.json}（通用节点）、{@code story/lang/<lang>.json}（节点翻译）
 * 与 {@code story/content/<lang>/main.ink.json}（各语言编译后 Ink 脚本）。
 */
public final class StoryPack {

    private static final String STORY_ROOT = "story";
    private static final String BUILTIN_PREFIX = "assets/" + ae2pr.MODID + "/" + STORY_ROOT + "/";
    private static final String MANIFEST_RESOURCE = BUILTIN_PREFIX + "manifest.json";
    private static final Pattern LANGUAGE_NAME = Pattern.compile("[a-z0-9_]+");
    private static final int MAX_LANGUAGES = 64;
    private static final int MAX_DIGEST_LENGTH = 64;
    private static final int STEP_X = 168;
    private static final int STEP_Y = 70;
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    private static volatile StoryPack serverPack;
    private static volatile StoryPack clientPack;
    private static volatile String lastClientError;

    public record Digest(String bundleDigest, Map<String, String> languageDigests) {

        public static final Digest INVALID = new Digest("invalid", Map.of());

        public Digest {
            bundleDigest = bundleDigest == null ? "" : bundleDigest;
            languageDigests = Collections.unmodifiableMap(new TreeMap<>(languageDigests));
        }

        public boolean isValid() {
            return bundleDigest.matches("[0-9a-f]{64}") && !languageDigests.isEmpty();
        }

        public boolean matches(Digest other) {
            return other != null
                    && isValid()
                    && other.isValid()
                    && bundleDigest.equals(other.bundleDigest)
                    && languageDigests.equals(other.languageDigests);
        }

        public String shortHash() {
            return bundleDigest.length() > 8 ? bundleDigest.substring(0, 8) : bundleDigest;
        }

        public String describeDifference(Digest other) {
            if (other == null || !other.isValid()) {
                return "remote story pack is missing or invalid";
            }
            if (!isValid()) {
                return "local story pack is missing or invalid";
            }
            List<String> missing = new ArrayList<>();
            List<String> extra = new ArrayList<>();
            List<String> mismatched = new ArrayList<>();
            for (Map.Entry<String, String> entry : languageDigests.entrySet()) {
                String remote = other.languageDigests.get(entry.getKey());
                if (remote == null) {
                    missing.add(entry.getKey());
                } else if (!entry.getValue().equals(remote)) {
                    mismatched.add(entry.getKey());
                }
            }
            for (String lang : other.languageDigests.keySet()) {
                if (!languageDigests.containsKey(lang)) {
                    extra.add(lang);
                }
            }
            List<String> parts = new ArrayList<>();
            if (!missing.isEmpty()) {
                parts.add("missing=" + missing);
            }
            if (!extra.isEmpty()) {
                parts.add("extra=" + extra);
            }
            if (!mismatched.isEmpty()) {
                parts.add("mismatched=" + mismatched);
            }
            if (parts.isEmpty() && !bundleDigest.equals(other.bundleDigest)) {
                parts.add("bundleDigest=" + shortHash() + " vs " + other.shortHash());
            }
            return parts.isEmpty() ? "identical" : String.join(", ", parts);
        }

        public void write(FriendlyByteBuf buffer) {
            buffer.writeUtf(bundleDigest, MAX_DIGEST_LENGTH);
            int count = Math.min(languageDigests.size(), MAX_LANGUAGES);
            buffer.writeVarInt(count);
            int written = 0;
            for (Map.Entry<String, String> entry : languageDigests.entrySet()) {
                if (written++ >= count) {
                    break;
                }
                buffer.writeUtf(entry.getKey(), 64);
                buffer.writeUtf(entry.getValue(), MAX_DIGEST_LENGTH);
            }
        }

        public static Digest read(FriendlyByteBuf buffer) {
            String bundle = buffer.readUtf(MAX_DIGEST_LENGTH);
            int count = Math.min(Math.max(buffer.readVarInt(), 0), MAX_LANGUAGES);
            Map<String, String> langs = new TreeMap<>();
            for (int i = 0; i < count; i++) {
                String lang = buffer.readUtf(64);
                String hash = buffer.readUtf(MAX_DIGEST_LENGTH);
                langs.put(lang, hash);
            }
            return new Digest(bundle, langs);
        }
    }

    public record NodeDefinition(
            String id,
            String entry,
            int depth,
            List<String> links,
            int x,
            int y,
            String titleKey,
            Condition visibleWhen,
            Condition availableWhen,
            String lockedTipKey,
            @Nullable ResourceLocation image,
            int imageWidth,
            int imageHeight) {}

    public record LanguagePack(
            String language,
            String program,
            String programId,
            String digest,
            List<StoryFunctionCall> scriptServerCalls,
            Map<String, Integer> externalArities) {}

    private record Layout(Integer x, Integer y, String relativeTo, int dx, int dy) {}

    private record Placed(int x, int y, int depth) {}

    private static final class RawPack {
        final Map<String, JsonObject> nodes = new TreeMap<>();
        final Map<String, String> programs = new TreeMap<>();
        final Map<String, Map<String, String>> translations = new TreeMap<>();
    }

    private final List<NodeDefinition> nodeDefinitions;
    private final Set<String> nodeIds;
    private final Map<String, LanguagePack> languages;
    private final Map<String, Map<String, String>> translations;
    private final Map<String, Object> defaultVariables;
    private final Digest digest;

    private StoryPack(
            List<NodeDefinition> nodeDefinitions,
            Set<String> nodeIds,
            Map<String, LanguagePack> languages,
            Map<String, Map<String, String>> translations,
            Map<String, Object> defaultVariables,
            Digest digest) {
        this.nodeDefinitions = List.copyOf(nodeDefinitions);
        this.nodeIds = Collections.unmodifiableSet(new LinkedHashSet<>(nodeIds));
        this.languages = Collections.unmodifiableMap(new TreeMap<>(languages));
        this.translations = Collections.unmodifiableMap(new TreeMap<>(translations));
        this.defaultVariables = Collections.unmodifiableMap(new LinkedHashMap<>(defaultVariables));
        this.digest = digest;
    }

    public Digest digest() {
        return digest;
    }

    public List<NodeDefinition> nodeDefinitions() {
        return nodeDefinitions;
    }

    public Set<String> nodeIds() {
        return nodeIds;
    }

    public Map<String, LanguagePack> languages() {
        return languages;
    }

    public Optional<LanguagePack> language(String code) {
        return Optional.ofNullable(languages.get(code));
    }

    public Object defaultVariable(String name) {
        return defaultVariables.get(name);
    }

    public LanguagePack selectLanguage(String selectedLanguage) throws IOException {
        if (selectedLanguage != null && languages.containsKey(selectedLanguage)) {
            return languages.get(selectedLanguage);
        }
        for (String fallback : List.of("en_us", "zh_cn")) {
            if (languages.containsKey(fallback)) {
                return languages.get(fallback);
            }
        }
        if (!languages.isEmpty()) {
            return languages.values().iterator().next();
        }
        throw new IOException("No compiled Ink story found, run compileStories first");
    }

    public Component resolveTitle(String language, NodeDefinition node) {
        String nodeKey = stripNamespace(node.id());
        if (!node.titleKey().isBlank()) {
            String translated = lookupTranslation(language, node.titleKey());
            return Component.literal(translated != null ? translated : node.titleKey());
        }
        for (String candidate : List.of(nodeKey + ".title", node.id() + ".title", nodeKey, node.id())) {
            String translated = lookupTranslation(language, candidate);
            if (translated != null) {
                return Component.literal(translated);
            }
        }
        return Component.literal(node.entry());
    }

    @Nullable
    public Component resolveLockedTip(String language, NodeDefinition node) {
        if (!node.lockedTipKey().isBlank()) {
            String translated = lookupTranslation(language, node.lockedTipKey());
            return translated != null ? Component.literal(translated) : Component.translatable(node.lockedTipKey());
        }
        String nodeKey = stripNamespace(node.id());
        for (String candidate : List.of(nodeKey + ".locked_tip", node.id() + ".locked_tip")) {
            String translated = lookupTranslation(language, candidate);
            if (translated != null) {
                return Component.literal(translated);
            }
        }
        return null;
    }

    @Nullable
    private String lookupTranslation(String selectedLanguage, String key) {
        if (selectedLanguage != null) {
            Map<String, String> preferred = translations.get(selectedLanguage);
            if (preferred != null && preferred.containsKey(key)) {
                return preferred.get(key);
            }
        }
        for (String fallback : List.of("en_us", "zh_cn")) {
            Map<String, String> table = translations.get(fallback);
            if (table != null && table.containsKey(key)) {
                return table.get(key);
            }
        }
        for (Map<String, String> table : translations.values()) {
            if (table.containsKey(key)) {
                return table.get(key);
            }
        }
        return null;
    }

    private static String stripNamespace(String nodeId) {
        int colon = nodeId.indexOf(':');
        return colon >= 0 ? nodeId.substring(colon + 1) : nodeId;
    }

    public boolean isValidProgramId(String programId) {
        if (programId == null || programId.isEmpty()) {
            return true;
        }
        for (LanguagePack lang : languages.values()) {
            if (lang.programId().equals(programId)) {
                return true;
            }
        }
        return false;
    }

    public boolean hasNode(String nodeId) {
        return nodeIds.contains(nodeId);
    }

    public static StoryPack server() {
        StoryPack current = serverPack;
        if (current != null) {
            return current;
        }
        try {
            StoryPack builtIn = loadBuiltIn();
            serverPack = builtIn;
            return builtIn;
        } catch (IOException exception) {
            throw new IllegalStateException("Failed to load built-in story pack", exception);
        }
    }

    public static StoryPack reloadServer(ResourceManager dataResources) throws IOException {
        StoryPack pack = loadServer(dataResources);
        installServer(pack);
        return pack;
    }

    public static void installServer(StoryPack pack) {
        serverPack = pack;
        ae2pr.LOGGER.info(
                "Loaded server story pack: {} node(s), {} language(s), digest {}",
                pack.nodeDefinitions().size(),
                pack.languages().size(),
                pack.digest().shortHash());
    }

    public static void clearServer() {
        serverPack = null;
    }

    public static StoryPack client() {
        return clientPack;
    }

    public static Digest clientDigest() {
        StoryPack pack = clientPack;
        return pack == null ? Digest.INVALID : pack.digest();
    }

    public static String lastClientError() {
        return lastClientError;
    }

    public static StoryPack clientOrLoad(ResourceManager clientResources) throws IOException {
        StoryPack current = clientPack;
        if (current != null) {
            return current;
        }
        StoryPack loaded = loadClient(clientResources);
        clientPack = loaded;
        lastClientError = null;
        return loaded;
    }

    public static StoryPack reloadClient(ResourceManager clientResources) {
        try {
            StoryPack loaded = loadClient(clientResources);
            clientPack = loaded;
            lastClientError = null;
            ae2pr.LOGGER.info(
                    "Loaded client story pack: {} node(s), {} language(s), digest {}",
                    loaded.nodeDefinitions().size(),
                    loaded.languages().size(),
                    loaded.digest().shortHash());
            return loaded;
        } catch (IOException | RuntimeException exception) {
            clientPack = null;
            lastClientError = exception.getMessage();
            ae2pr.LOGGER.error("Failed to load client story pack", exception);
            return null;
        }
    }

    public static StoryPack loadBuiltIn() throws IOException {
        RawPack raw = loadBuiltInRaw();
        return compilePack(raw);
    }

    public static StoryPack loadServer(ResourceManager dataResources) throws IOException {
        RawPack raw = loadBuiltInRaw();
        applyResourceOverlay(raw, dataResources, true);
        return compilePack(raw);
    }

    public static StoryPack loadClient(ResourceManager clientResources) throws IOException {
        RawPack raw = new RawPack();
        applyResourceOverlay(raw, clientResources, false);
        return compilePack(raw);
    }

    private static RawPack loadBuiltInRaw() throws IOException {
        ClassLoader loader = StoryPack.class.getClassLoader();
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

    private static void applyResourceOverlay(
            RawPack target, ResourceManager resources, boolean allowReplaceMarker) throws IOException {
        Map<ResourceLocation, Resource> found = resources.listResources(
                STORY_ROOT,
                location -> ae2pr.MODID.equals(location.getNamespace())
                        && location.getPath().endsWith(".json"));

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
                    target.translations.put(langName, parseTranslations(langJson, entry.getKey().toString()));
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
            }
        }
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

    private static StoryPack compilePack(RawPack raw) throws IOException {
        if (raw.programs.isEmpty() || raw.programs.size() > MAX_LANGUAGES) {
            throw new IOException("Story pack must contain 1-" + MAX_LANGUAGES + " languages");
        }
        if (raw.nodes.isEmpty() || raw.nodes.size() > 128) {
            throw new IOException("Story node directory must contain 1-128 nodes");
        }

        List<NodeDefinition> definitions = parseNodeDefinitions(raw.nodes);
        Set<String> nodeIds = new LinkedHashSet<>();
        Set<String> inventoryKeys = new LinkedHashSet<>();
        for (NodeDefinition node : definitions) {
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

        Map<String, LanguagePack> compiled = new TreeMap<>();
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
            } catch (RuntimeException exception) {
                throw new IOException("Invalid Ink external functions in language " + langName, exception);
            }

            Progress validationProgress = new Progress();
            Runner runner = new Runner(programJson, validationProgress, "?");
            validateNodesAgainstRunner(definitions, nodeIds, runner, langName);
            if (defaultVariables == null) {
                defaultVariables = extractDefaultVariables(validationProgress);
            }

            Set<StoryFunctionCall> scriptServerCalls = new LinkedHashSet<>();
            for (StoryFunctionCall call : scan.staticCalls()) {
                Optional<StoryFunction> fn = StoryFunctions.get(call.name());
                if (fn.isPresent() && fn.get().requiresServer()) {
                    scriptServerCalls.add(call);
                }
            }

            String programId = sha256(programJson);
            Map<String, String> langTranslations = raw.translations.getOrDefault(langName, Map.of());
            String langDigest = computeLanguageDigest(programJson, langTranslations);
            LanguagePack languagePack = new LanguagePack(
                    langName,
                    programJson,
                    programId,
                    langDigest,
                    List.copyOf(scriptServerCalls),
                    scan.arities());
            compiled.put(langName, languagePack);
            languageDigests.put(langName, langDigest);
        }

        String bundleDigest = computeBundleDigest(nodesDigest, raw.translations, languageDigests);
        return new StoryPack(
                definitions,
                nodeIds,
                compiled,
                raw.translations,
                defaultVariables == null ? Map.of() : defaultVariables,
                new Digest(bundleDigest, languageDigests));
    }

    private static Map<String, Object> extractDefaultVariables(Progress progress) {
        Map<String, Object> defaults = new LinkedHashMap<>();
        for (Map.Entry<String, JsonPrimitive> entry : progress.variables.entrySet()) {
            Object value = Runner.primitiveValue(entry.getValue());
            if (value != null) {
                defaults.put(entry.getKey(), value);
            }
        }
        return defaults;
    }

    private static List<NodeDefinition> parseNodeDefinitions(Map<String, JsonObject> rawNodes) throws IOException {
        Map<String, NodeDefinition> definitions = new LinkedHashMap<>();
        Map<String, Layout> layouts = new HashMap<>();
        for (Map.Entry<String, JsonObject> entry : rawNodes.entrySet()) {
            String id = entry.getKey();
            JsonObject json = entry.getValue();
            try {
                String knot = GsonHelper.getAsString(json, "entry");
                if (id.length() > 256 || knot.isBlank() || knot.length() > 256) {
                    throw new IllegalArgumentException("Invalid story node entry: " + knot);
                }
                List<String> links = new ArrayList<>();
                if (json.has("links")) {
                    for (JsonElement link : json.getAsJsonArray("links")) {
                        links.add(link.getAsString());
                    }
                }
                ResourceLocation image =
                        json.has("image") ? ResourceLocation.parse(GsonHelper.getAsString(json, "image")) : null;
                int imageWidth = GsonHelper.getAsInt(json, "image_width", 256);
                int imageHeight = GsonHelper.getAsInt(json, "image_height", 256);
                if (imageWidth < 1 || imageWidth > 4096 || imageHeight < 1 || imageHeight > 4096) {
                    throw new IllegalArgumentException("Invalid story image size");
                }
                definitions.put(
                        id,
                        new NodeDefinition(
                                id,
                                knot,
                                0,
                                List.copyOf(links),
                                0,
                                0,
                                GsonHelper.getAsString(json, "title", ""),
                                Condition.parse(json.get("visible_when")),
                                Condition.parse(json.get("available_when")),
                                GsonHelper.getAsString(json, "locked_tip", ""),
                                image,
                                imageWidth,
                                imageHeight));
                layouts.put(id, parseLayout(GsonHelper.getAsJsonObject(json, "layout", new JsonObject())));
            } catch (RuntimeException exception) {
                throw new IOException("Invalid story node: " + id, exception);
            }
        }
        Map<String, Placed> positions = new HashMap<>();
        List<NodeDefinition> resolved = new ArrayList<>(definitions.size());
        for (NodeDefinition node : definitions.values()) {
            for (String link : node.links()) {
                if (link.equals(node.id()) || !definitions.containsKey(link)) {
                    throw new IOException("Invalid story link reference: " + node.id() + " -> " + link);
                }
            }
            Placed placed = resolveLayout(node.id(), layouts, positions, new HashSet<>());
            resolved.add(new NodeDefinition(
                    node.id(),
                    node.entry(),
                    placed.depth(),
                    node.links(),
                    placed.x(),
                    placed.y(),
                    node.titleKey(),
                    node.visibleWhen(),
                    node.availableWhen(),
                    node.lockedTipKey(),
                    node.image(),
                    node.imageWidth(),
                    node.imageHeight()));
        }
        resolved.sort(Comparator.comparingInt(NodeDefinition::x)
                .thenComparingInt(NodeDefinition::depth)
                .thenComparingInt(NodeDefinition::y)
                .thenComparing(NodeDefinition::id));
        return List.copyOf(resolved);
    }

    private static void validateNodesAgainstRunner(
            List<NodeDefinition> definitions, Set<String> nodeIds, Runner runner, String langName) throws IOException {
        for (NodeDefinition node : definitions) {
            if (!runner.hasEntry(node.entry())) {
                throw new IOException("Story entry does not exist in " + langName + ": " + node.entry());
            }
            try {
                node.visibleWhen().validate(nodeIds, runner);
                node.availableWhen().validate(nodeIds, runner);
            } catch (RuntimeException exception) {
                throw new IOException("Invalid story condition in " + node.id() + " (" + langName + ")", exception);
            }
        }
    }

    private static Layout parseLayout(JsonObject json) {
        Integer x = json.has("x") ? GsonHelper.getAsInt(json, "x") : null;
        Integer y = json.has("y") ? GsonHelper.getAsInt(json, "y") : null;
        String relative = GsonHelper.getAsString(json, "relative_to", "");
        if ((x == null) != (y == null) || x != null && !relative.isEmpty()) {
            throw new IllegalArgumentException(
                    "Layout requires both x and y, and cannot combine them with relative_to");
        }
        String anchor = GsonHelper.getAsString(json, "anchor", "center-right");
        int[] direction = switch (anchor) {
            case "up-left" -> new int[] {-1, -1};
            case "up-center" -> new int[] {0, -1};
            case "up-right" -> new int[] {1, -1};
            case "center-left" -> new int[] {-1, 0};
            case "center-right" -> new int[] {1, 0};
            case "down-left" -> new int[] {-1, 1};
            case "down-center" -> new int[] {0, 1};
            case "down-right" -> new int[] {1, 1};
            default -> throw new IllegalArgumentException("Invalid story layout anchor: " + anchor);
        };
        float distanceX = 1;
        float distanceY = 1;
        if (json.has("distance")) {
            JsonArray distance = GsonHelper.getAsJsonArray(json, "distance");
            if (distance.size() != 2) {
                throw new IllegalArgumentException("Layout distance must be [x, y]");
            }
            distanceX = parseDistance(distance.get(0).getAsFloat(), "x");
            distanceY = parseDistance(distance.get(1).getAsFloat(), "y");
        }
        return new Layout(
                x,
                y,
                relative,
                Math.round(direction[0] * STEP_X * distanceX),
                Math.round(direction[1] * STEP_Y * distanceY));
    }

    private static float parseDistance(float distance, String axis) {
        if (!Float.isFinite(distance) || distance < 0.25F || distance > 16) {
            throw new IllegalArgumentException("Layout distance " + axis + " must be between 0.25 and 16");
        }
        return distance;
    }

    private static Placed resolveLayout(
            String id, Map<String, Layout> layouts, Map<String, Placed> positions, Set<String> visiting) {
        if (positions.containsKey(id)) {
            return positions.get(id);
        }
        Layout layout = layouts.get(id);
        if (layout == null || !visiting.add(id)) {
            throw new IllegalArgumentException("Layout reference is missing or cyclic: " + id);
        }
        Placed placed;
        if (layout.x() != null) {
            placed = new Placed(layout.x(), layout.y(), 0);
        } else if (layout.relativeTo().isBlank()) {
            placed = new Placed(42, 140, 0);
        } else {
            Placed parent = resolveLayout(layout.relativeTo(), layouts, positions, visiting);
            placed = new Placed(parent.x() + layout.dx(), parent.y() + layout.dy(), parent.depth() + 1);
        }
        if (Math.abs((long) placed.x()) > 4096 || Math.abs((long) placed.y()) > 4096) {
            throw new IllegalArgumentException("Layout coordinates out of range: " + id);
        }
        visiting.remove(id);
        positions.put(id, placed);
        return placed;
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

    private static String computeLanguageDigest(String canonicalProgram, Map<String, String> translations) {
        StringBuilder payload = new StringBuilder();
        payload.append("program\n").append(canonicalProgram).append('\n');
        for (Map.Entry<String, String> entry : translations.entrySet()) {
            payload.append("lang:")
                    .append(entry.getKey())
                    .append('=')
                    .append(entry.getValue())
                    .append('\n');
        }
        return sha256(payload.toString());
    }

    private static String computeBundleDigest(
            String nodesDigest, Map<String, Map<String, String>> allTranslations, Map<String, String> languageDigests) {
        StringBuilder payload = new StringBuilder();
        payload.append("nodes=").append(nodesDigest).append('\n');
        for (Map.Entry<String, Map<String, String>> langEntry : allTranslations.entrySet()) {
            payload.append("translation_file=").append(langEntry.getKey()).append('\n');
            for (Map.Entry<String, String> kv : langEntry.getValue().entrySet()) {
                payload.append(kv.getKey()).append('=').append(kv.getValue()).append('\n');
            }
        }
        for (Map.Entry<String, String> entry : languageDigests.entrySet()) {
            payload.append(entry.getKey()).append('=').append(entry.getValue()).append('\n');
        }
        return sha256(payload.toString());
    }

    static String canonicalJson(JsonElement element) {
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
