package com.murthinext.ae2pr.item.proto_terminal.story.model;

import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.item.proto_terminal.story.runtime.StoryFunctionCall;
import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * 统一的剧情包不可变模型与双端活跃包仓库。
 *
 * <p>目录结构为 {@code story/nodes/*.json}（通用节点）、{@code story/lang/<lang>.json}（节点翻译）
 * 与 {@code story/content/<lang>/main.ink.json}（各语言编译后 Ink 脚本）。
 */
public final class StoryPack {

    private static volatile StoryPack serverPack;
    private static volatile StoryPack clientPack;
    private static volatile String lastClientError;

    public record NodeDefinition(
            String id,
            StoryNodeKind kind,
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
            int imageHeight) {

        public boolean isDocument() {
            return kind == StoryNodeKind.DOCUMENT;
        }
    }

    public record LanguagePack(
            String language,
            String program,
            String programId,
            String digest,
            List<StoryFunctionCall> scriptServerCalls,
            Map<String, Integer> externalArities) {}

    private final List<NodeDefinition> nodeDefinitions;
    private final Map<String, NodeDefinition> nodeById;
    private final Set<String> nodeIds;
    private final Map<String, LanguagePack> languages;
    private final Map<String, Map<String, String>> translations;
    private final Map<String, Map<String, String>> documents;
    private final Map<String, Object> defaultVariables;
    private final StoryDigest digest;

    StoryPack(
            List<NodeDefinition> nodeDefinitions,
            Set<String> nodeIds,
            Map<String, LanguagePack> languages,
            Map<String, Map<String, String>> translations,
            Map<String, Map<String, String>> documents,
            Map<String, Object> defaultVariables,
            StoryDigest digest) {
        this.nodeDefinitions = List.copyOf(nodeDefinitions);
        Map<String, NodeDefinition> byId = new LinkedHashMap<>(nodeDefinitions.size());
        for (NodeDefinition def : nodeDefinitions) {
            byId.put(def.id(), def);
        }
        this.nodeById = Collections.unmodifiableMap(byId);
        this.nodeIds = Collections.unmodifiableSet(new LinkedHashSet<>(nodeIds));
        this.languages = Collections.unmodifiableMap(new TreeMap<>(languages));
        this.translations = Collections.unmodifiableMap(new TreeMap<>(translations));
        this.documents = Collections.unmodifiableMap(new TreeMap<>(documents));
        this.defaultVariables = Collections.unmodifiableMap(new LinkedHashMap<>(defaultVariables));
        this.digest = digest;
    }

    public StoryDigest digest() {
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

    public String resolveDocument(String language, NodeDefinition node) throws IOException {
        if (!node.isDocument()) {
            return "";
        }
        String content = lookupDocument(language, node.entry());
        if (content == null) {
            throw new IOException("Story document does not exist: " + node.entry());
        }
        return content;
    }

    @Nullable
    private String lookupDocument(String selectedLanguage, String key) {
        if (selectedLanguage != null) {
            Map<String, String> preferred = documents.get(selectedLanguage);
            if (preferred != null && preferred.containsKey(key)) {
                return preferred.get(key);
            }
        }
        for (String fallback : List.of("en_us", "zh_cn")) {
            Map<String, String> table = documents.get(fallback);
            if (table != null && table.containsKey(key)) {
                return table.get(key);
            }
        }
        for (Map<String, String> table : documents.values()) {
            if (table.containsKey(key)) {
                return table.get(key);
            }
        }
        return null;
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

    @Nullable
    public NodeDefinition node(String nodeId) {
        return nodeById.get(nodeId);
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

    public static StoryDigest clientDigest() {
        StoryPack pack = clientPack;
        return pack == null ? StoryDigest.INVALID : pack.digest();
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
        return StoryPackLoader.loadBuiltIn();
    }

    public static StoryPack loadServer(ResourceManager dataResources) throws IOException {
        return StoryPackLoader.loadServer(dataResources);
    }

    public static StoryPack loadClient(ResourceManager clientResources) throws IOException {
        return StoryPackLoader.loadClient(clientResources);
    }
}
