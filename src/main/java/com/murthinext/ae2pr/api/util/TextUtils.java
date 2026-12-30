package com.murthinext.ae2pr.api.util;

import java.util.Locale;

public final class TextUtils {

    private TextUtils() {}

    public static String lowerName(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    public static String translationKey(String... parts) {
        return String.join(".", parts);
    }

    public static int findLineBreak(String text, int from) {
        int lineFeed = text.indexOf('\n', from);
        int carriageReturn = text.indexOf('\r', from);
        if (lineFeed < 0) {
            return carriageReturn;
        }
        if (carriageReturn < 0) {
            return lineFeed;
        }
        return Math.min(lineFeed, carriageReturn);
    }

    public static int nextLineStart(String text, int lineBreakIndex) {
        int next = lineBreakIndex + 1;
        if (next < text.length() && text.charAt(lineBreakIndex) == '\r' && text.charAt(next) == '\n') {
            return next + 1;
        }
        return next;
    }

    public static boolean isLineBreak(int codePoint) {
        return codePoint == '\n' || codePoint == '\r';
    }
}
