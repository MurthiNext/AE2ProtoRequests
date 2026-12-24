package com.murthinext.ae2pr.item.proto_terminal.story;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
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
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * 统一的剧情包加载、规范化与摘要校验仓库。
 *
 * <p>服务端加载模组内置 {@code assets/ae2pr/story/} 并叠加数据包 {@code data/ae2pr/story/}；
 * 客户端仅从 {@code ae2pr} 命名空间加载 {@code assets/ae2pr/story/}。
 * 两端采用完全相同的规范化摘要算法覆盖每个语言的 {@code main.ink.json} 与全部 {@code nodes/*.json}。
 */
public final class StoryPack {

    private static final String STORY_ROOT = "story";
    private static final String BUILTIN_PREFIX = "assets/" + ae2pr.MODID + "/" + STORY_ROOT + "/";
    private static final String MANIFEST_RESOURCE = BUILTIN_PREFIX + "manifest.json";
    private static final Pattern LANGUAGE_NAME = Pattern.compile("[a-z0-9_]+");
    private static final int MAX_LANGUAGES = 64;
    private static final int MAX_DIGEST_LENGTH = 64;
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

    public record LanguagePack(
            String language,
            String program,
            String programId,
            Map<String, String> nodes,
            String digest,
            Set<String> nodeIds,
            List<String> inventoryKeys,
            List<StoryFunctionCall> serverFunctionCalls,
            Map<String, Integer> externalArities) {}

    private static final class RawLanguage {
        String programJson;
        final Map<String, JsonObject> nodes = new TreeMap<>();
    }

    private final Map<String, LanguagePack> languages;
    private final Digest digest;

    private StoryPack(Map<String, LanguagePack> languages, Digest digest) {
        this.languages = Collections.unmodifiableMap(new TreeMap<>(languages));
        this.digest = digest;
    }

    public Digest digest() {
        return digest;
    }

    public Map<String, LanguagePack> languages() {
        return languages;
    }

    public Optional<LanguagePack> language(String code) {
        return Optional.ofNullable(languages.get(code));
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
        for (LanguagePack lang : languages.values()) {
            if (lang.nodeIds().contains(nodeId)) {
                return true;
            }
        }
        return false;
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
                "Loaded server story pack: {} language(s), digest {}",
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
                    "Loaded client story pack: {} language(s), digest {}",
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
        Map<String, RawLanguage> raw = loadBuiltInRaw();
        return compilePack(raw);
    }

    public static StoryPack loadServer(ResourceManager dataResources) throws IOException {
        Map<String, RawLanguage> raw = loadBuiltInRaw();
        applyResourceOverlay(raw, dataResources, true);
        return compilePack(raw);
    }

    public static StoryPack loadClient(ResourceManager clientResources) throws IOException {
        Map<String, RawLanguage> raw = new TreeMap<>();
        applyResourceOverlay(raw, clientResources, false);
        return compilePack(raw);
    }

    static StoryPack fromRaw(Map<String, String> programs, Map<String, Map<String, JsonObject>> nodeMap)
            throws IOException {
        Map<String, RawLanguage> raw = new TreeMap<>();
        for (Map.Entry<String, String> entry : programs.entrySet()) {
            RawLanguage lang = raw.computeIfAbsent(entry.getKey(), key -> new RawLanguage());
            lang.programJson = canonicalJson(JsonParser.parseString(entry.getValue()));
        }
        for (Map.Entry<String, Map<String, JsonObject>> entry : nodeMap.entrySet()) {
            RawLanguage lang = raw.computeIfAbsent(entry.getKey(), key -> new RawLanguage());
            lang.nodes.putAll(entry.getValue());
        }
        return compilePack(raw);
    }

    private static Map<String, RawLanguage> loadBuiltInRaw() throws IOException {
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
        JsonObject languagesObj = manifest.getAsJsonObject("languages");
        if (languagesObj == null || languagesObj.size() == 0) {
            throw new IOException("Built-in story manifest contains no languages");
        }
        Map<String, RawLanguage> result = new TreeMap<>();
        for (Map.Entry<String, JsonElement> entry : languagesObj.entrySet()) {
            String langName = entry.getKey();
            validateLanguageName(langName);
            JsonObject langEntry = entry.getValue().getAsJsonObject();
            RawLanguage raw = new RawLanguage();
            String programPath = BUILTIN_PREFIX + langName + "/main.ink.json";
            raw.programJson = canonicalJson(readClasspathJson(loader, programPath));
            JsonArray nodes = langEntry.getAsJsonArray("nodes");
            if (nodes != null) {
                for (JsonElement nodeElement : nodes) {
                    String nodeKey = nodeElement.getAsString();
                    String nodePath = BUILTIN_PREFIX + langName + "/nodes/" + nodeKey + ".json";
                    JsonObject nodeJson = readClasspathJson(loader, nodePath).getAsJsonObject();
                    raw.nodes.put(ae2pr.MODID + ":" + nodeKey, nodeJson);
                }
            }
            result.put(langName, raw);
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
            Map<String, RawLanguage> target, ResourceManager resources, boolean allowReplaceMarker) throws IOException {
        Map<ResourceLocation, Resource> found = resources.listResources(
                STORY_ROOT,
                location -> ae2pr.MODID.equals(location.getNamespace())
                        && location.getPath().endsWith(".json"));

        // 先处理语言级 replace 标记，再叠加 main.ink.json 和 nodes/*.json
        if (allowReplaceMarker) {
            for (Map.Entry<ResourceLocation, Resource> entry : found.entrySet()) {
                String path = entry.getKey().getPath();
                if (!path.startsWith(STORY_ROOT + "/")) {
                    continue;
                }
                String sub = path.substring(STORY_ROOT.length() + 1);
                int slash = sub.indexOf('/');
                if (slash <= 0) {
                    continue;
                }
                String langName = sub.substring(0, slash);
                String remainder = sub.substring(slash + 1);
                if ("replace.json".equals(remainder)) {
                    validateLanguageName(langName);
                    try (Reader reader = entry.getValue().openAsReader()) {
                        JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                        if (json.has("replace") && json.get("replace").getAsBoolean()) {
                            target.remove(langName);
                        }
                    }
                }
            }
        }

        for (Map.Entry<ResourceLocation, Resource> entry : found.entrySet()) {
            String path = entry.getKey().getPath();
            if (!path.startsWith(STORY_ROOT + "/")) {
                continue;
            }
            String sub = path.substring(STORY_ROOT.length() + 1);
            int slash = sub.indexOf('/');
            if (slash <= 0) {
                continue;
            }
            String langName = sub.substring(0, slash);
            String remainder = sub.substring(slash + 1);
            if ("main.ink.json".equals(remainder)) {
                validateLanguageName(langName);
                try (Reader reader = entry.getValue().openAsReader()) {
                    RawLanguage raw = target.computeIfAbsent(langName, key -> new RawLanguage());
                    raw.programJson = canonicalJson(JsonParser.parseReader(reader));
                } catch (RuntimeException exception) {
                    throw new IOException("Invalid story program JSON: " + entry.getKey(), exception);
                }
            } else if (remainder.startsWith("nodes/") && remainder.endsWith(".json")) {
                validateLanguageName(langName);
                String nodeKey = remainder.substring("nodes/".length(), remainder.length() - 5);
                if (nodeKey.isBlank()) {
                    continue;
                }
                String nodeId = ae2pr.MODID + ":" + nodeKey;
                try (Reader reader = entry.getValue().openAsReader()) {
                    JsonObject nodeJson = JsonParser.parseReader(reader).getAsJsonObject();
                    RawLanguage raw = target.computeIfAbsent(langName, key -> new RawLanguage());
                    if (nodeJson.has("removed") && nodeJson.get("removed").getAsBoolean()) {
                        raw.nodes.remove(nodeId);
                    } else {
                        raw.nodes.put(nodeId, nodeJson);
                    }
                } catch (RuntimeException exception) {
                    throw new IOException("Invalid story node JSON: " + entry.getKey(), exception);
                }
            }
        }
    }

    private static StoryPack compilePack(Map<String, RawLanguage> rawLanguages) throws IOException {
        if (rawLanguages.isEmpty() || rawLanguages.size() > MAX_LANGUAGES) {
            throw new IOException("Story pack must contain 1-" + MAX_LANGUAGES + " languages");
        }
        Map<String, LanguagePack> compiled = new TreeMap<>();
        Map<String, String> languageDigests = new TreeMap<>();
        for (Map.Entry<String, RawLanguage> entry : rawLanguages.entrySet()) {
            String langName = entry.getKey();
            RawLanguage raw = entry.getValue();
            if (raw.programJson == null || raw.programJson.isBlank()) {
                throw new IOException("Story language is missing main.ink.json: " + langName);
            }
            ExternalCallScanner.ScanResult scan = ExternalCallScanner.scan(raw.programJson);
            try {
                StoryFunctions.validateCalls(scan.arities());
            } catch (RuntimeException exception) {
                throw new IOException("Invalid Ink external functions in language " + langName, exception);
            }

            Tree validatedTree = Tree.build(langName, raw.programJson, raw.nodes, null, "?");

            Map<String, String> canonicalNodes = new TreeMap<>();
            for (Map.Entry<String, JsonObject> nodeEntry : raw.nodes.entrySet()) {
                canonicalNodes.put(nodeEntry.getKey(), canonicalJson(nodeEntry.getValue()));
            }
            String programId = sha256(raw.programJson);
            String langDigest = computeLanguageDigest(raw.programJson, canonicalNodes);

            Set<StoryFunctionCall> serverCalls = new LinkedHashSet<>();
            for (StoryFunctionCall call : scan.staticCalls()) {
                Optional<StoryFunction> fn = StoryFunctions.get(call.name());
                if (fn.isPresent() && fn.get().requiresServer()) {
                    serverCalls.add(call);
                }
            }
            serverCalls.addAll(validatedTree.serverFunctionCalls());

            Set<String> nodeIds = new LinkedHashSet<>(canonicalNodes.keySet());
            LanguagePack languagePack = new LanguagePack(
                    langName,
                    raw.programJson,
                    programId,
                    Collections.unmodifiableMap(canonicalNodes),
                    langDigest,
                    Collections.unmodifiableSet(nodeIds),
                    validatedTree.inventoryKeys(),
                    List.copyOf(serverCalls),
                    scan.arities());
            compiled.put(langName, languagePack);
            languageDigests.put(langName, langDigest);
        }
        String bundleDigest = computeBundleDigest(languageDigests);
        return new StoryPack(compiled, new Digest(bundleDigest, languageDigests));
    }

    private static void validateLanguageName(String langName) throws IOException {
        if (langName == null
                || langName.length() > 64
                || !LANGUAGE_NAME.matcher(langName).matches()) {
            throw new IOException("Invalid story language directory name: " + langName);
        }
    }

    private static String computeLanguageDigest(String canonicalProgram, Map<String, String> canonicalNodes) {
        StringBuilder payload = new StringBuilder();
        payload.append("program\n").append(canonicalProgram).append('\n');
        for (Map.Entry<String, String> entry : canonicalNodes.entrySet()) {
            payload.append("node:")
                    .append(entry.getKey())
                    .append('\n')
                    .append(entry.getValue())
                    .append('\n');
        }
        return sha256(payload.toString());
    }

    private static String computeBundleDigest(Map<String, String> languageDigests) {
        StringBuilder payload = new StringBuilder();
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
