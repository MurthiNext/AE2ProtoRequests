package com.murthinext.ae2pr.item.proto_terminal.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

// 剧情台词时间线与标点断行工具
@OnlyIn(Dist.CLIENT)
final class ScriptText {

    private static final float GLYPHS_PER_SECOND = 34;
    private static final Pattern DELAY =
            Pattern.compile("<delay\\s*=\\s*(\\d{1,5})\\s*/?\\s*>", Pattern.CASE_INSENSITIVE);
    private static final Pattern LINE_BREAK = Pattern.compile("<br\\s*/?\\s*>", Pattern.CASE_INSENSITIVE);
    private static final int MAX_DELAY = 60000;
    private static final String BREAK_PUNCTUATION = "，。、；：！？…～·,.;:!?)]}\"'》」』】〕〉”）’";
    private static final float MIN_BREAK_FRACTION = 0.5F;

    private final String plain;
    // timeline[i] 为显示完前 i 个字符所需的秒数
    private final double[] timeline;
    private final double totalDuration;
    private final boolean hasTrailingDelay;

    private ScriptText(String raw) {
        StringBuilder visible = new StringBuilder(raw.length());
        int[] pauses = new int[raw.length() + 1];
        Matcher matcher = DELAY.matcher(raw);
        int cursor = 0;
        while (matcher.find()) {
            visible.append(raw, cursor, matcher.start());
            pauses[visible.length()] =
                    Math.min(MAX_DELAY, pauses[visible.length()] + Integer.parseInt(matcher.group(1)));
            cursor = matcher.end();
        }
        visible.append(raw, cursor, raw.length());
        plain = visible.toString();
        timeline = new double[plain.length() + 1];
        for (int i = 0; i < plain.length(); i++) {
            timeline[i + 1] = timeline[i] + 1.0 / GLYPHS_PER_SECOND + Math.min(MAX_DELAY, pauses[i]) / 1000.0;
        }
        int trailingPause = pauses[plain.length()];
        hasTrailingDelay = trailingPause > 0;
        totalDuration = timeline[plain.length()] + trailingPause / 1000.0;
    }

    static ScriptText of(String raw) {
        return new ScriptText(raw == null ? "" : raw);
    }

    static String playerName() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.player == null
                ? "?"
                : minecraft.player.getGameProfile().getName();
    }

    static String plainOf(String raw) {
        return LINE_BREAK.matcher(DELAY.matcher(raw).replaceAll("")).replaceAll("");
    }

    static List<String> wrap(Font font, String text, int width) {
        List<String> lines = new ArrayList<>();
        for (String paragraph : text.split("\n", -1)) {
            if (paragraph.isEmpty()) {
                lines.add("");
                continue;
            }
            String rest = paragraph;
            while (!rest.isEmpty()) {
                String piece = font.plainSubstrByWidth(rest, width);
                if (piece.isEmpty()) {
                    piece = rest.substring(0, 1);
                } else if (piece.length() < rest.length()) {
                    piece = breakAtPunctuation(font, piece, width);
                }
                lines.add(piece);
                rest = rest.substring(piece.length());
                while (rest.startsWith(" ")) {
                    rest = rest.substring(1);
                }
            }
        }
        return List.copyOf(lines);
    }

    private static String breakAtPunctuation(Font font, String piece, int width) {
        int cut = piece.length();
        while (cut > 0 && BREAK_PUNCTUATION.indexOf(piece.charAt(cut - 1)) < 0) {
            cut--;
        }
        return cut > 0 && font.width(piece.substring(0, cut)) >= width * MIN_BREAK_FRACTION
                ? piece.substring(0, cut)
                : piece;
    }

    String plain() {
        return plain;
    }

    int length() {
        return plain().length();
    }

    int glyphsAt(double seconds) {
        int low = 0;
        int high = plain.length();
        while (low < high) {
            int mid = (low + high + 1) >>> 1;
            if (timeline[mid] <= seconds) {
                low = mid;
            } else {
                high = mid - 1;
            }
        }
        return low;
    }

    double durationAt(int glyphs) {
        return timeline[Mth.clamp(glyphs, 0, plain.length())];
    }

    double totalDuration() {
        return totalDuration;
    }

    boolean hasTrailingDelay() {
        return hasTrailingDelay;
    }
}
