package com.murthinext.ae2pr.api.mining;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

public final class MiningEngineHook {

    public enum TargetKind {
        NONE,
        PASS_THROUGH,
        UNBREAKABLE,
        ORE,
        STRATUM,
        OBSTACLE
    }

    public record TargetInfo(TargetKind kind, @Nullable MiningStratum stratum, double breakChance, double oreChance) {

        public static final TargetInfo NONE = new TargetInfo(TargetKind.NONE, null, 0.0D, 0.0D);
    }

    public interface Engine {

        MiningOutcome mine(ServerLevel level, BlockPos pos, MiningProfile profile);

        TargetInfo inspect(ServerLevel level, BlockPos pos, MiningProfile profile);

        MiningPoolSnapshot clientSnapshot();
    }

    @Nullable
    private static Engine installed;

    private MiningEngineHook() {}

    public static void install(Engine engine) {
        installed = engine;
    }

    public static boolean isInstalled() {
        return installed != null;
    }

    public static MiningOutcome mine(ServerLevel level, BlockPos pos, MiningProfile profile) {
        return require().mine(level, pos, profile);
    }

    public static TargetInfo inspect(ServerLevel level, BlockPos pos, MiningProfile profile) {
        return require().inspect(level, pos, profile);
    }

    public static MiningPoolSnapshot clientSnapshot() {
        return installed != null ? installed.clientSnapshot() : MiningPoolSnapshot.EMPTY;
    }

    private static Engine require() {
        if (installed == null) {
            throw new IllegalStateException("MiningEngineHook not installed");
        }
        return installed;
    }
}
