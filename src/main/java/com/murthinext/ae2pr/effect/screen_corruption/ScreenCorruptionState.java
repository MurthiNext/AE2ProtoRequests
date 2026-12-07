package com.murthinext.ae2pr.effect.screen_corruption;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.UUID;

final class ScreenCorruptionState {
    private static final double CLOSE_STAGGER_SECONDS = 0.045;
    private static final double MAX_CLOSE_STAGGER_SECONDS = 0.18;

    private final List<Region> regions = new ArrayList<>();
    private final List<Region> view = Collections.unmodifiableList(regions);
    private UUID playerId;
    private Random random;
    private double startedAt;
    private double time;

    void update(UUID playerId, int count, double now) {
        count = Math.max(0, Math.min(Byte.MAX_VALUE + 1, count));
        if (!playerId.equals(this.playerId)) {
            clear();
            if (count == 0) {
                return;
            }
            this.playerId = playerId;
            random = new Random(playerId.getMostSignificantBits() ^ playerId.getLeastSignificantBits());
            startedAt = now;
        }
        time = Math.max(time, now - startedAt);
        regions.removeIf(region -> region.isFinished(time));

        int activeCount = 0;
        for (Region region : regions) {
            if (!region.isClosing()) {
                activeCount++;
            }
        }

        if (activeCount > count) {
            int toClose = activeCount - count;
            int closed = 0;
            for (int i = regions.size() - 1; i >= 0 && closed < toClose; i--) {
                Region region = regions.get(i);
                if (!region.isClosing()) {
                    double delay = Math.min(MAX_CLOSE_STAGGER_SECONDS, closed * CLOSE_STAGGER_SECONDS);
                    regions.set(i, region.startClosing(time, delay));
                    closed++;
                }
            }
        } else if (activeCount < count) {
            while (activeCount < count) {
                regions.add(Region.create(random, time));
                activeCount++;
            }
        }
    }

    List<Region> regions() {
        return view;
    }

    boolean isEmpty() {
        return regions.isEmpty();
    }

    double time() {
        return time;
    }

    void clear() {
        regions.clear();
        playerId = null;
        random = null;
        startedAt = 0;
        time = 0;
    }

    record Region(
            double x,
            double y,
            double width,
            double height,
            float seed,
            double bornAt,
            double closingAt,
            double closingStartScale) {
        private static final double REVEAL_SECONDS = 0.72;
        private static final double RECOVER_SECONDS = 0.85;

        private static Region create(Random random, double time) {
            double area = 0.10 + random.nextDouble() * 0.10;
            double width = Math.sqrt(area) * (0.8 + random.nextDouble() * 0.4);
            double height = area / width;
            return new Region(
                    random.nextDouble() * (1 - width),
                    random.nextDouble() * (1 - height),
                    width,
                    height,
                    random.nextFloat() * 256,
                    time,
                    Double.NaN,
                    1.0);
        }

        boolean isClosing() {
            return !Double.isNaN(closingAt);
        }

        Region startClosing(double time, double delay) {
            return new Region(x, y, width, height, seed, bornAt, time + delay, scale(time));
        }

        double areaProgress(double time) {
            double progress = Math.max(0, Math.min(1, (time - bornAt) / REVEAL_SECONDS));
            return progress * progress * (3 - 2 * progress);
        }

        double recoverProgress(double time) {
            if (!isClosing() || time <= closingAt) {
                return 0.0;
            }
            return Math.max(0.0, Math.min(1.0, (time - closingAt) / RECOVER_SECONDS));
        }

        double scale(double time) {
            if (!isClosing()) {
                return Math.sqrt(areaProgress(time));
            }
            if (time <= closingAt) {
                return closingStartScale;
            }
            double progress = recoverProgress(time);
            double shrink = Math.max(0.0, Math.min(1.0, (progress - 0.12) / 0.88));
            double eased = shrink * shrink * (3.0 - 2.0 * shrink);
            double pulse = Math.sin(Math.min(1.0, progress / 0.22) * Math.PI) * 0.025;
            return Math.max(0.0, closingStartScale * (1.0 - eased + pulse));
        }

        boolean isAnimating(double time) {
            return isClosing() || (time - bornAt) < REVEAL_SECONDS;
        }

        boolean isFinished(double time) {
            return isClosing() && (time - closingAt) >= RECOVER_SECONDS;
        }
    }
}
