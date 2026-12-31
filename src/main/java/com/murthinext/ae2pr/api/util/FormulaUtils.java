package com.murthinext.ae2pr.api.util;

import java.util.Objects;

/**
 * 化学式纯文本与 Unicode 上下标之间的转换。
 */
public final class FormulaUtils {

    private static final char SUBSCRIPT_ZERO = '\u2080';
    private static final char SUPERSCRIPT_ZERO = '\u2070';
    private static final char SUPERSCRIPT_FOUR = '\u2074';
    private static final char SUPERSCRIPT_NINE = '\u2079';

    private FormulaUtils() {}

    public static String format(String formula) {
        Objects.requireNonNull(formula, "formula");
        StringBuilder builder = new StringBuilder(formula.length());
        for (int i = 0; i < formula.length(); i++) {
            char ch = formula.charAt(i);
            if (isAsciiDigit(ch)) {
                builder.append((char) (SUBSCRIPT_ZERO + (ch - '0')));
            } else {
                builder.append(ch);
            }
        }
        return builder.toString();
    }

    public static String plain(String formula) {
        Objects.requireNonNull(formula, "formula");
        StringBuilder builder = new StringBuilder(formula.length());
        for (int i = 0; i < formula.length(); i++) {
            char ch = formula.charAt(i);
            int digit = digitOf(ch);
            builder.append(digit >= 0 ? (char) ('0' + digit) : ch);
        }
        return builder.toString();
    }

    private static boolean isAsciiDigit(char ch) {
        return ch >= '0' && ch <= '9';
    }

    private static int digitOf(char ch) {
        if (ch >= SUBSCRIPT_ZERO && ch <= SUBSCRIPT_ZERO + 9) {
            return ch - SUBSCRIPT_ZERO;
        }
        if (ch >= SUPERSCRIPT_ZERO && ch <= SUPERSCRIPT_ZERO + 3) {
            return ch - SUPERSCRIPT_ZERO;
        }
        if (ch == '\u00B9') {
            return 1;
        }
        if (ch == '\u00B2') {
            return 2;
        }
        if (ch == '\u00B3') {
            return 3;
        }
        if (ch >= SUPERSCRIPT_FOUR && ch <= SUPERSCRIPT_NINE) {
            return ch - SUPERSCRIPT_FOUR + 4;
        }
        return -1;
    }
}
