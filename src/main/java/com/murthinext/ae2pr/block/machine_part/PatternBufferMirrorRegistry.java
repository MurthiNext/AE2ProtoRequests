package com.murthinext.ae2pr.block.machine_part;

import com.murthinext.ae2pr.ae2pr;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.GlobalPos;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = ae2pr.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
final class PatternBufferMirrorRegistry {

    private static final Map<GlobalPos, Set<MEPatternBufferMirrorBlockEntity>> BY_MASTER = new HashMap<>();
    private static final Comparator<MEPatternBufferMirrorBlockEntity> ORDER = Comparator.comparing(
                    (MEPatternBufferMirrorBlockEntity mirror) -> mirror.getLevel() == null
                            ? ""
                            : mirror.getLevel().dimension().location().toString())
            .thenComparingLong(mirror -> mirror.getBlockPos().asLong());

    private PatternBufferMirrorRegistry() {}

    static void register(GlobalPos master, MEPatternBufferMirrorBlockEntity mirror) {
        BY_MASTER.computeIfAbsent(master, ignored -> new LinkedHashSet<>()).add(mirror);
    }

    static void unregister(GlobalPos master, MEPatternBufferMirrorBlockEntity mirror) {
        Set<MEPatternBufferMirrorBlockEntity> mirrors = BY_MASTER.get(master);
        if (mirrors == null) {
            return;
        }
        mirrors.remove(mirror);
        if (mirrors.isEmpty()) {
            BY_MASTER.remove(master);
        }
    }

    static List<MEPatternBufferMirrorBlockEntity> mirrorsOf(GlobalPos master) {
        Set<MEPatternBufferMirrorBlockEntity> mirrors = BY_MASTER.get(master);
        if (mirrors == null || mirrors.isEmpty()) {
            return List.of();
        }
        mirrors.removeIf(mirror -> mirror.isRemoved() || mirror.getLevel() == null);
        if (mirrors.isEmpty()) {
            BY_MASTER.remove(master);
            return List.of();
        }
        List<MEPatternBufferMirrorBlockEntity> snapshot = new ArrayList<>(mirrors);
        snapshot.sort(ORDER);
        return snapshot;
    }

    @SubscribeEvent
    static void onServerStopping(ServerStoppingEvent event) {
        BY_MASTER.clear();
    }
}
