package com.murthinext.ae2pr.item.proto_terminal.story;

import com.murthinext.ae2pr.ae2pr;
import com.murthinext.ae2pr.core.network.ModNetwork;
import com.murthinext.ae2pr.item.proto_terminal.network.StoryRuntimeSyncPacket;
import com.murthinext.ae2pr.item.proto_terminal.story.runtime.StoryFunction;
import com.murthinext.ae2pr.item.proto_terminal.story.runtime.StoryFunctionCall;
import com.murthinext.ae2pr.item.proto_terminal.story.runtime.StoryFunctions;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 终端打开期间的 Ink 脚本服务端外部函数实时同步器（节点可见/解锁锁存由 {@link StoryTracker} 持久负责）。
 */
@Mod.EventBusSubscriber(modid = ae2pr.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class UnlockTracker {

    private static final int INTERVAL_TICKS = 20;
    private static final int MAX_DYNAMIC_CALLS = 64;

    private static final class Watch {

        private final Set<StoryFunctionCall> functionCalls;
        private final Map<String, Object> runtimeValues;
        private int dynamicCount;

        private Watch(Set<StoryFunctionCall> functionCalls, Map<String, Object> runtimeValues) {
            this.functionCalls = functionCalls;
            this.runtimeValues = runtimeValues;
        }
    }

    private static final Map<UUID, Watch> watches = new HashMap<>();
    private static int tick;

    private UnlockTracker() {}

    public static void watch(ServerPlayer player, String language) {
        StoryPack.LanguagePack pack;
        try {
            pack = StoryPack.server().selectLanguage(language);
        } catch (IOException exception) {
            ae2pr.LOGGER.error("Failed to select server story language '{}'", language, exception);
            watches.remove(player.getUUID());
            return;
        }
        Set<StoryFunctionCall> calls = new LinkedHashSet<>(pack.scriptServerCalls());
        Map<String, Object> evaluated = evaluateFunctions(player, calls);
        if (calls.isEmpty()) {
            watches.remove(player.getUUID());
        } else {
            watches.put(player.getUUID(), new Watch(calls, new LinkedHashMap<>(evaluated)));
        }
        ModNetwork.sendToPlayer(player, new StoryRuntimeSyncPacket(false, evaluated));
    }

    public static void unwatch(ServerPlayer player) {
        watches.remove(player.getUUID());
    }

    public static void queryDynamicFunction(ServerPlayer player, StoryFunctionCall call) {
        Optional<StoryFunction> fn = StoryFunctions.get(call.name());
        if (fn.isEmpty()
                || !fn.get().requiresServer()
                || !fn.get().acceptsArity(call.args().size())) {
            ae2pr.LOGGER.warn(
                    "Rejected invalid server story function query '{}' from {}", call.name(), player.getUUID());
            return;
        }
        Object value =
                StoryFunctions.evaluateOnServer(player, call).orElse(fn.get().defaultValue());
        Watch watch = watches.computeIfAbsent(
                player.getUUID(), key -> new Watch(new LinkedHashSet<>(), new LinkedHashMap<>()));
        if (!watch.functionCalls.contains(call) && watch.dynamicCount < MAX_DYNAMIC_CALLS) {
            watch.functionCalls.add(call);
            watch.dynamicCount++;
        }
        watch.runtimeValues.put(call.key(), value);
        Map<String, Object> single = new LinkedHashMap<>();
        single.put(call.key(), value);
        ModNetwork.sendToPlayer(player, new StoryRuntimeSyncPacket(true, single));
    }

    private static Map<String, Object> evaluateFunctions(ServerPlayer player, Set<StoryFunctionCall> calls) {
        Map<String, Object> values = new LinkedHashMap<>(calls.size());
        for (StoryFunctionCall call : calls) {
            Optional<StoryFunction> fn = StoryFunctions.get(call.name());
            if (fn.isEmpty() || !fn.get().requiresServer()) {
                continue;
            }
            Object value = StoryFunctions.evaluateOnServer(player, call)
                    .orElse(fn.get().defaultValue());
            values.put(call.key(), value);
        }
        return values;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || watches.isEmpty() || ++tick % INTERVAL_TICKS != 0) {
            return;
        }
        List<UUID> stale = new ArrayList<>();
        for (Map.Entry<UUID, Watch> entry : watches.entrySet()) {
            ServerPlayer player = event.getServer().getPlayerList().getPlayer(entry.getKey());
            if (player == null) {
                stale.add(entry.getKey());
                continue;
            }
            Watch watch = entry.getValue();
            if (watch.functionCalls.isEmpty()) {
                continue;
            }
            Map<String, Object> evaluated = evaluateFunctions(player, watch.functionCalls);
            Map<String, Object> changed = new LinkedHashMap<>();
            for (Map.Entry<String, Object> valueEntry : evaluated.entrySet()) {
                if (!Objects.equals(watch.runtimeValues.get(valueEntry.getKey()), valueEntry.getValue())) {
                    changed.put(valueEntry.getKey(), valueEntry.getValue());
                }
            }
            if (!changed.isEmpty()) {
                watch.runtimeValues.putAll(changed);
                ModNetwork.sendToPlayer(player, new StoryRuntimeSyncPacket(true, changed));
            }
        }
        stale.forEach(watches::remove);
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        watches.clear();
        tick = 0;
    }
}
