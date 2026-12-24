package com.murthinext.ae2pr.item.proto_terminal.story.runtime;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import net.minecraft.network.FriendlyByteBuf;

public final class StoryFunctionCall {

    public static final int MAX_ARGS = 16;
    public static final int MAX_NAME_LENGTH = 128;
    public static final int MAX_KEY_LENGTH = 512;

    private final String name;
    private final List<Object> args;
    private final String key;

    public StoryFunctionCall(String name, List<Object> args) {
        if (name == null || name.isBlank() || name.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException("Invalid story function name: " + name);
        }
        List<Object> normalized = new ArrayList<>(args == null ? 0 : args.size());
        if (args != null) {
            if (args.size() > MAX_ARGS) {
                throw new IllegalArgumentException("Too many story function arguments: " + args.size());
            }
            for (Object arg : args) {
                normalized.add(StoryValue.normalize(arg));
            }
        }
        this.name = name;
        this.args = Collections.unmodifiableList(normalized);
        this.key = buildKey(name, this.args);
    }

    private static String buildKey(String name, List<Object> args) {
        StringBuilder builder = new StringBuilder(name);
        for (Object arg : args) {
            builder.append('\u001f').append(StoryValue.encodeKeyPart(arg));
        }
        String result = builder.toString();
        if (result.length() > MAX_KEY_LENGTH) {
            throw new IllegalArgumentException("Story function call key is too long: " + name);
        }
        return result;
    }

    public String name() {
        return name;
    }

    public List<Object> args() {
        return args;
    }

    public String key() {
        return key;
    }

    public StoryArgs toArgs() {
        return StoryArgs.ofList(args);
    }

    public void write(FriendlyByteBuf buffer) {
        buffer.writeUtf(name, MAX_NAME_LENGTH);
        buffer.writeVarInt(args.size());
        for (Object arg : args) {
            StoryValue.write(buffer, arg);
        }
    }

    public static StoryFunctionCall read(FriendlyByteBuf buffer) {
        String name = buffer.readUtf(MAX_NAME_LENGTH);
        int count = Math.min(Math.max(buffer.readVarInt(), 0), MAX_ARGS);
        List<Object> args = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            args.add(StoryValue.read(buffer));
        }
        return new StoryFunctionCall(name, args);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof StoryFunctionCall call && key.equals(call.key);
    }

    @Override
    public int hashCode() {
        return Objects.hash(key);
    }

    @Override
    public String toString() {
        return name + args;
    }
}
