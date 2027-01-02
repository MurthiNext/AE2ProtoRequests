package com.murthinext.ae2pr.core.mining;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.murthinext.ae2pr.api.Log;
import com.murthinext.ae2pr.api.mining.MiningEngineHook;
import com.murthinext.ae2pr.api.mining.MiningPoolEntry;
import com.murthinext.ae2pr.api.mining.MiningPoolSnapshot;
import com.murthinext.ae2pr.api.mining.MiningStratum;
import com.murthinext.ae2pr.api.mining.OreEntryFilter;
import com.murthinext.ae2pr.api.mining.OrePoolSource;
import com.murthinext.ae2pr.core.network.ModNetwork;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.server.ServerLifecycleHooks;

public final class MiningPoolManager extends SimpleJsonResourceReloadListener {

    private static final Gson GSON = new GsonBuilder().create();
    private static final String DIRECTORY = "ae2pr/mining_pools";

    private static final MiningPoolManager INSTANCE = new MiningPoolManager();

    private final SemiVoidMiningEngine engine = new SemiVoidMiningEngine(this);
    private final List<OrePoolSource> extraSources = new CopyOnWriteArrayList<>();
    private final List<OreEntryFilter> entryFilters = new CopyOnWriteArrayList<>();
    private volatile Map<ResourceLocation, List<MiningPoolRule>> rulesByDimension = Map.of();
    private final Map<ResourceLocation, DimensionMiningPool> poolsByDimension = new ConcurrentHashMap<>();
    private volatile MiningPoolSnapshot serverSnapshot = MiningPoolSnapshot.EMPTY;
    private volatile MiningPoolSnapshot clientSnapshot = MiningPoolSnapshot.EMPTY;
    private volatile boolean dirty = true;
    private final List<Consumer<MiningPoolSnapshot>> clientListeners = new CopyOnWriteArrayList<>();

    private MiningPoolManager() {
        super(GSON, DIRECTORY);
    }

    public static void install() {
        MiningEngineHook.install(INSTANCE.engine);
    }

    public static void registerSource(OrePoolSource source) {
        INSTANCE.extraSources.add(source);
    }

    public static void registerFilter(OreEntryFilter filter) {
        INSTANCE.entryFilters.add(filter);
    }

    @org.jetbrains.annotations.Nullable
    Predicate<MiningPoolEntry> entryFilterAt(ServerLevel level, BlockPos pos) {
        if (entryFilters.isEmpty()) {
            return null;
        }
        Predicate<MiningPoolEntry> combined = null;
        for (OreEntryFilter filter : entryFilters) {
            Predicate<MiningPoolEntry> current = filter.filterAt(level, pos);
            if (current == null) {
                continue;
            }
            combined = combined == null ? current : combined.and(current);
        }
        return combined;
    }

    public static void registerEvents(IEventBus eventBus) {
        eventBus.addListener(INSTANCE::onAddReloadListeners);
        eventBus.addListener(INSTANCE::onServerStarted);
        eventBus.addListener(INSTANCE::onDatapackSync);
        eventBus.addListener(INSTANCE::onServerStopped);
    }

    public static void addClientSnapshotListener(Consumer<MiningPoolSnapshot> listener) {
        INSTANCE.clientListeners.add(listener);
    }

    static void applyClientSnapshot(MiningPoolSnapshot snapshot) {
        INSTANCE.clientSnapshot = snapshot;
        for (Consumer<MiningPoolSnapshot> listener : INSTANCE.clientListeners) {
            listener.accept(snapshot);
        }
    }

    MiningPoolSnapshot clientSnapshot() {
        return clientSnapshot;
    }

    DimensionMiningPool poolFor(ServerLevel level) {
        ResourceLocation dimId = level.dimension().location();
        return poolsByDimension.computeIfAbsent(dimId, id -> buildDimensionPool(level, id));
    }

    @Override
    protected void apply(
            Map<ResourceLocation, JsonElement> objects, ResourceManager resourceManager, ProfilerFiller profiler) {
        Map<ResourceLocation, List<MiningPoolRule>> parsed = new LinkedHashMap<>();
        List<Map.Entry<ResourceLocation, JsonElement>> sorted = new ArrayList<>(objects.entrySet());
        sorted.sort(Map.Entry.comparingByKey());
        for (Map.Entry<ResourceLocation, JsonElement> entry : sorted) {
            if (!entry.getValue().isJsonObject()) {
                continue;
            }
            MiningPoolRule rule = MiningPoolRule.parse(entry.getValue().getAsJsonObject());
            if (rule == null) {
                Log.LOGGER.warn("Ignoring invalid mining pool rule {}", entry.getKey());
                continue;
            }
            parsed.computeIfAbsent(rule.dimension(), k -> new ArrayList<>()).add(rule);
        }
        rulesByDimension = parsed;
        poolsByDimension.clear();
        engine.clearCaches();
        // 延迟到 OnDatapackSyncEvent 再重建，确保 GTCEu GTOreLoader 等其他重载监听器先执行完毕
        dirty = true;
    }

    private void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(this);
    }

    private void onServerStarted(ServerStartedEvent event) {
        rebuildAll(event.getServer());
    }

    private void onDatapackSync(OnDatapackSyncEvent event) {
        if (dirty || serverSnapshot.pages().isEmpty()) {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (server != null) {
                rebuildAll(server);
            }
        }
        MiningPoolSyncPacket packet = new MiningPoolSyncPacket(serverSnapshot);
        ServerPlayer target = event.getPlayer();
        if (target != null) {
            ModNetwork.sendToPlayer(target, packet);
        } else {
            ModNetwork.CHANNEL.send(PacketDistributor.ALL.noArg(), packet);
        }
    }

    private void onServerStopped(ServerStoppedEvent event) {
        poolsByDimension.clear();
        engine.clearCaches();
        serverSnapshot = MiningPoolSnapshot.EMPTY;
        clientSnapshot = MiningPoolSnapshot.EMPTY;
        dirty = true;
    }

    private void rebuildAll(MinecraftServer server) {
        poolsByDimension.clear();
        engine.clearCaches();
        List<MiningPoolSnapshot.Page> pages = new ArrayList<>();
        for (ServerLevel level : server.getAllLevels()) {
            ResourceLocation dimId = level.dimension().location();
            DimensionMiningPool pool = buildDimensionPool(level, dimId);
            poolsByDimension.put(dimId, pool);
            collectSnapshotPages(level, pool, pages);
        }
        serverSnapshot = new MiningPoolSnapshot(pages);
        dirty = false;
        Log.LOGGER.info(
                "Built semi-void mining pools across {} dimensions ({} JEI pages)",
                poolsByDimension.size(),
                pages.size());
    }

    private DimensionMiningPool buildDimensionPool(ServerLevel level, ResourceLocation dimId) {
        List<MiningPoolEntry> scanned = new ArrayList<>(WorldgenOreScanner.scanDimension(level));
        for (OrePoolSource source : extraSources) {
            List<MiningPoolEntry> external = source.scan(level);
            if (external != null && !external.isEmpty()) {
                scanned.addAll(external);
            }
        }
        List<MiningPoolRule> rules = rulesByDimension.getOrDefault(dimId, List.of());
        return DimensionMiningPool.build(dimId, scanned, rules);
    }

    private void collectSnapshotPages(ServerLevel level, DimensionMiningPool pool, List<MiningPoolSnapshot.Page> out) {
        List<MiningPoolEntry> defaultEntries = pool.entriesFor(null);
        if (!defaultEntries.isEmpty()) {
            out.add(toPage(
                    level,
                    pool.dimension(),
                    null,
                    MiningStratum.STONE.breakChance(),
                    MiningStratum.STONE.oreChance(),
                    defaultEntries));
        }
        for (MiningStratum stratum : MiningStratum.values()) {
            if (!pool.hasDedicatedStratumPool(stratum)) {
                continue;
            }
            List<MiningPoolEntry> entries = pool.entriesFor(stratum);
            if (!entries.isEmpty()) {
                out.add(toPage(level, pool.dimension(), stratum, stratum.breakChance(), stratum.oreChance(), entries));
            }
        }
    }

    private MiningPoolSnapshot.Page toPage(
            ServerLevel level,
            ResourceLocation dimension,
            @org.jetbrains.annotations.Nullable MiningStratum stratum,
            double breakChance,
            double oreChance,
            List<MiningPoolEntry> entries) {
        // 按实际产出物品合并同产出矿石（如石头矿、深板岩矿及不同模组的同产出矿石），保留全部来源方块
        Map<ResourceLocation, MergedOutput> merged = new LinkedHashMap<>();
        double totalWeight = 0.0D;
        for (MiningPoolEntry entry : entries) {
            totalWeight += entry.baseWeight();
            ResourceLocation previewDrop = engine.resolvePreviewDrop(level, entry.blockId(), entry.overrideLootItem());
            ResourceLocation outputKey = previewDrop != null ? previewDrop : entry.blockId();
            MergedOutput existing = merged.get(outputKey);
            if (existing == null) {
                merged.put(outputKey, new MergedOutput(outputKey, entry));
            } else {
                existing.merge(entry);
            }
        }

        List<MergedOutput> ordered = new ArrayList<>(merged.values());
        ordered.sort(Comparator.comparingDouble((MergedOutput e) -> e.totalWeight)
                .reversed()
                .thenComparing(e -> e.outputItem));

        List<MiningPoolSnapshot.DisplayEntry> display = new ArrayList<>(ordered.size());
        for (MergedOutput item : ordered) {
            double share = totalWeight > 0.0D ? item.totalWeight / totalWeight : 0.0D;
            display.add(new MiningPoolSnapshot.DisplayEntry(
                    item.outputItem,
                    item.sortedSourceBlocks(),
                    item.minY,
                    item.maxY,
                    item.peakY,
                    share,
                    item.biomeBoosted));
        }
        return new MiningPoolSnapshot.Page(dimension, stratum, breakChance, oreChance, display);
    }

    private static final class MergedOutput {
        final ResourceLocation outputItem;
        final Map<ResourceLocation, Double> sourceWeights = new LinkedHashMap<>();
        int minY;
        int maxY;
        int peakY;
        double peakWeight;
        double totalWeight;
        boolean biomeBoosted;

        MergedOutput(ResourceLocation outputItem, MiningPoolEntry entry) {
            this.outputItem = outputItem;
            this.sourceWeights.put(entry.blockId(), entry.baseWeight());
            this.minY = entry.minY();
            this.maxY = entry.maxY();
            this.peakY = entry.peakY();
            this.peakWeight = entry.baseWeight();
            this.totalWeight = entry.baseWeight();
            this.biomeBoosted = entry.supportsBiomeBoost();
        }

        void merge(MiningPoolEntry entry) {
            sourceWeights.merge(entry.blockId(), entry.baseWeight(), Double::sum);
            if (entry.baseWeight() > peakWeight) {
                peakWeight = entry.baseWeight();
                peakY = entry.peakY();
            }
            totalWeight += entry.baseWeight();
            minY = Math.min(minY, entry.minY());
            maxY = Math.max(maxY, entry.maxY());
            biomeBoosted |= entry.supportsBiomeBoost();
        }

        List<ResourceLocation> sortedSourceBlocks() {
            List<Map.Entry<ResourceLocation, Double>> list = new ArrayList<>(sourceWeights.entrySet());
            list.sort(Comparator.comparingDouble((Map.Entry<ResourceLocation, Double> e) -> e.getValue())
                    .reversed()
                    .thenComparing(Map.Entry::getKey));
            List<ResourceLocation> result = new ArrayList<>(list.size());
            for (Map.Entry<ResourceLocation, Double> e : list) {
                result.add(e.getKey());
            }
            return result;
        }
    }
}
