package com.murthinext.ae2pr.api.machine;

import java.util.Objects;
import net.minecraft.server.level.ServerPlayer;

// 机器状态同步的注入点，由网络层安装
public final class MachineStatsSender {

    @FunctionalInterface
    public interface Sink {
        void send(ServerPlayer player, int containerId, MachineStats stats);
    }

    private static volatile Sink sink;

    private MachineStatsSender() {}

    public static synchronized void install(Sink value) {
        if (sink != null) {
            throw new IllegalStateException("Machine stats sender already installed");
        }
        sink = Objects.requireNonNull(value, "value");
    }

    public static boolean isInstalled() {
        return sink != null;
    }

    public static void send(ServerPlayer player, int containerId, MachineStats stats) {
        Sink installed = sink;
        if (installed == null) {
            throw new IllegalStateException("Machine stats sender not installed");
        }
        installed.send(player, containerId, stats);
    }
}
