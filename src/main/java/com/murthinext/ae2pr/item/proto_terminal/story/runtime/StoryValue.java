package com.murthinext.ae2pr.item.proto_terminal.story.runtime;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import net.minecraft.network.FriendlyByteBuf;

public final class StoryValue {

    public static final int MAX_STRING_LENGTH = 4096;

    private static final byte TYPE_NULL = 0;
    private static final byte TYPE_BOOLEAN = 1;
    private static final byte TYPE_INT = 2;
    private static final byte TYPE_FLOAT = 3;
    private static final byte TYPE_STRING = 4;

    private StoryValue() {}

    public static Object normalize(Object raw) {
        if (raw == null) {
            return null;
        }
        if (raw instanceof Boolean || raw instanceof Integer) {
            return raw;
        }
        if (raw instanceof Byte || raw instanceof Short) {
            return ((Number) raw).intValue();
        }
        if (raw instanceof Long number) {
            if (number >= Integer.MIN_VALUE && number <= Integer.MAX_VALUE) {
                return number.intValue();
            }
            return number.floatValue();
        }
        if (raw instanceof Float number) {
            return Float.isFinite(number) ? number : 0.0F;
        }
        if (raw instanceof Double number) {
            return Double.isFinite(number) ? number.floatValue() : 0.0F;
        }
        if (raw instanceof Number number) {
            double value = number.doubleValue();
            return Double.isFinite(value) ? (float) value : 0.0F;
        }
        if (raw instanceof CharSequence text) {
            String value = text.toString();
            return value.length() <= MAX_STRING_LENGTH ? value : value.substring(0, MAX_STRING_LENGTH);
        }
        throw new IllegalArgumentException(
                "Unsupported Ink runtime value type: " + raw.getClass().getName());
    }

    public static Object fromJson(JsonElement element) {
        if (element == null || element.isJsonNull()) {
            return null;
        }
        if (!element.isJsonPrimitive()) {
            throw new IllegalArgumentException("Story function argument must be a primitive value");
        }
        return fromPrimitive(element.getAsJsonPrimitive());
    }

    public static Object fromPrimitive(JsonPrimitive primitive) {
        if (primitive == null) {
            return null;
        }
        if (primitive.isBoolean()) {
            return primitive.getAsBoolean();
        }
        if (primitive.isNumber()) {
            String text = primitive.getAsString();
            if (text.contains(".") || text.contains("e") || text.contains("E")) {
                return normalize(primitive.getAsFloat());
            }
            return normalize(primitive.getAsLong());
        }
        return normalize(primitive.getAsString());
    }

    public static String encodeKeyPart(Object value) {
        Object normalized = normalize(value);
        if (normalized == null) {
            return "n:";
        }
        if (normalized instanceof Boolean bool) {
            return "b:" + bool;
        }
        if (normalized instanceof Integer number) {
            return "i:" + number;
        }
        if (normalized instanceof Float number) {
            return "f:" + Float.floatToIntBits(number);
        }
        return "s:" + normalized;
    }

    public static void write(FriendlyByteBuf buffer, Object raw) {
        Object value = normalize(raw);
        if (value == null) {
            buffer.writeByte(TYPE_NULL);
        } else if (value instanceof Boolean bool) {
            buffer.writeByte(TYPE_BOOLEAN);
            buffer.writeBoolean(bool);
        } else if (value instanceof Integer number) {
            buffer.writeByte(TYPE_INT);
            buffer.writeVarInt(number);
        } else if (value instanceof Float number) {
            buffer.writeByte(TYPE_FLOAT);
            buffer.writeFloat(number);
        } else {
            buffer.writeByte(TYPE_STRING);
            buffer.writeUtf((String) value, MAX_STRING_LENGTH);
        }
    }

    public static Object read(FriendlyByteBuf buffer) {
        byte type = buffer.readByte();
        return switch (type) {
            case TYPE_NULL -> null;
            case TYPE_BOOLEAN -> buffer.readBoolean();
            case TYPE_INT -> buffer.readVarInt();
            case TYPE_FLOAT -> normalize(buffer.readFloat());
            case TYPE_STRING -> buffer.readUtf(MAX_STRING_LENGTH);
            default -> throw new IllegalArgumentException("Unknown Ink runtime value tag: " + type);
        };
    }
}
