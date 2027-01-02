package com.murthinext.ae2pr.tools;

import com.bladecoder.ink.compiler.Compiler;
import com.bladecoder.ink.compiler.IFileHandler;
import com.bladecoder.ink.runtime.Error.ErrorType;
import com.bladecoder.ink.runtime.SimpleJson;
import com.bladecoder.ink.runtime.Story;
import com.murthinext.ae2pr.story.dsl.compiled.CompiledInkValidator;
import com.murthinext.ae2pr.story.dsl.compiled.ExternalCallScanner;
import com.murthinext.ae2pr.story.dsl.validate.DslDiagnostic;
import com.murthinext.ae2pr.story.dsl.validate.ValidationReport;
import java.io.IOException;
import java.io.PrintStream;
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
import java.util.regex.Pattern;
import java.util.stream.Stream;

public final class InkStoryCompiler {

    private static final Pattern EXTERNAL_NAME = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");
    private static final Pattern LANGUAGE_NAME = Pattern.compile("[a-z0-9_]+");
    private static final Pattern DOCUMENT_KEY = Pattern.compile("[a-z0-9_./-]+");

    private enum Mode {
        VALIDATE,
        COMPILE
    }

    private record SharedNodes(List<String> nodePaths, Map<String, String> entries, Map<String, String> documents) {}

    private record SourceBundle(
            String mainSource,
            List<Path> languageDirs,
            SharedNodes sharedNodes,
            List<String> langFiles,
            DocumentSet documents) {}

    private record DocumentSet(Map<String, List<String>> manifestFiles) {}

    private record CompiledLanguage(String langName, Story program, String compiledJson) {}

    private record ValidationResult(ValidationReport report, Map<String, Map<String, Integer>> externals) {}

    private InkStoryCompiler() {}

    public static void main(String[] args) throws Exception {
        Mode mode;
        Path source;
        Path output = null;
        if (args.length == 2 && "validate".equals(args[0])) {
            mode = Mode.VALIDATE;
            source = Path.of(args[1]).toAbsolutePath().normalize();
        } else if (args.length == 3 && "compile".equals(args[0])) {
            mode = Mode.COMPILE;
            source = Path.of(args[1]).toAbsolutePath().normalize();
            output = Path.of(args[2]).toAbsolutePath().normalize();
        } else if (args.length == 2) {
            mode = Mode.COMPILE;
            source = Path.of(args[0]).toAbsolutePath().normalize();
            output = Path.of(args[1]).toAbsolutePath().normalize();
        } else {
            throw new IllegalArgumentException(
                    "Usage: InkStoryCompiler validate <source> | compile <source> <output>");
        }
        if (!run(mode, source, output)) {
            System.exit(1);
        }
    }

    private static boolean run(Mode mode, Path source, Path output) throws Exception {
        SourceBundle bundle = load(source);
        List<CompiledLanguage> languages = new ArrayList<>(bundle.languageDirs().size());
        for (Path languageDir : bundle.languageDirs()) {
            String langName = languageDir.getFileName().toString();
            languages.add(compileLanguage(bundle, languageDir, langName));
        }
        ValidationResult validation = validate(bundle, languages);
        printReport(validation.report());
        if (validation.report().hasErrors()) {
            System.err.println(
                    "Story validation failed: " + validation.report().errors().size() + " error(s)");
            return false;
        }
        if (mode == Mode.VALIDATE) {
            System.out.println("Story validation passed: " + languages.size() + " language(s), "
                    + validation.report().warnings().size() + " warning(s)");
            return true;
        }
        emit(output, bundle, languages, validation);
        return true;
    }

    private static SourceBundle load(Path source) throws Exception {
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
        for (Path languageDir : languageDirs) {
            String langName = languageDir.getFileName().toString();
            if (!LANGUAGE_NAME.matcher(langName).matches()) {
                throw new IllegalArgumentException("Invalid story language directory name: " + langName);
            }
        }

        SharedNodes sharedNodes = loadSharedNodes(source.resolve("nodes"));
        List<String> langFiles = loadLangFiles(source.resolve("lang"));
        DocumentSet documents = loadDocuments(contentRoot, sharedNodes.documents());
        return new SourceBundle(mainSource, languageDirs, sharedNodes, langFiles, documents);
    }

    private static SharedNodes loadSharedNodes(Path nodesDir) throws Exception {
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
        return new SharedNodes(List.copyOf(nodePaths), entries, documents);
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

    private static CompiledLanguage compileLanguage(SourceBundle bundle, Path langContentDir, String langName)
            throws Exception {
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

        Story program = new Compiler(bundle.mainSource(), options).compile();
        if (program == null) {
            throw new IllegalStateException("Story compilation failed: " + langName);
        }
        return new CompiledLanguage(langName, program, program.toJson());
    }

    private static ValidationResult validate(SourceBundle bundle, List<CompiledLanguage> languages) {
        ValidationReport report = new ValidationReport();
        Map<String, Map<String, Integer>> externals = new TreeMap<>();
        for (CompiledLanguage language : languages) {
            report.addAll(CompiledInkValidator.inspectProgram(language.compiledJson(), language.langName()));
            validateExternalFunctions(language, report, externals);
            validateEntries(bundle, language, report);
        }
        return new ValidationResult(report, externals);
    }

    private static void validateExternalFunctions(
            CompiledLanguage language, ValidationReport report, Map<String, Map<String, Integer>> externals) {
        ExternalCallScanner.ScanResult scan;
        try {
            scan = ExternalCallScanner.scan(language.compiledJson());
        } catch (IllegalArgumentException exception) {
            report.error(language.langName(), null, exception.getMessage());
            return;
        }
        for (String name : scan.arities().keySet()) {
            if (name.length() > 128 || !EXTERNAL_NAME.matcher(name).matches()) {
                report.error(language.langName(), null, "Invalid Ink external function name: " + name);
            }
        }
        externals.put(language.langName(), scan.arities());
    }

    private static void validateEntries(
            SourceBundle bundle, CompiledLanguage language, ValidationReport report) {
        for (Map.Entry<String, String> entry : bundle.sharedNodes().entries().entrySet()) {
            if (!language.program().hasFunction(entry.getValue())) {
                report.error(
                        language.langName(),
                        null,
                        "Story entry does not exist for node " + entry.getKey() + ": " + entry.getValue());
            }
        }
    }

    private static void printReport(ValidationReport report) {
        for (DslDiagnostic diagnostic : report.diagnostics()) {
            PrintStream stream =
                    diagnostic.severity() == DslDiagnostic.Severity.ERROR ? System.err : System.out;
            stream.println(diagnostic.format());
        }
    }

    private static void emit(
            Path output,
            SourceBundle bundle,
            List<CompiledLanguage> languages,
            ValidationResult validation)
            throws IOException {
        Path storyOut = output.resolve("assets/ae2pr/story");
        Set<Path> targets = new HashSet<>();
        for (CompiledLanguage language : languages) {
            Path target =
                    output.resolve("assets/ae2pr/story/content/" + language.langName() + "/main.ink.json");
            Files.createDirectories(target.getParent());
            Files.writeString(target, language.compiledJson(), StandardCharsets.UTF_8);
            targets.add(target.toAbsolutePath().normalize());
            int externalCount = validation.externals()
                    .getOrDefault(language.langName(), Map.of())
                    .size();
            System.out.println("Compiled story: " + language.langName() + " ("
                    + bundle.sharedNodes().nodePaths().size() + " nodes, "
                    + externalCount + " external functions)");
        }
        writeManifest(
                storyOut.resolve("manifest.json"),
                bundle.sharedNodes().nodePaths(),
                bundle.langFiles(),
                bundle.documents().manifestFiles(),
                validation.externals());
        cleanupStaleOutputs(storyOut, targets);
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
