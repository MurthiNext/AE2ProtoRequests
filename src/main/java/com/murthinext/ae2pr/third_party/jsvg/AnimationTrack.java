package com.murthinext.ae2pr.third_party.jsvg;

import java.awt.Color;
import java.util.Arrays;
import java.util.Locale;

final class AnimationTrack {

    enum ValuesMode {
        VALUES,
        FROM_TO,
        FROM_BY,
        TO,
        BY
    }

    private final String attributeName;
    private final long[] begins;
    private final long durationMillis;
    private final float repeatCount;
    private final boolean freeze;
    private final boolean additiveSum;
    private final ValuesMode mode;
    private final String[] rawValues;
    private final float[] keyTimes;
    private final float[] floatValues;
    private final Color[] colorValues;

    private AnimationTrack(
            String attributeName,
            long[] begins,
            long durationMillis,
            float repeatCount,
            boolean freeze,
            boolean additiveSum,
            ValuesMode mode,
            String[] rawValues,
            float[] keyTimes) {
        this.attributeName = attributeName;
        this.begins = begins;
        this.durationMillis = durationMillis;
        this.repeatCount = repeatCount;
        this.freeze = freeze;
        this.additiveSum = additiveSum;
        this.mode = mode;
        this.rawValues = rawValues;
        this.keyTimes = keyTimes;
        this.floatValues = parseFloatValues(rawValues);
        this.colorValues = parseColorValues(rawValues);
    }

    static AnimationTrack parse(
            boolean isSetTag,
            String attributeName,
            String valuesAttr,
            String fromAttr,
            String toAttr,
            String byAttr,
            String keyTimesAttr,
            String beginAttr,
            String durAttr,
            String repeatCountAttr,
            String fillAttr,
            String additiveAttr) {
        if (attributeName == null || attributeName.isBlank()) {
            return null;
        }
        String[] rawValues;
        ValuesMode mode;
        if (isSetTag) {
            if (toAttr == null) {
                return null;
            }
            rawValues = new String[] {toAttr.trim(), toAttr.trim()};
            mode = ValuesMode.VALUES;
        } else if (valuesAttr != null && !valuesAttr.isBlank()) {
            rawValues = splitSemicolon(valuesAttr);
            mode = ValuesMode.VALUES;
        } else if (fromAttr != null && toAttr != null) {
            rawValues = new String[] {fromAttr.trim(), toAttr.trim()};
            mode = ValuesMode.FROM_TO;
        } else if (fromAttr != null && byAttr != null) {
            rawValues = new String[] {fromAttr.trim(), byAttr.trim()};
            mode = ValuesMode.FROM_BY;
        } else if (toAttr != null) {
            rawValues = new String[] {null, toAttr.trim()};
            mode = ValuesMode.TO;
        } else if (byAttr != null) {
            rawValues = new String[] {null, byAttr.trim()};
            mode = ValuesMode.BY;
        } else {
            return null;
        }
        if (rawValues.length == 0) {
            return null;
        }

        long durationMillis = NumberParser.parseDurationMillis(durAttr, Long.MAX_VALUE);
        if (durationMillis <= 0L) {
            return null;
        }

        long[] begins = parseBegins(beginAttr);
        if (begins.length == 0) {
            return null;
        }

        float repeatCount = 1.0F;
        if (repeatCountAttr != null && !repeatCountAttr.isBlank()) {
            String trimmed = repeatCountAttr.trim();
            repeatCount = "indefinite".equalsIgnoreCase(trimmed)
                    ? Float.POSITIVE_INFINITY
                    : NumberParser.parseFloat(trimmed, 1.0F);
        }
        if (repeatCount <= 0.0F) {
            return null;
        }

        boolean freeze = "freeze".equalsIgnoreCase(fillAttr != null ? fillAttr.trim() : null);
        boolean additiveSum = mode == ValuesMode.BY
                || mode == ValuesMode.FROM_BY
                || "sum".equalsIgnoreCase(additiveAttr != null ? additiveAttr.trim() : null);
        float[] keyTimes = parseKeyTimes(keyTimesAttr, rawValues.length);

        return new AnimationTrack(
                attributeName.trim().toLowerCase(Locale.ROOT),
                begins,
                durationMillis,
                repeatCount,
                freeze,
                additiveSum,
                mode,
                rawValues,
                keyTimes);
    }

    String attributeName() {
        return attributeName;
    }

    long endTimeMillis() {
        if (durationMillis == Long.MAX_VALUE || Float.isInfinite(repeatCount)) {
            return Long.MAX_VALUE;
        }
        long maxEnd = 0L;
        long totalDur = Math.round(durationMillis * (double) repeatCount);
        for (long begin : begins) {
            long end = begin + totalDur;
            if (end > maxEnd) {
                maxEnd = end;
            }
        }
        return maxEnd;
    }

    float evaluateFloat(long timestampMillis, float baseValue) {
        Sample sample = sampleAt(timestampMillis);
        if (sample == null) {
            return baseValue;
        }
        if (floatValues.length == 0) {
            return baseValue;
        }
        if (sample.frozen) {
            return evaluateFrozenFloat(baseValue);
        }
        if (floatValues.length == 1) {
            return resolveSingleFloat(floatValues[0], baseValue);
        }
        int idx = Math.min(sample.segmentIndex, floatValues.length - 2);
        float start = floatValues[idx];
        float end = floatValues[idx + 1];
        float t = sample.localProgress;
        return switch (mode) {
            case FROM_BY -> start + end * t;
            case BY -> baseValue + end * t;
            case TO -> baseValue + (end - baseValue) * t;
            case FROM_TO, VALUES -> {
                float value = start + (end - start) * t;
                yield additiveSum ? baseValue + value : value;
            }
        };
    }

    SvgPaint evaluatePaint(long timestampMillis, SvgPaint basePaint, Color currentColor) {
        Sample sample = sampleAt(timestampMillis);
        if (sample == null || colorValues.length == 0) {
            return basePaint;
        }
        Color baseColor = extractColor(basePaint, currentColor);
        if (sample.frozen) {
            Color last = colorValues[colorValues.length - 1];
            return last != null ? SvgPaint.solid(last) : basePaint;
        }
        if (colorValues.length == 1) {
            return colorValues[0] != null ? SvgPaint.solid(colorValues[0]) : basePaint;
        }
        int idx = Math.min(sample.segmentIndex, colorValues.length - 2);
        Color start = mode == ValuesMode.TO ? baseColor : colorValues[idx];
        Color end = colorValues[idx + 1];
        if (start == null || end == null) {
            return basePaint;
        }
        return SvgPaint.solid(ColorParser.lerp(start, end, sample.localProgress));
    }

    private float evaluateFrozenFloat(float baseValue) {
        if (mode == ValuesMode.FROM_BY && floatValues.length >= 2) {
            return floatValues[0] + floatValues[1];
        }
        if (mode == ValuesMode.BY && floatValues.length >= 2) {
            return baseValue + floatValues[1];
        }
        float last = floatValues[floatValues.length - 1];
        return resolveSingleFloat(last, baseValue);
    }

    private float resolveSingleFloat(float value, float baseValue) {
        if (Float.isNaN(value)) {
            return baseValue;
        }
        return additiveSum && mode != ValuesMode.TO ? baseValue + value : value;
    }

    private Sample sampleAt(long timestampMillis) {
        if (timestampMillis < 0L) {
            return null;
        }
        long activeBegin = Long.MIN_VALUE;
        for (int i = begins.length - 1; i >= 0; i--) {
            if (begins[i] <= timestampMillis) {
                activeBegin = begins[i];
                break;
            }
        }
        if (activeBegin == Long.MIN_VALUE) {
            return null;
        }
        long elapsed = timestampMillis - activeBegin;
        if (durationMillis == Long.MAX_VALUE) {
            return new Sample(0, 0.0F, false);
        }
        double totalIterations = elapsed / (double) durationMillis;
        // 到达精确结束时刻（totalIterations >= repeatCount）即进入冻结/移除态，避免末帧回跳
        if (!Float.isInfinite(repeatCount) && totalIterations >= repeatCount) {
            return freeze ? Sample.FROZEN : null;
        }
        float progress = (float) ((elapsed % durationMillis) / (double) durationMillis);
        int count = rawValues.length;
        if (count <= 1) {
            return new Sample(0, 0.0F, false);
        }
        if (keyTimes != null) {
            for (int i = 0; i < keyTimes.length - 1; i++) {
                float t0 = keyTimes[i];
                float t1 = keyTimes[i + 1];
                if (progress <= t1 || i == keyTimes.length - 2) {
                    float span = t1 - t0;
                    float local = span > 0.0F ? Math.max(0.0F, Math.min(1.0F, (progress - t0) / span)) : 0.0F;
                    return new Sample(i, local, false);
                }
            }
        }
        float scaled = progress * (count - 1);
        int index = Math.min(count - 2, (int) Math.floor(scaled));
        return new Sample(index, scaled - index, false);
    }

    private static Color extractColor(SvgPaint paint, Color currentColor) {
        return paint != null ? paint.asColor(currentColor) : null;
    }

    private static long[] parseBegins(String beginAttr) {
        if (beginAttr == null || beginAttr.isBlank()) {
            return new long[] {0L};
        }
        String[] parts = splitSemicolon(beginAttr);
        long[] result = new long[parts.length];
        int count = 0;
        for (String part : parts) {
            long ms = NumberParser.parseDurationMillis(part, Long.MIN_VALUE);
            if (ms != Long.MIN_VALUE && ms != Long.MAX_VALUE) {
                result[count++] = ms;
            }
        }
        if (count == 0) {
            return new long[0];
        }
        long[] trimmed = Arrays.copyOf(result, count);
        Arrays.sort(trimmed);
        return trimmed;
    }

    private static float[] parseKeyTimes(String attr, int valueCount) {
        if (attr == null || attr.isBlank() || valueCount < 2) {
            return null;
        }
        String[] parts = splitSemicolon(attr);
        if (parts.length != valueCount) {
            return null;
        }
        float[] times = new float[valueCount];
        for (int i = 0; i < valueCount; i++) {
            float v = NumberParser.parseFloat(parts[i], Float.NaN);
            if (Float.isNaN(v)) {
                return null;
            }
            times[i] = v;
        }
        return times;
    }

    private static float[] parseFloatValues(String[] rawValues) {
        float[] parsed = new float[rawValues.length];
        boolean anyValid = false;
        for (int i = 0; i < rawValues.length; i++) {
            if (rawValues[i] == null) {
                parsed[i] = Float.NaN;
                continue;
            }
            Length length = Length.parse(rawValues[i], Length.UNSPECIFIED);
            if (length.isSpecified()) {
                parsed[i] = length.isPercent() ? length.rawValue() / 100.0F : length.rawValue();
                anyValid = true;
            } else {
                parsed[i] = Float.NaN;
            }
        }
        return anyValid ? parsed : new float[0];
    }

    private static Color[] parseColorValues(String[] rawValues) {
        Color[] parsed = new Color[rawValues.length];
        boolean anyValid = false;
        for (int i = 0; i < rawValues.length; i++) {
            if (rawValues[i] == null) {
                continue;
            }
            Color c = ColorParser.parseColor(rawValues[i], null);
            if (c != null) {
                parsed[i] = c;
                anyValid = true;
            }
        }
        return anyValid ? parsed : new Color[0];
    }

    private static String[] splitSemicolon(String text) {
        String[] raw = text.split(";");
        String[] out = new String[raw.length];
        int count = 0;
        for (String item : raw) {
            String trimmed = item.trim();
            if (!trimmed.isEmpty()) {
                out[count++] = trimmed;
            }
        }
        return Arrays.copyOf(out, count);
    }

    private static final class Sample {
        static final Sample FROZEN = new Sample(0, 1.0F, true);

        final int segmentIndex;
        final float localProgress;
        final boolean frozen;

        Sample(int segmentIndex, float localProgress, boolean frozen) {
            this.segmentIndex = segmentIndex;
            this.localProgress = localProgress;
            this.frozen = frozen;
        }
    }
}
