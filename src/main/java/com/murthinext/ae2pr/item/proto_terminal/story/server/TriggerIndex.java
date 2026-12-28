package com.murthinext.ae2pr.item.proto_terminal.story.server;

import com.murthinext.ae2pr.item.proto_terminal.story.model.Condition;
import com.murthinext.ae2pr.item.proto_terminal.story.model.InventoryRequirement;
import com.murthinext.ae2pr.item.proto_terminal.story.model.StoryPack;
import com.murthinext.ae2pr.item.proto_terminal.story.runtime.StoryFunctionCall;
import it.unimi.dsi.fastutil.ints.IntLinkedOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.tags.ITag;
import net.minecraftforge.registries.tags.ITagManager;

// 剧情节点条件的只读倒排索引，供服务端持久跟踪器按触发源进行 O(1) 过滤
final class TriggerIndex {

    private static final int[] EMPTY_INT_ARRAY = new int[0];

    record InventorySnapshot(Map<Item, Integer> itemCounts, Map<TagKey<Item>, Integer> tagCounts) {

        int countItem(Item item) {
            return item == null ? 0 : itemCounts.getOrDefault(item, 0);
        }

        int countTag(TagKey<Item> tag) {
            return tag == null ? 0 : tagCounts.getOrDefault(tag, 0);
        }
    }

    private final List<StoryPack.NodeDefinition> nodes;
    private final Map<String, InventoryRequirement> parsedInventoryConditions;
    private final Map<String, Item> resolvedConditionItems;
    private final Map<String, TagKey<Item>> resolvedConditionTags;
    private final Set<Item> trackedItems;
    private final Set<TagKey<Item>> trackedTags;
    private final Map<Item, int[]> directItemNodes;
    private final Map<TagKey<Item>, int[]> tagNodes;
    private final int[] negatedInventoryNodes;
    private final Map<ResourceLocation, int[]> advancementNodes;
    private final Map<Block, int[]> minedBlockNodes;
    private final Map<EntityType<?>, int[]> killedEntityNodes;
    private final int[] dimensionNodes;
    private final int[] progressNodes;
    private final int[] polledNodes;
    private volatile Map<Item, int[]> expandedItemNodes;
    private volatile boolean tagsExpanded;

    private TriggerIndex(
            List<StoryPack.NodeDefinition> nodes,
            Map<String, InventoryRequirement> parsedInventoryConditions,
            Map<String, Item> resolvedConditionItems,
            Map<String, TagKey<Item>> resolvedConditionTags,
            Set<Item> trackedItems,
            Set<TagKey<Item>> trackedTags,
            Map<Item, int[]> directItemNodes,
            Map<TagKey<Item>, int[]> tagNodes,
            int[] negatedInventoryNodes,
            Map<ResourceLocation, int[]> advancementNodes,
            Map<Block, int[]> minedBlockNodes,
            Map<EntityType<?>, int[]> killedEntityNodes,
            int[] dimensionNodes,
            int[] progressNodes,
            int[] polledNodes) {
        this.nodes = nodes;
        this.parsedInventoryConditions = parsedInventoryConditions;
        this.resolvedConditionItems = resolvedConditionItems;
        this.resolvedConditionTags = resolvedConditionTags;
        this.trackedItems = trackedItems;
        this.trackedTags = trackedTags;
        this.directItemNodes = directItemNodes;
        this.tagNodes = tagNodes;
        this.negatedInventoryNodes = negatedInventoryNodes;
        this.advancementNodes = advancementNodes;
        this.minedBlockNodes = minedBlockNodes;
        this.killedEntityNodes = killedEntityNodes;
        this.dimensionNodes = dimensionNodes;
        this.progressNodes = progressNodes;
        this.polledNodes = polledNodes;
        this.expandedItemNodes = directItemNodes;
    }

    static TriggerIndex compile(StoryPack pack) {
        List<StoryPack.NodeDefinition> nodes = pack.nodeDefinitions();
        Map<String, InventoryRequirement> parsedInventory = new LinkedHashMap<>();
        Map<String, Item> conditionItems = new HashMap<>();
        Map<String, TagKey<Item>> conditionTags = new HashMap<>();
        Set<Item> trackedItems = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<TagKey<Item>> trackedTags = new LinkedHashSet<>();

        Map<Item, IntSet> itemMap = new IdentityHashMap<>();
        Map<TagKey<Item>, IntSet> tagMap = new LinkedHashMap<>();
        IntSet negatedInventory = new IntLinkedOpenHashSet();
        Map<ResourceLocation, IntSet> advancementMap = new HashMap<>();
        Map<Block, IntSet> minedBlockMap = new IdentityHashMap<>();
        Map<EntityType<?>, IntSet> killedEntityMap = new IdentityHashMap<>();
        IntSet dimensionSet = new IntLinkedOpenHashSet();
        IntSet progressSet = new IntLinkedOpenHashSet();
        IntSet polledSet = new IntLinkedOpenHashSet();

        Collector collector = new Collector(
                parsedInventory,
                conditionItems,
                conditionTags,
                trackedItems,
                trackedTags,
                itemMap,
                tagMap,
                negatedInventory,
                advancementMap,
                minedBlockMap,
                killedEntityMap,
                dimensionSet,
                progressSet,
                polledSet);

        for (int i = 0; i < nodes.size(); i++) {
            StoryPack.NodeDefinition node = nodes.get(i);
            collector.collect(node.visibleWhen(), i, false);
            collector.collect(node.availableWhen(), i, false);
        }

        TriggerIndex compiled = new TriggerIndex(
                nodes,
                Collections.unmodifiableMap(parsedInventory),
                Collections.unmodifiableMap(conditionItems),
                Collections.unmodifiableMap(conditionTags),
                Collections.unmodifiableSet(trackedItems),
                Collections.unmodifiableSet(trackedTags),
                freezeIdentityMap(itemMap),
                freezeHashMap(tagMap),
                toIntArray(negatedInventory),
                freezeHashMap(advancementMap),
                freezeIdentityMap(minedBlockMap),
                freezeIdentityMap(killedEntityMap),
                toIntArray(dimensionSet),
                toIntArray(progressSet),
                toIntArray(polledSet));
        compiled.refreshTags();
        return compiled;
    }

    void refreshTags() {
        if (tagNodes.isEmpty()) {
            expandedItemNodes = directItemNodes;
            tagsExpanded = true;
            return;
        }
        ITagManager<Item> manager = ForgeRegistries.ITEMS.tags();
        if (manager == null) {
            expandedItemNodes = directItemNodes;
            tagsExpanded = false;
            return;
        }
        Map<Item, IntSet> merged = new IdentityHashMap<>();
        for (Map.Entry<Item, int[]> entry : directItemNodes.entrySet()) {
            IntSet set = merged.computeIfAbsent(entry.getKey(), key -> new IntLinkedOpenHashSet());
            for (int idx : entry.getValue()) {
                set.add(idx);
            }
        }
        boolean anyTagPopulated = false;
        for (Map.Entry<TagKey<Item>, int[]> entry : tagNodes.entrySet()) {
            ITag<Item> tag = manager.getTag(entry.getKey());
            if (!tag.isEmpty()) {
                anyTagPopulated = true;
            }
            for (Item item : tag) {
                IntSet set = merged.computeIfAbsent(item, key -> new IntLinkedOpenHashSet());
                for (int idx : entry.getValue()) {
                    set.add(idx);
                }
            }
        }
        expandedItemNodes = freezeIdentityMap(merged);
        tagsExpanded = anyTagPopulated;
    }

    List<StoryPack.NodeDefinition> nodes() {
        return nodes;
    }

    int nodeCount() {
        return nodes.size();
    }

    int[] nodesForItem(ItemStack stack) {
        if (stack.isEmpty()) {
            return EMPTY_INT_ARRAY;
        }
        Item item = stack.getItem();
        if (tagsExpanded || tagNodes.isEmpty()) {
            return expandedItemNodes.getOrDefault(item, EMPTY_INT_ARRAY);
        }
        IntSet matched = null;
        int[] direct = directItemNodes.get(item);
        if (direct != null) {
            matched = new IntLinkedOpenHashSet();
            for (int idx : direct) {
                matched.add(idx);
            }
        }
        for (Map.Entry<TagKey<Item>, int[]> entry : tagNodes.entrySet()) {
            if (stack.is(entry.getKey())) {
                if (matched == null) {
                    matched = new IntLinkedOpenHashSet();
                }
                for (int idx : entry.getValue()) {
                    matched.add(idx);
                }
            }
        }
        return matched == null ? EMPTY_INT_ARRAY : matched.toIntArray();
    }

    int[] negatedInventoryNodes() {
        return negatedInventoryNodes;
    }

    int[] nodesForAdvancement(ResourceLocation id) {
        return advancementNodes.getOrDefault(id, EMPTY_INT_ARRAY);
    }

    int[] nodesForMinedBlock(Block block) {
        return minedBlockNodes.getOrDefault(block, EMPTY_INT_ARRAY);
    }

    int[] nodesForKilledEntity(EntityType<?> entityType) {
        return killedEntityNodes.getOrDefault(entityType, EMPTY_INT_ARRAY);
    }

    int[] dimensionNodes() {
        return dimensionNodes;
    }

    int[] progressNodes() {
        return progressNodes;
    }

    int[] polledNodes() {
        return polledNodes;
    }

    boolean matchesInventoryCondition(String key, InventorySnapshot snapshot) {
        InventoryRequirement condition = parsedInventoryConditions.get(key);
        if (condition == null) {
            return false;
        }
        if (condition.tag()) {
            return snapshot.countTag(resolvedConditionTags.get(key)) >= condition.count();
        }
        return snapshot.countItem(resolvedConditionItems.get(key)) >= condition.count();
    }

    // 单遍遍历玩家 41 格背包，一次性统计所有条件关心的物品与标签总数
    InventorySnapshot scanInventory(ServerPlayer player) {
        if (trackedItems.isEmpty() && trackedTags.isEmpty()) {
            return new InventorySnapshot(Map.of(), Map.of());
        }
        Map<Item, Integer> itemCounts = trackedItems.isEmpty() ? Map.of() : new IdentityHashMap<>();
        Map<TagKey<Item>, Integer> tagCounts = trackedTags.isEmpty() ? Map.of() : new HashMap<>();
        accumulate(player.getInventory().items, itemCounts, tagCounts);
        accumulate(player.getInventory().armor, itemCounts, tagCounts);
        accumulate(player.getInventory().offhand, itemCounts, tagCounts);
        return new InventorySnapshot(itemCounts, tagCounts);
    }

    private void accumulate(
            Iterable<ItemStack> stacks, Map<Item, Integer> itemCounts, Map<TagKey<Item>, Integer> tagCounts) {
        for (ItemStack stack : stacks) {
            if (stack.isEmpty()) {
                continue;
            }
            int count = stack.getCount();
            if (!trackedItems.isEmpty()) {
                Item item = stack.getItem();
                if (trackedItems.contains(item)) {
                    itemCounts.merge(item, count, Integer::sum);
                }
            }
            if (!trackedTags.isEmpty()) {
                for (TagKey<Item> tag : trackedTags) {
                    if (stack.is(tag)) {
                        tagCounts.merge(tag, count, Integer::sum);
                    }
                }
            }
        }
    }

    private static <K> Map<K, int[]> freezeIdentityMap(Map<K, IntSet> source) {
        if (source.isEmpty()) {
            return Map.of();
        }
        Map<K, int[]> result = new IdentityHashMap<>(source.size());
        for (Map.Entry<K, IntSet> entry : source.entrySet()) {
            result.put(entry.getKey(), entry.getValue().toIntArray());
        }
        return Collections.unmodifiableMap(result);
    }

    private static <K> Map<K, int[]> freezeHashMap(Map<K, IntSet> source) {
        if (source.isEmpty()) {
            return Map.of();
        }
        Map<K, int[]> result = new HashMap<>(source.size());
        for (Map.Entry<K, IntSet> entry : source.entrySet()) {
            result.put(entry.getKey(), entry.getValue().toIntArray());
        }
        return Collections.unmodifiableMap(result);
    }

    private static int[] toIntArray(IntSet set) {
        return set.isEmpty() ? EMPTY_INT_ARRAY : set.toIntArray();
    }

    private static final class Collector {

        private final Map<String, InventoryRequirement> parsedInventory;
        private final Map<String, Item> conditionItems;
        private final Map<String, TagKey<Item>> conditionTags;
        private final Set<Item> trackedItems;
        private final Set<TagKey<Item>> trackedTags;
        private final Map<Item, IntSet> itemMap;
        private final Map<TagKey<Item>, IntSet> tagMap;
        private final IntSet negatedInventory;
        private final Map<ResourceLocation, IntSet> advancementMap;
        private final Map<Block, IntSet> minedBlockMap;
        private final Map<EntityType<?>, IntSet> killedEntityMap;
        private final IntSet dimensionSet;
        private final IntSet progressSet;
        private final IntSet polledSet;

        private Collector(
                Map<String, InventoryRequirement> parsedInventory,
                Map<String, Item> conditionItems,
                Map<String, TagKey<Item>> conditionTags,
                Set<Item> trackedItems,
                Set<TagKey<Item>> trackedTags,
                Map<Item, IntSet> itemMap,
                Map<TagKey<Item>, IntSet> tagMap,
                IntSet negatedInventory,
                Map<ResourceLocation, IntSet> advancementMap,
                Map<Block, IntSet> minedBlockMap,
                Map<EntityType<?>, IntSet> killedEntityMap,
                IntSet dimensionSet,
                IntSet progressSet,
                IntSet polledSet) {
            this.parsedInventory = parsedInventory;
            this.conditionItems = conditionItems;
            this.conditionTags = conditionTags;
            this.trackedItems = trackedItems;
            this.trackedTags = trackedTags;
            this.itemMap = itemMap;
            this.tagMap = tagMap;
            this.negatedInventory = negatedInventory;
            this.advancementMap = advancementMap;
            this.minedBlockMap = minedBlockMap;
            this.killedEntityMap = killedEntityMap;
            this.dimensionSet = dimensionSet;
            this.progressSet = progressSet;
            this.polledSet = polledSet;
        }

        private void collect(Condition condition, int nodeIndex, boolean negated) {
            if (condition instanceof Condition.Constant) {
                return;
            }
            if (condition instanceof Condition.Group group) {
                for (Condition child : group.conditions()) {
                    collect(child, nodeIndex, negated);
                }
                return;
            }
            if (condition instanceof Condition.Not not) {
                collect(not.condition(), nodeIndex, !negated);
                return;
            }
            if (condition instanceof Condition.Completed || condition instanceof Condition.Variable) {
                progressSet.add(nodeIndex);
                return;
            }
            if (condition instanceof Condition.Inventory inventory) {
                registerInventoryKey(inventory.key(), nodeIndex, negated);
                return;
            }
            if (condition instanceof Condition.Function function) {
                registerFunction(function, nodeIndex, negated);
            }
        }

        private void registerInventoryKey(String key, int nodeIndex, boolean negated) {
            InventoryRequirement parsed = parsedInventory.computeIfAbsent(key, InventoryRequirement::parse);
            if (parsed == null) {
                return;
            }
            if (negated) {
                negatedInventory.add(nodeIndex);
            }
            if (parsed.tag()) {
                TagKey<Item> tag = conditionTags.computeIfAbsent(key, k -> parsed.resolveTag());
                if (tag != null) {
                    trackedTags.add(tag);
                    tagMap.computeIfAbsent(tag, k -> new IntLinkedOpenHashSet()).add(nodeIndex);
                }
            } else {
                Item item = conditionItems.computeIfAbsent(key, k -> parsed.resolveItem());
                if (item != null) {
                    trackedItems.add(item);
                    itemMap.computeIfAbsent(item, k -> new IntLinkedOpenHashSet())
                            .add(nodeIndex);
                }
            }
        }

        private void registerFunction(Condition.Function condition, int nodeIndex, boolean negated) {
            StoryFunctionCall call = condition.call();
            String name = call.name();
            boolean inventoryDecreaseSensitive =
                    negated || "at_most".equals(condition.operator()) || "equals".equals(condition.operator());
            switch (name) {
                case "story_completed" -> progressSet.add(nodeIndex);
                case "player_dimension" -> dimensionSet.add(nodeIndex);
                case "item_count", "has_item" -> {
                    Item item = resolveItemArg(call);
                    if (item != null) {
                        trackedItems.add(item);
                        itemMap.computeIfAbsent(item, k -> new IntLinkedOpenHashSet())
                                .add(nodeIndex);
                        if (inventoryDecreaseSensitive) {
                            negatedInventory.add(nodeIndex);
                        }
                    }
                }
                case "tag_item_count" -> {
                    TagKey<Item> tag = resolveTagArg(call);
                    if (tag != null) {
                        trackedTags.add(tag);
                        tagMap.computeIfAbsent(tag, k -> new IntLinkedOpenHashSet())
                                .add(nodeIndex);
                        if (inventoryDecreaseSensitive) {
                            negatedInventory.add(nodeIndex);
                        }
                    }
                }
                case "has_advancement" -> {
                    ResourceLocation id = resolveLocationArg(call);
                    if (id != null) {
                        advancementMap
                                .computeIfAbsent(id, k -> new IntLinkedOpenHashSet())
                                .add(nodeIndex);
                    }
                }
                case "stat_mined" -> {
                    ResourceLocation id = resolveLocationArg(call);
                    Block block = id == null ? null : ForgeRegistries.BLOCKS.getValue(id);
                    if (block != null) {
                        minedBlockMap
                                .computeIfAbsent(block, k -> new IntLinkedOpenHashSet())
                                .add(nodeIndex);
                    }
                }
                case "stat_killed" -> {
                    ResourceLocation id = resolveLocationArg(call);
                    EntityType<?> entity = id == null ? null : ForgeRegistries.ENTITY_TYPES.getValue(id);
                    if (entity != null) {
                        killedEntityMap
                                .computeIfAbsent(entity, k -> new IntLinkedOpenHashSet())
                                .add(nodeIndex);
                    }
                }
                default -> polledSet.add(nodeIndex);
            }
        }

        private static ResourceLocation resolveLocationArg(StoryFunctionCall call) {
            if (call.args().isEmpty()) {
                return null;
            }
            return ResourceLocation.tryParse(call.toArgs().stringAt(0));
        }

        private static Item resolveItemArg(StoryFunctionCall call) {
            ResourceLocation id = resolveLocationArg(call);
            return id == null ? null : ForgeRegistries.ITEMS.getValue(id);
        }

        private static TagKey<Item> resolveTagArg(StoryFunctionCall call) {
            ResourceLocation id = resolveLocationArg(call);
            return id == null ? null : TagKey.create(Registries.ITEM, id);
        }
    }
}
