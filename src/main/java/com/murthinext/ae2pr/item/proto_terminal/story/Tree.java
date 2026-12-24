package com.murthinext.ae2pr.item.proto_terminal.story;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.murthinext.ae2pr.item.proto_terminal.story.runtime.StoryFunctionCall;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.GsonHelper;

// 剧情树
public record Tree(String language, List<Node> nodes, String program, List<StoryFunctionCall> scriptServerCalls) {

    private static final int STEP_X = 168;
    private static final int STEP_Y = 70;

    public record Node(
            String id,
            String entry,
            int depth,
            List<String> links,
            int x,
            int y,
            Component title,
            Condition visibleWhen,
            Condition availableWhen,
            String tip,
            ResourceLocation image,
            int imageWidth,
            int imageHeight) {}

    private record Layout(Integer x, Integer y, String relativeTo, int dx, int dy) {}

    private record Placed(int x, int y, int depth) {}

    public static Tree load() throws IOException {
        Minecraft minecraft = Minecraft.getInstance();
        String playerName = minecraft.player == null
                ? "?"
                : minecraft.player.getGameProfile().getName();
        StoryPack pack = StoryPack.clientOrLoad(minecraft.getResourceManager());
        StorySyncGuard.assertClientMatchesServer(pack);
        StoryPack.LanguagePack selected =
                pack.selectLanguage(minecraft.getLanguageManager().getSelected());
        return fromLanguagePack(selected, minecraft.getResourceManager(), playerName);
    }

    static Tree fromLanguagePack(
            StoryPack.LanguagePack languagePack, @Nullable ResourceManager clientImages, String playerName)
            throws IOException {
        Map<String, JsonObject> parsedNodes = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : languagePack.nodes().entrySet()) {
            parsedNodes.put(
                    entry.getKey(), JsonParser.parseString(entry.getValue()).getAsJsonObject());
        }
        return build(
                languagePack.language(),
                languagePack.program(),
                parsedNodes,
                clientImages,
                playerName,
                languagePack.serverFunctionCalls());
    }

    static Tree build(
            String language,
            String program,
            Map<String, JsonObject> rawNodes,
            @Nullable ResourceManager clientImages,
            String playerName)
            throws IOException {
        return build(language, program, rawNodes, clientImages, playerName, List.of());
    }

    static Tree build(
            String language,
            String program,
            Map<String, JsonObject> rawNodes,
            @Nullable ResourceManager clientImages,
            String playerName,
            List<StoryFunctionCall> scriptServerCalls)
            throws IOException {
        Runner runner = new Runner(program, new Progress(), playerName);
        Map<String, Node> definitions = new LinkedHashMap<>();
        Map<String, Layout> layouts = new HashMap<>();
        for (Map.Entry<String, JsonObject> entry : rawNodes.entrySet()) {
            String id = entry.getKey();
            JsonObject json = entry.getValue();
            try {
                String knot = GsonHelper.getAsString(json, "entry");
                if (id.length() > 256 || knot.length() > 256 || !runner.hasEntry(knot)) {
                    throw new IllegalArgumentException("Story entry does not exist: " + knot);
                }
                List<String> links = new ArrayList<>();
                if (json.has("links")) {
                    for (JsonElement link : json.getAsJsonArray("links")) {
                        links.add(link.getAsString());
                    }
                }
                ResourceLocation image =
                        json.has("image") ? ResourceLocation.parse(GsonHelper.getAsString(json, "image")) : null;
                if (image != null
                        && clientImages != null
                        && clientImages.getResource(image).isEmpty()) {
                    throw new IllegalArgumentException("Story image does not exist: " + image);
                }
                int imageWidth = GsonHelper.getAsInt(json, "image_width", 256);
                int imageHeight = GsonHelper.getAsInt(json, "image_height", 256);
                if (imageWidth < 1 || imageWidth > 4096 || imageHeight < 1 || imageHeight > 4096) {
                    throw new IllegalArgumentException("Invalid story image size");
                }
                definitions.put(
                        id,
                        new Node(
                                id,
                                knot,
                                0,
                                List.copyOf(links),
                                0,
                                0,
                                Component.literal(GsonHelper.getAsString(json, "title", knot)),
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
        if (definitions.isEmpty() || definitions.size() > 128) {
            throw new IOException("Story node directory must contain 1-128 nodes");
        }
        Map<String, Placed> positions = new HashMap<>();
        List<Node> nodes = new ArrayList<>();
        for (Node node : definitions.values()) {
            for (String link : node.links()) {
                if (link.equals(node.id()) || !definitions.containsKey(link)) {
                    throw new IOException("Invalid story link reference: " + node.id() + " -> " + link);
                }
            }
            node.visibleWhen().validate(definitions.keySet(), runner);
            node.availableWhen().validate(definitions.keySet(), runner);
            Placed placed = resolve(node.id(), layouts, positions, new HashSet<>());
            nodes.add(new Node(
                    node.id(),
                    node.entry(),
                    placed.depth(),
                    node.links(),
                    placed.x(),
                    placed.y(),
                    node.title(),
                    node.visibleWhen(),
                    node.availableWhen(),
                    node.tip(),
                    node.image(),
                    node.imageWidth(),
                    node.imageHeight()));
        }
        nodes.sort(Comparator.comparingInt(Node::x)
                .thenComparingInt(Node::depth)
                .thenComparingInt(Node::y)
                .thenComparing(Node::id));
        Tree tree = new Tree(language, List.copyOf(nodes), program, List.copyOf(scriptServerCalls));
        if (tree.inventoryKeys().size() > 128) {
            throw new IOException("Inventory conditions must not exceed 128 entries");
        }
        return tree;
    }

    public List<String> inventoryKeys() {
        return nodes.stream()
                .flatMap(node -> Stream.concat(
                        node.visibleWhen().inventoryKeys().stream(), node.availableWhen().inventoryKeys().stream()))
                .distinct()
                .toList();
    }

    public List<StoryFunctionCall> serverFunctionCalls() {
        return Stream.concat(
                        scriptServerCalls.stream(),
                        nodes.stream()
                                .flatMap(node -> Stream.concat(
                                        node.visibleWhen().serverFunctionCalls().stream(),
                                        node.availableWhen().serverFunctionCalls().stream())))
                .distinct()
                .toList();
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

    private static Placed resolve(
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
            Placed parent = resolve(layout.relativeTo(), layouts, positions, visiting);
            placed = new Placed(parent.x() + layout.dx(), parent.y() + layout.dy(), parent.depth() + 1);
        }
        if (Math.abs((long) placed.x()) > 4096 || Math.abs((long) placed.y()) > 4096) {
            throw new IllegalArgumentException("Layout coordinates out of range: " + id);
        }
        visiting.remove(id);
        positions.put(id, placed);
        return placed;
    }
}
