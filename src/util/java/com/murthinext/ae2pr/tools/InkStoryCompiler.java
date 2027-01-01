package com.murthinext.ae2pr.tools;

import com.bladecoder.ink.compiler.Compiler;
import com.bladecoder.ink.compiler.IFileHandler;
import com.bladecoder.ink.runtime.Error.ErrorType;
import com.bladecoder.ink.runtime.SimpleJson;
import com.bladecoder.ink.runtime.Story;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public final class InkStoryCompiler {

    private static final Pattern LINE_ID = Pattern.compile("#\\s*id:\\s*([^#\\]\\r\\n]+)");
    private static final Pattern EXTERNAL_NAME = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");
    private static final Pattern TOOLCALL_NAME = Pattern.compile("[A-Za-z_][A-Za-z0-9_.-]*");
    private static final Pattern TOOLCALL_NAME_PART = Pattern.compile("[A-Za-z0-9_.-]*");
    private static final String TOOLCALL_PREFIX = "toolcall:";
    private static final char DYNAMIC_MARKER = '\u0001';
    private static final Pattern LANGUAGE_NAME = Pattern.compile("[a-z0-9_]+");
    private static final Pattern DOCUMENT_KEY = Pattern.compile("[a-z0-9_./-]+");

    private InkStoryCompiler() {}

    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        Path source = Path.of(args[0]).toAbsolutePath().normalize();
        Path output = Path.of(args[1]).toAbsolutePath().normalize();

        Path mainInk = source.resolve("main.ink");
        if (!Files.isRegularFile(mainInk)) {
            throw new IllegalArgumentException("Shared story entry main.ink is missing: " + mainInk);
        }
        String mainSource = Files.readString(mainInk, StandardCharsets.UTF_8);

        Path contentRoot = source.resolve("content");
        if (!Files.isDirectory(contentRoot)) {
            throw new IllegalArgumentException("Story content directory is missing: " + contentRoot);
        }
        List<Path> languageDirs;
        try (Stream<Path> directories = Files.list(contentRoot)) {
            languageDirs = directories.filter(Files::isDirectory).sorted().toList();
        }
        if (languageDirs.isEmpty()) {
            throw new IllegalArgumentException(
                    "At least one story content language directory is required: " + contentRoot);
        }

        Object[] sharedNodes = loadSharedNodes(source.resolve("nodes"));
        List<String> langFiles = loadLangFiles(source.resolve("lang"));
        DocumentSet documents = loadDocuments(contentRoot, (Map<String, String>) sharedNodes[2]);

        Set<Path> targets = new HashSet<>();
        Map<String, Map<String, Integer>> languageExternals = new TreeMap<>();
        for (Path langContentDir : languageDirs) {
            String langName = langContentDir.getFileName().toString();
            if (!LANGUAGE_NAME.matcher(langName).matches()) {
                throw new IllegalArgumentException("Invalid story language directory name: " + langName);
            }
            Object[] compiled = compileLanguage(mainInk, mainSource, langName, langContentDir, sharedNodes, output);
            targets.add((Path) compiled[1]);
            languageExternals.put((String) compiled[0], (Map<String, Integer>) compiled[2]);
        }

        Path storyOut = output.resolve("assets/ae2pr/story");
        writeManifest(
                storyOut.resolve("manifest.json"),
                (List<String>) sharedNodes[0],
                langFiles,
                documents.manifestFiles(),
                languageExternals);
        cleanupStaleOutputs(storyOut, targets);
    }

    private record DocumentSet(Map<String, List<String>> manifestFiles) {}

    private static Object[] loadSharedNodes(Path nodesDir) throws Exception {
        if (!Files.isDirectory(nodesDir)) {
            throw new IllegalArgumentException("Story nodes directory is missing: " + nodesDir);
        }
        Set<String> nodePaths = new TreeSet<>();
        Map<String, String> entries = new LinkedHashMap<>();
        Map<String, String> documents = new LinkedHashMap<>();
        Set<String> documentNodeIds = new HashSet<>();
        Map<String, List<String>> nodeLinks = new HashMap<>();
        try (Stream<Path> definitions = Files.walk(nodesDir)) {
            for (Path file : definitions
                    .filter(Files::isRegularFile)
                    .filter(path -> path.toString().endsWith(".json"))
                    .sorted()
                    .toList()) {
                String relative = nodesDir.relativize(file).toString().replace('\\', '/');
                String nodeKey = relative.substring(0, relative.length() - 5);
                nodePaths.add(nodeKey);
                Map<String, Object> definition =
                        SimpleJson.textToDictionary(Files.readString(file, StandardCharsets.UTF_8));
                String type = "story";
                Object rawType = definition.get("type");
                if (rawType != null) {
                    if (!(rawType instanceof String rawTypeStr) || rawTypeStr.isBlank()) {
                        throw new IllegalArgumentException("Invalid story node type in " + file);
                    }
                    type = rawTypeStr.strip().toLowerCase(Locale.ROOT);
                }
                Object rawEntry = definition.get("entry");
                if (!(rawEntry instanceof String entryName) || entryName.isBlank()) {
                    throw new IllegalArgumentException("Story node is missing entry: " + file);
                }
                List<String> links = new ArrayList<>();
                Object rawLinks = definition.get("links");
                if (rawLinks instanceof List<?> list) {
                    for (Object item : list) {
                        if (!(item instanceof String target)) {
                            throw new IllegalArgumentException("Invalid story link in " + file);
                        }
                        links.add(target);
                    }
                }
                if ("document".equals(type)) {
                    if (!links.isEmpty()) {
                        throw new IllegalArgumentException("Document node must not declare links: " + file);
                    }
                    if (entryName.length() > 256
                            || entryName.startsWith("/")
                            || entryName.endsWith("/")
                            || entryName.contains("..")
                            || !DOCUMENT_KEY.matcher(entryName).matches()) {
                        throw new IllegalArgumentException("Invalid document entry in " + file + ": " + entryName);
                    }
                    documents.put(nodeKey, entryName);
                    documentNodeIds.add("ae2pr:" + nodeKey);
                } else if ("story".equals(type)) {
                    entries.put(nodeKey, entryName);
                    if (!links.isEmpty()) {
                        nodeLinks.put("ae2pr:" + nodeKey, links);
                    }
                } else {
                    throw new IllegalArgumentException("Unsupported story node type in " + file + ": " + type);
                }
            }
        }
        if (nodePaths.isEmpty() || nodePaths.size() > 128) {
            throw new IllegalArgumentException("Story node directory must contain 1-128 nodes: " + nodesDir);
        }
        Set<String> nodeIds = new HashSet<>();
        for (String nodePath : nodePaths) {
            nodeIds.add("ae2pr:" + nodePath);
        }
        for (Map.Entry<String, List<String>> entry : nodeLinks.entrySet()) {
            for (String link : entry.getValue()) {
                if (link.equals(entry.getKey()) || !nodeIds.contains(link)) {
                    throw new IllegalArgumentException(
                            "Invalid story link reference: " + entry.getKey() + " -> " + link);
                }
                if (documentNodeIds.contains(link)) {
                    throw new IllegalArgumentException(
                            "Story node cannot link to document node: " + entry.getKey() + " -> " + link);
                }
            }
        }
        return new Object[] {List.copyOf(nodePaths), entries, documents};
    }

    private static DocumentSet loadDocuments(Path contentRoot, Map<String, String> requiredDocuments)
            throws IOException {
        Map<String, List<String>> manifestFiles = new TreeMap<>();
        Set<String> availableKeys = new HashSet<>();
        if (Files.isDirectory(contentRoot)) {
            List<Path> langDirs;
            try (Stream<Path> directories = Files.list(contentRoot)) {
                langDirs = directories.filter(Files::isDirectory).sorted().toList();
            }
            for (Path langDir : langDirs) {
                String langName = langDir.getFileName().toString();
                if (!LANGUAGE_NAME.matcher(langName).matches()) {
                    throw new IllegalArgumentException("Invalid story language directory name: " + langName);
                }
                List<String> files = new ArrayList<>();
                Set<String> keysInLang = new HashSet<>();
                try (Stream<Path> walk = Files.walk(langDir)) {
                    for (Path file : walk.filter(Files::isRegularFile).sorted().toList()) {
                        String relative = langDir.relativize(file).toString().replace('\\', '/');
                        String key;
                        if (relative.endsWith(".md")) {
                            key = relative.substring(0, relative.length() - 3);
                        } else if (relative.endsWith(".txt")) {
                            key = relative.substring(0, relative.length() - 4);
                        } else {
                            continue;
                        }
                        if (key.isBlank()
                                || key.contains("..")
                                || !DOCUMENT_KEY.matcher(key).matches()) {
                            throw new IllegalArgumentException("Invalid story document path: " + file);
                        }
                        if (!keysInLang.add(key)) {
                            throw new IllegalArgumentException(
                                    "Duplicate story document key in " + langName + ": " + key);
                        }
                        files.add(relative);
                        availableKeys.add(key);
                    }
                }
                if (!files.isEmpty()) {
                    manifestFiles.put(langName, List.copyOf(files));
                }
            }
        }
        for (Map.Entry<String, String> required : requiredDocuments.entrySet()) {
            if (!availableKeys.contains(required.getValue())) {
                throw new IllegalArgumentException("Story document file does not exist for node " + required.getKey()
                        + ": " + required.getValue());
            }
        }
        return new DocumentSet(manifestFiles);
    }

    private static List<String> loadLangFiles(Path langDir) throws Exception {
        if (!Files.isDirectory(langDir)) {
            return List.of();
        }
        List<String> langs = new ArrayList<>();
        try (Stream<Path> files = Files.list(langDir)) {
            for (Path file : files.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().endsWith(".json"))
                    .sorted()
                    .toList()) {
                String filename = file.getFileName().toString();
                String langName = filename.substring(0, filename.length() - 5);
                if (!LANGUAGE_NAME.matcher(langName).matches()) {
                    throw new IllegalArgumentException("Invalid story lang file name: " + filename);
                }
                Map<String, Object> entries =
                        SimpleJson.textToDictionary(Files.readString(file, StandardCharsets.UTF_8));
                for (Map.Entry<String, Object> entry : entries.entrySet()) {
                    if (!(entry.getValue() instanceof String)) {
                        throw new IllegalArgumentException(
                                "Story lang entry must be a string: " + filename + " / " + entry.getKey());
                    }
                }
                langs.add(langName);
            }
        }
        return List.copyOf(langs);
    }

    @SuppressWarnings("unchecked")
    private static Object[] compileLanguage(
            Path mainInk, String mainSource, String langName, Path langContentDir, Object[] sharedNodes, Path output)
            throws Exception {
        Set<String> ids = new HashSet<>();
        validateLineIds(mainInk, mainSource, ids);
        try (Stream<Path> sources = Files.walk(langContentDir)) {
            for (Path file : sources.filter(Files::isRegularFile)
                    .filter(path -> path.toString().endsWith(".ink"))
                    .sorted()
                    .toList()) {
                validateLineIds(file, Files.readString(file, StandardCharsets.UTF_8), ids);
            }
        }

        Compiler.Options options = new Compiler.Options();
        options.sourceFilename = "main.ink";
        options.countAllVisits = true;
        options.errorHandler = (message, type) -> {
            if (type == ErrorType.Error) {
                throw new IllegalArgumentException(message);
            }
            System.err.println(message);
        };
        options.fileHandler = new IFileHandler() {
            @Override
            public String resolveInkFilename(String includeName) {
                String normalized = includeName.replace('\\', '/');
                if (normalized.startsWith("content/")) {
                    normalized = normalized.substring("content/".length());
                }
                Path file = langContentDir.resolve(normalized).normalize();
                if (!file.startsWith(langContentDir)) {
                    throw new IllegalArgumentException(
                            "INCLUDE escapes the current language content directory: " + includeName);
                }
                return file.toString();
            }

            @Override
            public String loadInkFileContents(String filename) throws IOException {
                return Files.readString(Path.of(filename), StandardCharsets.UTF_8);
            }
        };

        Story program = new Compiler(mainSource, options).compile();
        if (program == null) {
            throw new IllegalStateException("Story compilation failed: " + langName);
        }
        String compiledJson = program.toJson();
        Map<String, Object> compiledTree = SimpleJson.textToDictionary(compiledJson);
        Map<String, Integer> externals = scanExternalCalls(compiledTree, langName);
        validateToolCallTags(compiledTree, langName);

        for (Map.Entry<String, String> entry : ((Map<String, String>) sharedNodes[1]).entrySet()) {
            if (!program.hasFunction(entry.getValue())) {
                throw new IllegalArgumentException("Story entry does not exist for node " + entry.getKey() + " in "
                        + langName + ": " + entry.getValue());
            }
        }

        Path target = output.resolve("assets/ae2pr/story/content/" + langName + "/main.ink.json");
        Files.createDirectories(target.getParent());
        Files.writeString(target, compiledJson, StandardCharsets.UTF_8);
        System.out.println("Compiled story: " + langName + " (" + ((List<?>) sharedNodes[0]).size() + " nodes, "
                + externals.size() + " external functions)");
        return new Object[] {langName, target, externals};
    }

    private static void validateLineIds(Path file, String text, Set<String> ids) {
        Matcher matcher = LINE_ID.matcher(text);
        while (matcher.find()) {
            String id = matcher.group(1).strip();
            if (id.length() > 256 || !id.matches("[A-Za-z0-9_./-]+")) {
                throw new IllegalArgumentException("Invalid story ID: " + file + " / " + id);
            }
            if (!ids.add(id)) {
                throw new IllegalArgumentException("Duplicate story ID: " + file + " / " + id);
            }
        }
    }

    private static void cleanupStaleOutputs(Path storyOut, Set<Path> targets) throws IOException {
        if (!Files.isDirectory(storyOut)) {
            return;
        }
        try (Stream<Path> generated = Files.walk(storyOut)) {
            for (Path file : generated
                    .filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().equals("main.ink.json"))
                    .filter(path -> !targets.contains(path.toAbsolutePath().normalize()))
                    .toList()) {
                Files.deleteIfExists(file);
            }
        }
        try (Stream<Path> directories = Files.walk(storyOut)) {
            for (Path dir : directories
                    .filter(Files::isDirectory)
                    .filter(path -> !path.equals(storyOut))
                    .sorted(Comparator.reverseOrder())
                    .toList()) {
                try (Stream<Path> children = Files.list(dir)) {
                    if (children.findAny().isEmpty()) {
                        Files.deleteIfExists(dir);
                    }
                }
            }
        }
    }

    private static void validateToolCallTags(Object node, String langName) {
        if (node instanceof List<?> list) {
            for (int i = 0; i < list.size(); i++) {
                Object child = list.get(i);
                if ("#".equals(child)) {
                    i = validateToolCallTagSequence(list, i, langName);
                } else {
                    validateToolCallTags(child, langName);
                }
            }
            return;
        }
        if (node instanceof Map<?, ?> map) {
            for (Object value : map.values()) {
                validateToolCallTags(value, langName);
            }
        }
    }

    private static int validateToolCallTagSequence(List<?> list, int startIndex, String langName) {
        StringBuilder builder = new StringBuilder();
        boolean inEval = false;
        int cursor = startIndex + 1;
        while (cursor < list.size()) {
            Object token = list.get(cursor);
            if ("/#".equals(token)) {
                break;
            }
            if (token instanceof String value) {
                if ("ev".equals(value)) {
                    inEval = true;
                    builder.append(DYNAMIC_MARKER);
                } else if ("/ev".equals(value)) {
                    inEval = false;
                } else if (!inEval && value.startsWith("^")) {
                    builder.append(value.substring(1));
                }
            } else if (!inEval) {
                builder.append(DYNAMIC_MARKER);
                validateToolCallTags(token, langName);
            }
            cursor++;
        }
        String rawTag = builder.toString();
        String trimmed = rawTag.strip();
        if (trimmed.startsWith(TOOLCALL_PREFIX)) {
            validateToolCallSpec(
                    trimmed.substring(TOOLCALL_PREFIX.length()).strip(),
                    rawTag.replace(String.valueOf(DYNAMIC_MARKER), "{...}"),
                    langName);
        }
        return cursor;
    }

    private static void validateToolCallSpec(String body, String displayTag, String langName) {
        if (body.isEmpty()) {
            throw new IllegalArgumentException("Empty # toolcall tag in " + langName + ": " + displayTag);
        }
        int openParen = body.indexOf('(');
        if (openParen <= 0) {
            throw new IllegalArgumentException("Invalid # toolcall tag in " + langName
                    + " (expected '[ok|fail] name(args) => result'): " + displayTag);
        }
        String head = body.substring(0, openParen).strip();
        String[] headParts = head.split("\\s+");
        String name;
        if (headParts.length == 1) {
            name = headParts[0];
        } else if (headParts.length == 2) {
            String status = headParts[0];
            if (!"ok".equals(status) && !"fail".equals(status) && status.indexOf(DYNAMIC_MARKER) < 0) {
                throw new IllegalArgumentException(
                        "Unsupported # toolcall status '" + status + "' in " + langName + ": " + displayTag);
            }
            name = headParts[1];
        } else {
            throw new IllegalArgumentException(
                    "Invalid # toolcall header before '(' in " + langName + ": " + displayTag);
        }
        if (name.isEmpty()) {
            throw new IllegalArgumentException("Missing # toolcall function name in " + langName + ": " + displayTag);
        }
        if (name.indexOf(DYNAMIC_MARKER) >= 0) {
            String stripped = name.replace(String.valueOf(DYNAMIC_MARKER), "");
            if (!TOOLCALL_NAME_PART.matcher(stripped).matches() || stripped.length() > 128) {
                throw new IllegalArgumentException(
                        "Invalid # toolcall function name in " + langName + ": " + displayTag);
            }
        } else if (name.length() > 128 || !TOOLCALL_NAME.matcher(name).matches()) {
            throw new IllegalArgumentException(
                    "Invalid # toolcall function name '" + name + "' in " + langName + ": " + displayTag);
        }
        int closeParen = findClosingParen(body, openParen);
        if (closeParen < 0) {
            throw new IllegalArgumentException(
                    "Unclosed argument list in # toolcall tag in " + langName + ": " + displayTag);
        }
        String args = body.substring(openParen + 1, closeParen).strip();
        if (args.indexOf(DYNAMIC_MARKER) < 0 && args.length() > 256) {
            throw new IllegalArgumentException(
                    "# toolcall arguments exceed 256 characters in " + langName + ": " + displayTag);
        }
        String afterArgs = body.substring(closeParen + 1).strip();
        if (!afterArgs.startsWith("=>")) {
            throw new IllegalArgumentException(
                    "# toolcall tag must use '=>' before result in " + langName + ": " + displayTag);
        }
        String result = afterArgs.substring(2).strip();
        if (result.isEmpty()) {
            throw new IllegalArgumentException(
                    "Missing result after '=>' in # toolcall tag in " + langName + ": " + displayTag);
        }
        if (result.indexOf(DYNAMIC_MARKER) < 0 && result.length() > 256) {
            throw new IllegalArgumentException(
                    "# toolcall result exceeds 256 characters in " + langName + ": " + displayTag);
        }
    }

    private static int findClosingParen(String text, int openIndex) {
        int depth = 0;
        char quote = 0;
        boolean escaped = false;
        for (int i = openIndex; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quote != 0) {
                if (escaped) {
                    escaped = false;
                } else if (c == '\\') {
                    escaped = true;
                } else if (c == quote) {
                    quote = 0;
                }
                continue;
            }
            if (c == '"' || c == '\'') {
                quote = c;
            } else if (c == '(') {
                depth++;
            } else if (c == ')') {
                depth--;
                if (depth == 0) {
                    return i;
                }
            }
        }
        return -1;
    }

    private static Map<String, Integer> scanExternalCalls(Object node, String langName) {
        Map<String, Integer> externals = new TreeMap<>();
        collectExternalCalls(node, langName, externals);
        return externals;
    }

    private static void collectExternalCalls(Object node, String langName, Map<String, Integer> externals) {
        if (node instanceof List<?> list) {
            for (Object child : list) {
                collectExternalCalls(child, langName, externals);
            }
            return;
        }
        if (node instanceof Map<?, ?> map) {
            Object rawName = map.get("x()");
            if (rawName instanceof String name) {
                if (name.length() > 128 || !EXTERNAL_NAME.matcher(name).matches()) {
                    throw new IllegalArgumentException(
                            "Invalid Ink external function name in " + langName + ": " + name);
                }
                int arity = map.get("exArgs") instanceof Number number ? number.intValue() : 0;
                Integer existing = externals.putIfAbsent(name, arity);
                if (existing != null && existing != arity) {
                    throw new IllegalArgumentException("Inconsistent argument count for external function '" + name
                            + "' in " + langName + ": " + existing + " vs " + arity);
                }
            }
            for (Object value : map.values()) {
                collectExternalCalls(value, langName, externals);
            }
        }
    }

    private static void writeManifest(
            Path target,
            List<String> nodes,
            List<String> langs,
            Map<String, List<String>> documents,
            Map<String, Map<String, Integer>> languageExternals)
            throws IOException {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("schema_version", 3);
        root.put("nodes", nodes);
        root.put("langs", langs);
        root.put("documents", documents);
        Map<String, Object> languages = new LinkedHashMap<>();
        for (Map.Entry<String, Map<String, Integer>> entry : languageExternals.entrySet()) {
            Map<String, Object> lang = new LinkedHashMap<>();
            lang.put("externals", entry.getValue());
            languages.put(entry.getKey(), lang);
        }
        root.put("languages", languages);
        String json = toJson(root);
        Files.createDirectories(target.getParent());
        Files.writeString(target, json, StandardCharsets.UTF_8);
    }

    private static String toJson(Object value) {
        StringBuilder out = new StringBuilder();
        writeJson(out, value);
        return out.toString();
    }

    private static void writeJson(StringBuilder out, Object value) {
        if (value == null) {
            out.append("null");
        } else if (value instanceof Boolean || value instanceof Number) {
            out.append(value);
        } else if (value instanceof String text) {
            out.append('"');
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                switch (c) {
                    case '"' -> out.append("\\\"");
                    case '\\' -> out.append("\\\\");
                    case '\b' -> out.append("\\b");
                    case '\f' -> out.append("\\f");
                    case '\n' -> out.append("\\n");
                    case '\r' -> out.append("\\r");
                    case '\t' -> out.append("\\t");
                    default -> {
                        if (c < 0x20) {
                            out.append(String.format("\\u%04x", (int) c));
                        } else {
                            out.append(c);
                        }
                    }
                }
            }
            out.append('"');
        } else if (value instanceof List<?> list) {
            out.append('[');
            for (int i = 0; i < list.size(); i++) {
                if (i > 0) {
                    out.append(',');
                }
                writeJson(out, list.get(i));
            }
            out.append(']');
        } else if (value instanceof Map<?, ?> map) {
            out.append('{');
            boolean first = true;
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (!first) {
                    out.append(',');
                }
                first = false;
                writeJson(out, String.valueOf(entry.getKey()));
                out.append(':');
                writeJson(out, entry.getValue());
            }
            out.append('}');
        } else {
            throw new IllegalArgumentException("Unsupported manifest value: " + value.getClass());
        }
    }
}
