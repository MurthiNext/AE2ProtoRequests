package com.murthinext.ae2pr.third_party.jsvg;

import java.awt.Color;
import java.util.Locale;
import java.util.Map;

final class ColorParser {

    static final Color TRANSPARENT = new Color(0, 0, 0, 0);

    private static final Map<String, Color> NAMED_COLORS = Map.ofEntries(
            Map.entry("transparent", TRANSPARENT),
            Map.entry("black", new Color(0x000000)),
            Map.entry("white", new Color(0xFFFFFF)),
            Map.entry("red", new Color(0xFF0000)),
            Map.entry("green", new Color(0x008000)),
            Map.entry("lime", new Color(0x00FF00)),
            Map.entry("blue", new Color(0x0000FF)),
            Map.entry("yellow", new Color(0xFFFF00)),
            Map.entry("cyan", new Color(0x00FFFF)),
            Map.entry("aqua", new Color(0x00FFFF)),
            Map.entry("magenta", new Color(0xFF00FF)),
            Map.entry("fuchsia", new Color(0xFF00FF)),
            Map.entry("gray", new Color(0x808080)),
            Map.entry("grey", new Color(0x808080)),
            Map.entry("silver", new Color(0xC0C0C0)),
            Map.entry("maroon", new Color(0x800000)),
            Map.entry("olive", new Color(0x808000)),
            Map.entry("purple", new Color(0x800080)),
            Map.entry("teal", new Color(0x008080)),
            Map.entry("navy", new Color(0x000080)),
            Map.entry("orange", new Color(0xFFA500)),
            Map.entry("pink", new Color(0xFFC0CB)));

    private ColorParser() {}

    static Color parseColor(String text, Color fallback) {
        if (text == null) {
            return fallback;
        }
        String trimmed = text.trim();
        if (trimmed.isEmpty()) {
            return fallback;
        }
        if (trimmed.charAt(0) == '#') {
            Color hex = parseHex(trimmed.substring(1));
            return hex != null ? hex : fallback;
        }
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (lower.startsWith("rgb(") || lower.startsWith("rgba(")) {
            Color rgb = parseRgb(lower);
            return rgb != null ? rgb : fallback;
        }
        Color named = NAMED_COLORS.get(lower);
        return named != null ? named : fallback;
    }

    static Color withAlpha(Color base, float opacity) {
        float clamped = Math.max(0.0F, Math.min(1.0F, opacity));
        int alpha = Math.round(base.getAlpha() * clamped);
        if (alpha == base.getAlpha()) {
            return base;
        }
        return new Color(base.getRed(), base.getGreen(), base.getBlue(), alpha);
    }

    static Color lerp(Color a, Color b, float t) {
        float clamped = Math.max(0.0F, Math.min(1.0F, t));
        int r = Math.round(a.getRed() + (b.getRed() - a.getRed()) * clamped);
        int g = Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * clamped);
        int bl = Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * clamped);
        int al = Math.round(a.getAlpha() + (b.getAlpha() - a.getAlpha()) * clamped);
        return new Color(clampByte(r), clampByte(g), clampByte(bl), clampByte(al));
    }

    private static Color parseHex(String hex) {
        try {
            int len = hex.length();
            if (len == 3) {
                int r = parseHexNibble(hex.charAt(0)) * 17;
                int g = parseHexNibble(hex.charAt(1)) * 17;
                int b = parseHexNibble(hex.charAt(2)) * 17;
                return new Color(r, g, b);
            }
            if (len == 4) {
                int r = parseHexNibble(hex.charAt(0)) * 17;
                int g = parseHexNibble(hex.charAt(1)) * 17;
                int b = parseHexNibble(hex.charAt(2)) * 17;
                int a = parseHexNibble(hex.charAt(3)) * 17;
                return new Color(r, g, b, a);
            }
            if (len == 6) {
                int rgb = Integer.parseInt(hex, 16);
                return new Color((rgb >>> 16) & 0xFF, (rgb >>> 8) & 0xFF, rgb & 0xFF);
            }
            if (len == 8) {
                long rgba = Long.parseLong(hex, 16);
                int r = (int) ((rgba >>> 24) & 0xFF);
                int g = (int) ((rgba >>> 16) & 0xFF);
                int b = (int) ((rgba >>> 8) & 0xFF);
                int a = (int) (rgba & 0xFF);
                return new Color(r, g, b, a);
            }
        } catch (NumberFormatException ignored) {
            return null;
        }
        return null;
    }

    private static int parseHexNibble(char c) {
        int digit = Character.digit(c, 16);
        if (digit < 0) {
            throw new NumberFormatException("Invalid hex digit");
        }
        return digit;
    }

    private static Color parseRgb(String lower) {
        int open = lower.indexOf('(');
        int close = lower.lastIndexOf(')');
        if (open < 0 || close <= open) {
            return null;
        }
        String inner = lower.substring(open + 1, close).replace('/', ' ').trim();
        String[] parts = inner.split("[\\s,]+");
        if (parts.length < 3) {
            return null;
        }
        int r = parseChannel(parts[0]);
        int g = parseChannel(parts[1]);
        int b = parseChannel(parts[2]);
        if (r < 0 || g < 0 || b < 0) {
            return null;
        }
        int a = 255;
        if (parts.length >= 4) {
            float alpha = NumberParser.parsePercentageOrFraction(parts[3], Float.NaN);
            if (Float.isNaN(alpha)) {
                return null;
            }
            a = clampByte(Math.round(alpha * 255.0F));
        }
        return new Color(r, g, b, a);
    }

    private static int parseChannel(String token) {
        if (token.endsWith("%")) {
            float pct = NumberParser.parseFloat(token.substring(0, token.length() - 1), Float.NaN);
            return Float.isNaN(pct) ? -1 : clampByte(Math.round(pct * 2.55F));
        }
        float val = NumberParser.parseFloat(token, Float.NaN);
        return Float.isNaN(val) ? -1 : clampByte(Math.round(val));
    }

    private static int clampByte(int value) {
        return Math.max(0, Math.min(255, value));
    }
}
