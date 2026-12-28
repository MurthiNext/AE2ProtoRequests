package com.murthinext.ae2pr.third_party.jsvg;

import java.util.Arrays;
import java.util.Locale;

final class NumberParser {

    private static final float[] EMPTY_FLOATS = new float[0];
    private static final Length[] EMPTY_LENGTHS = new Length[0];

    private NumberParser() {}

    static float parseFloat(String text, float fallback) {
        if (text == null) {
            return fallback;
        }
        String trimmed = text.trim();
        if (trimmed.isEmpty()) {
            return fallback;
        }
        try {
            return Float.parseFloat(trimmed);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    static float parsePercentageOrFraction(String text, float fallback) {
        if (text == null) {
            return fallback;
        }
        String trimmed = text.trim();
        if (trimmed.isEmpty()) {
            return fallback;
        }
        if (trimmed.endsWith("%")) {
            float v = parseFloat(trimmed.substring(0, trimmed.length() - 1), Float.NaN);
            return Float.isNaN(v) ? fallback : v / 100.0F;
        }
        return parseFloat(trimmed, fallback);
    }

    static float[] parseFloatList(String text) {
        if (text == null || text.isBlank()) {
            return EMPTY_FLOATS;
        }
        Scanner scanner = new Scanner(text);
        float[] buffer = new float[8];
        int count = 0;
        while (scanner.hasNext()) {
            float value = scanner.nextFloat();
            if (Float.isNaN(value)) {
                break;
            }
            if (count == buffer.length) {
                buffer = Arrays.copyOf(buffer, buffer.length * 2);
            }
            buffer[count++] = value;
        }
        return count == 0 ? EMPTY_FLOATS : Arrays.copyOf(buffer, count);
    }

    static Length[] parseLengthList(String text) {
        if (text == null || text.isBlank()) {
            return EMPTY_LENGTHS;
        }
        String trimmed = text.trim();
        if ("none".equalsIgnoreCase(trimmed)) {
            return EMPTY_LENGTHS;
        }
        String[] parts = trimmed.split("[\\s,]+");
        Length[] result = new Length[parts.length];
        int count = 0;
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }
            Length length = Length.parse(part, Length.UNSPECIFIED);
            if (length.isSpecified()) {
                result[count++] = length;
            }
        }
        return count == 0 ? EMPTY_LENGTHS : Arrays.copyOf(result, count);
    }

    static long parseDurationMillis(String text, long fallback) {
        if (text == null) {
            return fallback;
        }
        String trimmed = text.trim().toLowerCase(Locale.ROOT);
        if (trimmed.isEmpty()) {
            return fallback;
        }
        if ("indefinite".equals(trimmed)) {
            return Long.MAX_VALUE;
        }
        double factor = 1000.0;
        String numberPart = trimmed;
        if (trimmed.endsWith("ms")) {
            factor = 1.0;
            numberPart = trimmed.substring(0, trimmed.length() - 2);
        } else if (trimmed.endsWith("min")) {
            factor = 60_000.0;
            numberPart = trimmed.substring(0, trimmed.length() - 3);
        } else if (trimmed.endsWith("s")) {
            factor = 1000.0;
            numberPart = trimmed.substring(0, trimmed.length() - 1);
        } else if (trimmed.endsWith("h")) {
            factor = 3_600_000.0;
            numberPart = trimmed.substring(0, trimmed.length() - 1);
        }
        try {
            double raw = Double.parseDouble(numberPart.trim());
            return Math.round(raw * factor);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    static String parseUrlRef(String text) {
        if (text == null) {
            return null;
        }
        String trimmed = text.trim();
        if (!trimmed.regionMatches(true, 0, "url(", 0, 4)) {
            return null;
        }
        int close = trimmed.indexOf(')');
        if (close < 5) {
            return null;
        }
        String inner = trimmed.substring(4, close).trim();
        if (inner.length() >= 2
                && ((inner.startsWith("\"") && inner.endsWith("\""))
                        || (inner.startsWith("'") && inner.endsWith("'")))) {
            inner = inner.substring(1, inner.length() - 1).trim();
        }
        return inner.startsWith("#") && inner.length() > 1 ? inner.substring(1) : null;
    }

    static final class Scanner {

        private final String input;
        private final int length;
        private int index;

        Scanner(String input) {
            this.input = input;
            this.length = input.length();
        }

        void skipSeparators() {
            while (index < length) {
                char c = input.charAt(index);
                if (c == ' ' || c == '\t' || c == '\n' || c == '\r' || c == ',') {
                    index++;
                } else {
                    break;
                }
            }
        }

        boolean hasNext() {
            skipSeparators();
            return index < length;
        }

        char peek() {
            skipSeparators();
            return index < length ? input.charAt(index) : 0;
        }

        char consumeChar() {
            skipSeparators();
            return index < length ? input.charAt(index++) : 0;
        }

        boolean nextIsNumber() {
            skipSeparators();
            if (index >= length) {
                return false;
            }
            char c = input.charAt(index);
            return (c >= '0' && c <= '9') || c == '+' || c == '-' || c == '.';
        }

        boolean nextFlag() {
            skipSeparators();
            if (index >= length) {
                return false;
            }
            char c = input.charAt(index);
            if (c == '0' || c == '1') {
                index++;
                return c == '1';
            }
            return false;
        }

        float nextFloat() {
            skipSeparators();
            if (index >= length) {
                return Float.NaN;
            }
            int start = index;
            char first = input.charAt(index);
            if (first == '+' || first == '-') {
                index++;
            }
            boolean hasDigits = false;
            while (index < length && isDigit(input.charAt(index))) {
                hasDigits = true;
                index++;
            }
            if (index < length && input.charAt(index) == '.') {
                index++;
                while (index < length && isDigit(input.charAt(index))) {
                    hasDigits = true;
                    index++;
                }
            }
            if (!hasDigits) {
                index = start;
                return Float.NaN;
            }
            if (index < length && (input.charAt(index) == 'e' || input.charAt(index) == 'E')) {
                int expStart = index;
                index++;
                if (index < length && (input.charAt(index) == '+' || input.charAt(index) == '-')) {
                    index++;
                }
                int expDigits = 0;
                while (index < length && isDigit(input.charAt(index))) {
                    expDigits++;
                    index++;
                }
                if (expDigits == 0) {
                    index = expStart;
                }
            }
            try {
                return Float.parseFloat(input.substring(start, index));
            } catch (NumberFormatException ignored) {
                return Float.NaN;
            }
        }

        private static boolean isDigit(char c) {
            return c >= '0' && c <= '9';
        }
    }
}
