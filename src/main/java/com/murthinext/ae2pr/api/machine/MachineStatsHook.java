package com.murthinext.ae2pr.api.machine;

import com.murthinext.ae2pr.api.util.HookSlot;
import net.minecraft.server.level.ServerPlayer;

// 机器状态同步的注入点，由网络层安装
public final class MachineStatsHook {

    @FunctionalInterface
    public interface Sink {
        void send(ServerPlayer player, int containerId, MachineStats stats);
    }

    private static final HookSlot<Sink> HOOK = new HookSlot<>("MachineStatsHook");

    private MachineStatsHook() {}

    public static void install(Sink value) {
        HOOK.install(value);
    }

    public static boolean isInstalled() {
        return HOOK.isInstalled();
    }

    public static void send(ServerPlayer player, int containerId, MachineStats stats) {
        HOOK.require().send(player, containerId, stats);
    }
}
