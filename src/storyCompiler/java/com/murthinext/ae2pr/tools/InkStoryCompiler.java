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
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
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

    private InkStoryCompiler() {}

    public static void main(String[] args) throws Exception {
        Path source = Path.of(args[0]).toAbsolutePath().normalize();
        Path output = Path.of(args[1]);
        List<Path> languages;
        try (Stream<Path> directories = Files.list(source)) {
            languages = directories
                    .filter(Files::isDirectory)
                    .filter(directory -> Files.isRegularFile(directory.resolve("main.ink")))
                    .sorted()
                    .toList();
        }
        if (languages.isEmpty()) {
            throw new IllegalArgumentException("At least one story language directory is required: " + source);
        }
        Set<Path> targets = new HashSet<>();
        Map<String, LanguageManifest> manifests = new TreeMap<>();
        for (Path language : languages) {
            CompiledLanguage compiled = compile(language, output);
            targets.add(compiled.target());
            manifests.put(compiled.language(), compiled.manifest());
        }
        Path storyOut = output.resolve("assets/ae2pr/story");
        writeManifest(storyOut.resolve("manifest.json"), manifests);
        try (Stream<Path> generated = Files.walk(storyOut)) {
            for (Path file : generated
                    .filter(path -> path.getFileName().toString().equals("main.ink.json"))
                    .filter(path -> !targets.contains(path))
                    .toList()) {
                Files.delete(file);
            }
        }
    }

    private record LanguageManifest(List<String> nodes, Map<String, Integer> externals) {}

    private record CompiledLanguage(String language, Path target, LanguageManifest manifest) {}

    private static CompiledLanguage compile(Path language, Path output) throws Exception {
        String langName = language.getFileName().toString();
        Set<String> ids = new HashSet<>();
        try (Stream<Path> sources = Files.walk(language)) {
            for (Path file : sources.filter(path -> path.toString().endsWith(".ink"))
                    .sorted()
                    .toList()) {
                Matcher matcher = LINE_ID.matcher(Files.readString(file, StandardCharsets.UTF_8));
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
                Path file = language.resolve(includeName).normalize();
                if (!file.startsWith(language)) {
                    throw new IllegalArgumentException(
                            "INCLUDE escapes the current language directory: " + includeName);
                }
                return file.toString();
            }

            @Override
            public String loadInkFileContents(String filename) throws IOException {
                return Files.readString(Path.of(filename), StandardCharsets.UTF_8);
            }
        };
        Story program =
                new Compiler(Files.readString(language.resolve("main.ink"), StandardCharsets.UTF_8), options).compile();
        if (program == null) {
            throw new IllegalStateException("Story compilation failed: " + language);
        }
        String compiledJson = program.toJson();
        Map<String, Integer> externals = scanExternalCalls(SimpleJson.textToDictionary(compiledJson), langName);

        Path nodesDir = language.resolve("nodes");
        if (!Files.isDirectory(nodesDir)) {
            throw new IllegalArgumentException("Story nodes directory is missing: " + nodesDir);
        }
        Set<String> nodePaths = new TreeSet<>();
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
                Object entry = definition.get("entry");
                if (!(entry instanceof String knot) || !program.hasFunction(knot)) {
                    throw new IllegalArgumentException("Story entry does not exist: " + file + " / " + langName);
                }
                Object rawLinks = definition.get("links");
                if (rawLinks instanceof List<?> list) {
                    List<String> links = new ArrayList<>();
                    for (Object item : list) {
                        if (!(item instanceof String target)) {
                            throw new IllegalArgumentException("Invalid story link in " + file);
                        }
                        links.add(target);
                    }
                    nodeLinks.put("ae2pr:" + nodeKey, links);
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
                            "Invalid story link reference in " + langName + ": " + entry.getKey() + " -> " + link);
                }
            }
        }

        Path target = output.resolve("assets/ae2pr/story/" + langName + "/main.ink.json");
        Files.createDirectories(target.getParent());
        Files.writeString(target, compiledJson, StandardCharsets.UTF_8);
        System.out.println("Compiled story: " + langName + " (" + nodePaths.size() + " nodes, " + externals.size()
                + " external functions)");
        return new CompiledLanguage(langName, target, new LanguageManifest(List.copyOf(nodePaths), externals));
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

    private static void writeManifest(Path target, Map<String, LanguageManifest> manifests) throws IOException {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("schema_version", 1);
        Map<String, Object> languages = new LinkedHashMap<>();
        for (Map.Entry<String, LanguageManifest> entry : manifests.entrySet()) {
            Map<String, Object> lang = new LinkedHashMap<>();
            lang.put("nodes", entry.getValue().nodes());
            lang.put("externals", entry.getValue().externals());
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
