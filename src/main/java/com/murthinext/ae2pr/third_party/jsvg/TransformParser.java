package com.murthinext.ae2pr.third_party.jsvg;

import java.awt.geom.AffineTransform;
import java.util.Locale;

final class TransformParser {

    private TransformParser() {}

    static AffineTransform parse(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        AffineTransform result = new AffineTransform();
        boolean any = false;
        int len = text.length();
        int i = 0;
        while (i < len) {
            while (i < len && (Character.isWhitespace(text.charAt(i)) || text.charAt(i) == ',')) {
                i++;
            }
            if (i >= len) {
                break;
            }
            int open = text.indexOf('(', i);
            if (open < 0) {
                break;
            }
            int close = text.indexOf(')', open + 1);
            if (close < 0) {
                break;
            }
            String name = text.substring(i, open).trim().toLowerCase(Locale.ROOT);
            float[] args = NumberParser.parseFloatList(text.substring(open + 1, close));
            AffineTransform part = buildPart(name, args);
            if (part != null) {
                result.concatenate(part);
                any = true;
            }
            i = close + 1;
        }
        return any ? result : null;
    }

    private static AffineTransform buildPart(String name, float[] args) {
        return switch (name) {
            case "matrix" ->
                args.length >= 6 ? new AffineTransform(args[0], args[1], args[2], args[3], args[4], args[5]) : null;
            case "translate" -> {
                if (args.length < 1) {
                    yield null;
                }
                double tx = args[0];
                double ty = args.length >= 2 ? args[1] : 0.0;
                yield AffineTransform.getTranslateInstance(tx, ty);
            }
            case "scale" -> {
                if (args.length < 1) {
                    yield null;
                }
                double sx = args[0];
                double sy = args.length >= 2 ? args[1] : sx;
                yield AffineTransform.getScaleInstance(sx, sy);
            }
            case "rotate" -> {
                if (args.length < 1) {
                    yield null;
                }
                double rad = Math.toRadians(args[0]);
                if (args.length >= 3) {
                    yield AffineTransform.getRotateInstance(rad, args[1], args[2]);
                }
                yield AffineTransform.getRotateInstance(rad);
            }
            case "skewx" ->
                args.length >= 1 ? AffineTransform.getShearInstance(Math.tan(Math.toRadians(args[0])), 0.0) : null;
            case "skewy" ->
                args.length >= 1 ? AffineTransform.getShearInstance(0.0, Math.tan(Math.toRadians(args[0]))) : null;
            default -> null;
        };
    }
}
