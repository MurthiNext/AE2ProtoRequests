package com.murthinext.ae2pr.third_party.jsvg;

import java.util.Locale;

final class Length {

    static final Length ZERO = new Length(0.0F, Unit.RAW);
    static final Length UNSPECIFIED = new Length(Float.NaN, Unit.RAW);

    enum Unit {
        RAW,
        PERCENT,
        PT,
        PC,
        MM,
        CM,
        IN,
        EM,
        EX
    }

    enum Axis {
        WIDTH,
        HEIGHT,
        NORMALIZED
    }

    private static final float DPI = 96.0F;
    private static final float DEFAULT_FONT_SIZE = 12.0F;
    private static final float DEFAULT_EX_SIZE = 6.0F;

    private final float value;
    private final Unit unit;

    Length(float value, Unit unit) {
        this.value = value;
        this.unit = unit;
    }

    static Length ofRaw(float value) {
        return new Length(value, Unit.RAW);
    }

    static Length ofPercent(float value) {
        return new Length(value, Unit.PERCENT);
    }

    static Length parse(String text, Length fallback) {
        if (text == null) {
            return fallback;
        }
        String trimmed = text.trim();
        if (trimmed.isEmpty()) {
            return fallback;
        }
        int len = trimmed.length();
        int numEnd = len;
        Unit parsedUnit = Unit.RAW;
        if (trimmed.endsWith("%")) {
            parsedUnit = Unit.PERCENT;
            numEnd = len - 1;
        } else if (len >= 2) {
            String suffix = trimmed.substring(len - 2).toLowerCase(Locale.ROOT);
            switch (suffix) {
                case "px" -> {
                    parsedUnit = Unit.RAW;
                    numEnd = len - 2;
                }
                case "pt" -> {
                    parsedUnit = Unit.PT;
                    numEnd = len - 2;
                }
                case "pc" -> {
                    parsedUnit = Unit.PC;
                    numEnd = len - 2;
                }
                case "mm" -> {
                    parsedUnit = Unit.MM;
                    numEnd = len - 2;
                }
                case "cm" -> {
                    parsedUnit = Unit.CM;
                    numEnd = len - 2;
                }
                case "in" -> {
                    parsedUnit = Unit.IN;
                    numEnd = len - 2;
                }
                case "em" -> {
                    parsedUnit = Unit.EM;
                    numEnd = len - 2;
                }
                case "ex" -> {
                    parsedUnit = Unit.EX;
                    numEnd = len - 2;
                }
                default -> {}
            }
        }
        float parsed = NumberParser.parseFloat(trimmed.substring(0, numEnd), Float.NaN);
        if (Float.isNaN(parsed)) {
            return fallback;
        }
        return new Length(parsed, parsedUnit);
    }

    boolean isSpecified() {
        return !Float.isNaN(value);
    }

    float rawValue() {
        return value;
    }

    boolean isPercent() {
        return unit == Unit.PERCENT;
    }

    float resolve(float viewWidth, float viewHeight, Axis axis) {
        if (!isSpecified()) {
            return 0.0F;
        }
        return switch (unit) {
            case RAW -> value;
            case PERCENT -> {
                float ref = switch (axis) {
                    case WIDTH -> viewWidth;
                    case HEIGHT -> viewHeight;
                    case NORMALIZED -> (float) Math.hypot(viewWidth, viewHeight) / (float) Math.sqrt(2.0);
                };
                yield (value / 100.0F) * ref;
            }
            case PT -> value * DPI / 72.0F;
            case PC -> value * DPI / 6.0F;
            case MM -> value * DPI / 25.4F;
            case CM -> value * DPI / 2.54F;
            case IN -> value * DPI;
            case EM -> value * DEFAULT_FONT_SIZE;
            case EX -> value * DEFAULT_EX_SIZE;
        };
    }

    float resolveObjectBox(float origin, float span) {
        if (!isSpecified()) {
            return origin;
        }
        float fraction = unit == Unit.PERCENT ? value / 100.0F : value;
        return origin + fraction * span;
    }

    float resolveObjectSpan(float span) {
        if (!isSpecified()) {
            return 0.0F;
        }
        float fraction = unit == Unit.PERCENT ? value / 100.0F : value;
        return fraction * span;
    }
}
