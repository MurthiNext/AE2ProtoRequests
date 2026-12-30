package com.murthinext.ae2pr.item.proto_terminal.story.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;

/**
 * 剧情节点 JSON 解析与相对锚点布局求解。
 */
final class NodeLayoutParser {

    private static final int STEP_X = 168;
    private static final int STEP_Y = 70;
    private static final Pattern DOCUMENT_KEY = Pattern.compile("[a-z0-9_./-]+");

    private record Layout(Integer x, Integer y, String relativeTo, int dx, int dy) {}

    private record Placed(int x, int y, int depth) {}

    private NodeLayoutParser() {}

    static List<StoryPack.NodeDefinition> parse(Map<String, JsonObject> rawNodes) throws IOException {
        Map<String, StoryPack.NodeDefinition> definitions = new LinkedHashMap<>();
        Map<String, Layout> layouts = new HashMap<>();
        for (Map.Entry<String, JsonObject> entry : rawNodes.entrySet()) {
            String id = entry.getKey();
            JsonObject json = entry.getValue();
            try {
                if (id.length() > 256) {
                    throw new IllegalArgumentException("Story node id is too long: " + id);
                }
                StoryNodeKind kind = StoryNodeKind.parse(GsonHelper.getAsString(json, "type", ""));
                String entryName = GsonHelper.getAsString(json, "entry");
                if (entryName.isBlank() || entryName.length() > 256) {
                    throw new IllegalArgumentException("Invalid story node entry: " + entryName);
                }
                List<String> links = new ArrayList<>();
                if (json.has("links")) {
                    for (JsonElement link : json.getAsJsonArray("links")) {
                        links.add(link.getAsString());
                    }
                }
                if (kind == StoryNodeKind.DOCUMENT) {
                    if (!links.isEmpty()) {
                        throw new IllegalArgumentException("Document node must not declare links");
                    }
                    validateDocumentEntry(entryName);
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
                        new StoryPack.NodeDefinition(
                                id,
                                kind,
                                entryName,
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
        List<StoryPack.NodeDefinition> resolved = new ArrayList<>(definitions.size());
        for (StoryPack.NodeDefinition node : definitions.values()) {
            for (String link : node.links()) {
                StoryPack.NodeDefinition target = definitions.get(link);
                if (link.equals(node.id()) || target == null) {
                    throw new IOException("Invalid story link reference: " + node.id() + " -> " + link);
                }
                if (target.isDocument()) {
                    throw new IOException("Story node cannot link to document node: " + node.id() + " -> " + link);
                }
            }
            Placed placed = resolveLayout(node.id(), layouts, positions, new HashSet<>());
            resolved.add(new StoryPack.NodeDefinition(
                    node.id(),
                    node.kind(),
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
        resolved.sort(Comparator.comparingInt(StoryPack.NodeDefinition::x)
                .thenComparingInt(StoryPack.NodeDefinition::depth)
                .thenComparingInt(StoryPack.NodeDefinition::y)
                .thenComparing(StoryPack.NodeDefinition::id));
        return List.copyOf(resolved);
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

    private static void validateDocumentEntry(String key) {
        if (key == null
                || key.isBlank()
                || key.length() > 256
                || key.startsWith("/")
                || key.endsWith("/")
                || key.contains("..")
                || !DOCUMENT_KEY.matcher(key).matches()) {
            throw new IllegalArgumentException("Invalid document entry: " + key);
        }
    }
}
