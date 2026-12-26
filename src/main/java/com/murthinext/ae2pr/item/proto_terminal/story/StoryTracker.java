package com.murthinext.ae2pr.item.proto_terminal.story;

import com.google.gson.JsonPrimitive;
import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.core.network.ModNetwork;
import com.murthinext.ae2pr.item.proto_terminal.network.StoryUnlockPacket;
import com.murthinext.ae2pr.item.proto_terminal.story.runtime.StoryFunction;
import com.murthinext.ae2pr.item.proto_terminal.story.runtime.StoryFunctionCall;
import com.murthinext.ae2pr.item.proto_terminal.story.runtime.StoryFunctions;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TagsUpdatedEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.AdvancementEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * 服务端常驻剧情节点持久跟踪器。
 *
 * <p>基于倒排索引 + BitSet 自衰减活跃集 + 事件标脏合并，实现节点级 {@code visible_when}
 * 与 {@code available_when} 的持久锁存，并将权威结果同步给客户端。
 */
@Mod.EventBusSubscriber(modid = ae2pr.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class StoryTracker {

    private static final int POLL_BUCKET_MASK = 31;

    private static final class PlayerState {

        private final BitSet pendingReveal;
        private final BitSet pendingUnlock;
        private final BitSet dirtyNodes;
        private final BitSet dirtyInventoryNodes;
        private boolean inventoryDirty;

        private PlayerState(int nodeCount) {
            this.pendingReveal = new BitSet(nodeCount);
            this.pendingUnlock = new BitSet(nodeCount);
            this.dirtyNodes = new BitSet(nodeCount);
            this.dirtyInventoryNodes = new BitSet(nodeCount);
        }

        private boolean isAllDone() {
            return pendingReveal.isEmpty() && pendingUnlock.isEmpty();
        }

        private boolean isPending(int nodeIndex) {
            return pendingReveal.get(nodeIndex) || pendingUnlock.get(nodeIndex);
        }
    }

    private static StoryPack indexedPack;
    private static StoryTriggerIndex index;
    private static final Map<UUID, PlayerState> states = new HashMap<>();
    private static final Set<UUID> dirtyPlayers = new LinkedHashSet<>();
    private static final Set<UUID> polledPlayers = new LinkedHashSet<>();
    private static int serverTick;

    private StoryTracker() {}

    public static void onInventorySlotChanged(ServerPlayer player, ItemStack stack) {
        if (player == null || player instanceof FakePlayer) {
            return;
        }
        PlayerState state = states.get(player.getUUID());
        if (state == null || state.isAllDone()) {
            return;
        }
        StoryTriggerIndex currentIndex = ensureIndex();
        int[] candidates = stack.isEmpty() ? currentIndex.negatedInventoryNodes() : currentIndex.nodesForItem(stack);
        if (candidates.length == 0) {
            return;
        }
        boolean matched = false;
        for (int nodeIndex : candidates) {
            if (state.isPending(nodeIndex)) {
                state.dirtyInventoryNodes.set(nodeIndex);
                matched = true;
            }
        }
        if (matched) {
            state.inventoryDirty = true;
            dirtyPlayers.add(player.getUUID());
        }
    }

    public static void onProgressUpdated(ServerPlayer player) {
        if (player == null || player instanceof FakePlayer) {
            return;
        }
        StoryTriggerIndex currentIndex = ensureIndex();
        PlayerState state = states.get(player.getUUID());
        if (state == null) {
            syncInitial(player);
            return;
        }
        if (state.isAllDone()) {
            return;
        }
        BitSet targets = new BitSet(currentIndex.nodeCount());
        for (int nodeIndex : currentIndex.progressNodes()) {
            if (state.isPending(nodeIndex)) {
                targets.set(nodeIndex);
            }
        }
        if (!targets.isEmpty()) {
            evaluateAndPush(player, state, currentIndex, targets, false);
        }
    }

    public static void ensureInitialized(ServerPlayer player) {
        if (player == null || player instanceof FakePlayer) {
            return;
        }
        if (!states.containsKey(player.getUUID())) {
            syncInitial(player);
        }
    }

    public static void onProgressReset(ServerPlayer player) {
        if (player == null || player instanceof FakePlayer) {
            return;
        }
        syncInitial(player);
    }

    public static void onServerPackReloaded(MinecraftServer server) {
        StoryPack current = StoryPack.server();
        indexedPack = current;
        index = StoryTriggerIndex.compile(current);
        states.clear();
        dirtyPlayers.clear();
        polledPlayers.clear();
        if (server == null) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!(player instanceof FakePlayer)) {
                syncInitial(player);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !(player instanceof FakePlayer)) {
            syncInitial(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            UUID id = player.getUUID();
            states.remove(id);
            dirtyPlayers.remove(id);
            polledPlayers.remove(id);
            UnlockTracker.unwatch(player);
        }
    }

    @SubscribeEvent
    public static void onAdvancementEarned(AdvancementEvent.AdvancementEarnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer) {
            return;
        }
        markDirtyNodes(player, ensureIndex().nodesForAdvancement(event.getAdvancement().getId()));
    }

    @SubscribeEvent
    public static void onBlockBroken(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || player instanceof FakePlayer) {
            return;
        }
        markDirtyNodes(player, ensureIndex().nodesForMinedBlock(event.getState().getBlock()));
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer) {
            return;
        }
        markDirtyNodes(player, ensureIndex().nodesForKilledEntity(event.getEntity().getType()));
    }

    @SubscribeEvent
    public static void onDimensionChanged(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer) {
            return;
        }
        markDirtyNodes(player, ensureIndex().dimensionNodes());
    }

    @SubscribeEvent
    public static void onTagsUpdated(TagsUpdatedEvent event) {
        if (event.getUpdateCause() == TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD && index != null) {
            index.refreshTags();
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        serverTick++;
        StoryTriggerIndex currentIndex = index;
        if (currentIndex == null) {
            return;
        }
        MinecraftServer server = event.getServer();
        if (!dirtyPlayers.isEmpty()) {
            List<UUID> batch = new ArrayList<>(dirtyPlayers);
            dirtyPlayers.clear();
            for (UUID playerId : batch) {
                PlayerState state = states.get(playerId);
                ServerPlayer player = server.getPlayerList().getPlayer(playerId);
                if (state == null || player == null) {
                    removePlayer(playerId);
                    continue;
                }
                BitSet targets = new BitSet(currentIndex.nodeCount());
                targets.or(state.dirtyNodes);
                state.dirtyNodes.clear();
                boolean scanInventory = state.inventoryDirty;
                if (scanInventory) {
                    targets.or(state.dirtyInventoryNodes);
                    state.dirtyInventoryNodes.clear();
                    state.inventoryDirty = false;
                }
                if (!targets.isEmpty()) {
                    evaluateAndPush(player, state, currentIndex, targets, scanInventory);
                }
            }
        }
        if (!polledPlayers.isEmpty()) {
            int[] polledNodes = currentIndex.polledNodes();
            if (polledNodes.length == 0) {
                polledPlayers.clear();
                return;
            }
            int bucket = serverTick & POLL_BUCKET_MASK;
            List<UUID> stale = null;
            List<UUID> snapshot = new ArrayList<>(polledPlayers);
            for (UUID playerId : snapshot) {
                ServerPlayer player = server.getPlayerList().getPlayer(playerId);
                PlayerState state = states.get(playerId);
                if (player == null || state == null) {
                    if (stale == null) {
                        stale = new ArrayList<>();
                    }
                    stale.add(playerId);
                    continue;
                }
                if ((player.getId() & POLL_BUCKET_MASK) != bucket) {
                    continue;
                }
                BitSet targets = new BitSet(currentIndex.nodeCount());
                for (int nodeIndex : polledNodes) {
                    if (state.isPending(nodeIndex)) {
                        targets.set(nodeIndex);
                    }
                }
                if (targets.isEmpty()) {
                    if (stale == null) {
                        stale = new ArrayList<>();
                    }
                    stale.add(playerId);
                } else {
                    evaluateAndPush(player, state, currentIndex, targets, false);
                }
            }
            if (stale != null) {
                stale.forEach(polledPlayers::remove);
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        states.clear();
        dirtyPlayers.clear();
        polledPlayers.clear();
        indexedPack = null;
        index = null;
        serverTick = 0;
    }

    private static StoryTriggerIndex ensureIndex() {
        StoryPack current = StoryPack.server();
        if (indexedPack != current || index == null) {
            indexedPack = current;
            index = StoryTriggerIndex.compile(current);
        }
        return index;
    }

    private static void syncInitial(ServerPlayer player) {
        StoryTriggerIndex currentIndex = ensureIndex();
        ProgressStore store = ProgressStore.get(player.server);
        Progress progress = store.get(player.getUUID());
        PlayerState state = buildState(currentIndex, progress);
        states.put(player.getUUID(), state);
        dirtyPlayers.remove(player.getUUID());

        BitSet allPending = new BitSet(currentIndex.nodeCount());
        allPending.or(state.pendingReveal);
        allPending.or(state.pendingUnlock);
        if (!allPending.isEmpty()) {
            evaluateNodes(player, state, currentIndex, store, progress, allPending, false);
        }
        updatePolledMembership(player.getUUID(), state, currentIndex);

        Progress latest = store.get(player.getUUID());
        ModNetwork.sendToPlayer(player, new StoryUnlockPacket(latest.revealedNodes, latest.unlockedNodes));
    }

    private static PlayerState buildState(StoryTriggerIndex currentIndex, Progress progress) {
        List<StoryPack.NodeDefinition> nodes = currentIndex.nodes();
        PlayerState state = new PlayerState(nodes.size());
        for (int i = 0; i < nodes.size(); i++) {
            String id = nodes.get(i).id();
            Progress.NodeProgress nodeProgress = progress.nodes.get(id);
            boolean finished = nodeProgress != null && nodeProgress.finished;
            boolean unlocked = finished || progress.unlockedNodes.contains(id);
            boolean revealed = unlocked || progress.revealedNodes.contains(id);
            if (!revealed) {
                state.pendingReveal.set(i);
            }
            if (!unlocked) {
                state.pendingUnlock.set(i);
            }
        }
        return state;
    }

    private static void markDirtyNodes(ServerPlayer player, int[] candidates) {
        if (candidates.length == 0) {
            return;
        }
        PlayerState state = states.get(player.getUUID());
        if (state == null || state.isAllDone()) {
            return;
        }
        boolean matched = false;
        for (int nodeIndex : candidates) {
            if (state.isPending(nodeIndex)) {
                state.dirtyNodes.set(nodeIndex);
                matched = true;
            }
        }
        if (matched) {
            dirtyPlayers.add(player.getUUID());
        }
    }

    private static void evaluateAndPush(
            ServerPlayer player,
            PlayerState state,
            StoryTriggerIndex currentIndex,
            BitSet targets,
            boolean preloadInventory) {
        ProgressStore store = ProgressStore.get(player.server);
        Progress progress = store.get(player.getUUID());
        boolean changed = evaluateNodes(player, state, currentIndex, store, progress, targets, preloadInventory);
        updatePolledMembership(player.getUUID(), state, currentIndex);
        if (changed) {
            Progress latest = store.get(player.getUUID());
            ModNetwork.sendToPlayer(player, new StoryUnlockPacket(latest.revealedNodes, latest.unlockedNodes));
        }
    }

    private static boolean evaluateNodes(
            ServerPlayer player,
            PlayerState state,
            StoryTriggerIndex currentIndex,
            ProgressStore store,
            Progress progress,
            BitSet targets,
            boolean preloadInventory) {
        Set<String> newRevealed = new LinkedHashSet<>();
        Set<String> newUnlocked = new LinkedHashSet<>();
        StoryPack pack = StoryPack.server();
        LazyEvalContext context = new LazyEvalContext(
                player,
                pack,
                progress,
                currentIndex,
                preloadInventory ? currentIndex.scanInventory(player) : null);

        List<StoryPack.NodeDefinition> nodes = currentIndex.nodes();
        for (int idx = targets.nextSetBit(0); idx >= 0; idx = targets.nextSetBit(idx + 1)) {
            StoryPack.NodeDefinition node = nodes.get(idx);
            String id = node.id();
            Progress.NodeProgress nodeProgress = progress.nodes.get(id);
            boolean finished = nodeProgress != null && nodeProgress.finished;

            boolean revealed = !state.pendingReveal.get(idx);
            if (!revealed && (finished || node.visibleWhen().matches(context))) {
                revealed = true;
                state.pendingReveal.clear(idx);
                newRevealed.add(id);
            }
            if (revealed && state.pendingUnlock.get(idx) && (finished || node.availableWhen().matches(context))) {
                state.pendingUnlock.clear(idx);
                newUnlocked.add(id);
            }
        }
        return store.recordLatchedNodes(player.getUUID(), newRevealed, newUnlocked);
    }

    private static void updatePolledMembership(UUID playerId, PlayerState state, StoryTriggerIndex currentIndex) {
        for (int nodeIndex : currentIndex.polledNodes()) {
            if (state.isPending(nodeIndex)) {
                polledPlayers.add(playerId);
                return;
            }
        }
        polledPlayers.remove(playerId);
    }

    private static void removePlayer(UUID playerId) {
        states.remove(playerId);
        dirtyPlayers.remove(playerId);
        polledPlayers.remove(playerId);
    }

    private static final class LazyEvalContext implements Condition.ServerEvalContext {

        private final ServerPlayer player;
        private final StoryPack pack;
        private final Progress progress;
        private final StoryTriggerIndex index;
        private StoryTriggerIndex.InventorySnapshot inventorySnapshot;
        private Map<String, Object> functionCache;

        private LazyEvalContext(
                ServerPlayer player,
                StoryPack pack,
                Progress progress,
                StoryTriggerIndex index,
                StoryTriggerIndex.InventorySnapshot inventorySnapshot) {
            this.player = player;
            this.pack = pack;
            this.progress = progress;
            this.index = index;
            this.inventorySnapshot = inventorySnapshot;
        }

        private StoryTriggerIndex.InventorySnapshot inventory() {
            if (inventorySnapshot == null) {
                inventorySnapshot = index.scanInventory(player);
            }
            return inventorySnapshot;
        }

        @Override
        public boolean completed(String nodeId) {
            Progress.NodeProgress node = progress.nodes.get(nodeId);
            return node != null && node.finished;
        }

        @Override
        public Object variable(String name) {
            JsonPrimitive saved = progress.variables.get(name);
            if (saved != null) {
                return Runner.primitiveValue(saved);
            }
            return pack.defaultVariable(name);
        }

        @Override
        public Object evaluateFunction(StoryFunctionCall call) {
            if (functionCache != null && functionCache.containsKey(call.key())) {
                return functionCache.get(call.key());
            }
            Object result = computeFunction(call);
            if (functionCache == null) {
                functionCache = new HashMap<>();
            }
            functionCache.put(call.key(), result);
            return result;
        }

        private Object computeFunction(StoryFunctionCall call) {
            String name = call.name();
            if ("item_count".equals(name) && call.args().size() == 1) {
                ResourceLocation id = ResourceLocation.tryParse(call.toArgs().stringAt(0));
                Item item = id == null ? null : ForgeRegistries.ITEMS.getValue(id);
                return inventory().countItem(item);
            }
            if ("has_item".equals(name) && call.args().size() == 2) {
                ResourceLocation id = ResourceLocation.tryParse(call.toArgs().stringAt(0));
                Item item = id == null ? null : ForgeRegistries.ITEMS.getValue(id);
                int required = Math.max(1, call.toArgs().intAt(1));
                return inventory().countItem(item) >= required;
            }
            if ("tag_item_count".equals(name) && call.args().size() == 1) {
                ResourceLocation id = ResourceLocation.tryParse(call.toArgs().stringAt(0));
                TagKey<Item> tag = id == null ? null : TagKey.create(Registries.ITEM, id);
                return inventory().countTag(tag);
            }
            Optional<StoryFunction> fn = StoryFunctions.get(name);
            if (fn.isEmpty()) {
                return null;
            }
            return StoryFunctions.evaluateOnServer(player, call).orElse(fn.get().defaultValue());
        }

        @Override
        public boolean matchesInventory(String key) {
            return index.matchesInventoryCondition(key, inventory());
        }
    }
}
