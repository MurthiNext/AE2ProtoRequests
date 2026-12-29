package com.murthinext.ae2pr.api.machine.multiblock;

import com.murthinext.ae2pr.api.util.EnumUtils;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

// 多方块能源核心的成型显现阶段与客户端运行态平滑动画状态机
public final class CoreRevealAnimator {

    public static final int DEFAULT_REVEAL_TICKS = 20;

    private static final String TAG_PHASE = "corePhase";
    private static final String TAG_FORMED_AT = "coreFormedAt";

    private enum Phase {
        UNFORMED,
        ALREADY_FORMED,
        REVEALING;

        @Nullable
        static Phase byName(String name) {
            return EnumUtils.byNameOrNull(Phase.class, name);
        }
    }

    private final int revealTicks;
    private Phase phase = Phase.UNFORMED;
    private long formedAt;
    private float clientActiveBlend;
    private double clientSpinTime;
    private double lastBlendTime = -1.0;

    public CoreRevealAnimator() {
        this(DEFAULT_REVEAL_TICKS);
    }

    public CoreRevealAnimator(int revealTicks) {
        this.revealTicks = Math.max(1, revealTicks);
    }

    public int revealTicks() {
        return revealTicks;
    }

    public void onStructureChanged(@Nullable Level level, boolean wasFormed, boolean nowFormed) {
        if (level == null || nowFormed == wasFormed) {
            return;
        }
        if (nowFormed) {
            phase = Phase.REVEALING;
            formedAt = level.getGameTime();
        } else {
            phase = Phase.UNFORMED;
            formedAt = 0L;
        }
    }

    public void writeUpdateTag(CompoundTag tag, boolean formed) {
        Phase synced = syncedPhase(formed);
        tag.putString(TAG_PHASE, synced.name());
        if (synced == Phase.REVEALING) {
            tag.putLong(TAG_FORMED_AT, formedAt);
        }
    }

    public void load(CompoundTag tag, boolean formed) {
        Phase loaded = tag.contains(TAG_PHASE, Tag.TAG_STRING) ? Phase.byName(tag.getString(TAG_PHASE)) : null;
        if (loaded == Phase.REVEALING
                && tag.contains(TAG_FORMED_AT, Tag.TAG_LONG)
                && tag.getLong(TAG_FORMED_AT) >= 0L) {
            phase = Phase.REVEALING;
            formedAt = tag.getLong(TAG_FORMED_AT);
            return;
        }
        if (loaded == Phase.UNFORMED || loaded == Phase.ALREADY_FORMED) {
            phase = loaded;
            formedAt = 0L;
            return;
        }
        phase = formed ? Phase.ALREADY_FORMED : Phase.UNFORMED;
        formedAt = 0L;
    }

    public double animationAge(@Nullable Level level, float partialTick) {
        if (level == null) {
            return revealTicks;
        }
        return switch (phase) {
            case UNFORMED -> -1.0;
            case ALREADY_FORMED -> (level.getGameTime() + revealTicks) + (double) partialTick;
            case REVEALING -> (level.getGameTime() - formedAt) + (double) partialTick;
        };
    }

    public void advanceClient(double time, boolean running) {
        float target = running ? 1.0F : 0.0F;
        if (lastBlendTime < 0.0 || time < lastBlendTime) {
            clientActiveBlend = target;
            clientSpinTime = time % 10000.0;
            lastBlendTime = time;
            return;
        }
        double delta = Math.min(2.0, time - lastBlendTime);
        lastBlendTime = time;
        clientActiveBlend = Mth.approach(clientActiveBlend, target, (float) (delta * 0.09));
        clientSpinTime += delta * (1.0 + clientActiveBlend * 1.45);
    }

    public float activeBlend() {
        return clientActiveBlend;
    }

    public double spinTime() {
        return clientSpinTime;
    }

    private Phase syncedPhase(boolean formed) {
        if (!formed) {
            return Phase.UNFORMED;
        }
        return phase == Phase.REVEALING ? Phase.REVEALING : Phase.ALREADY_FORMED;
    }
}
