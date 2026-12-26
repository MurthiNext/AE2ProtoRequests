package com.murthinext.ae2pr.item.proto_terminal.story.runtime;

import java.util.Optional;
import java.util.regex.Pattern;
import net.minecraft.server.level.ServerPlayer;

public final class StoryFunction {

    public static final int VARIADIC = -1;
    private static final Pattern VALID_NAME = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");

    public enum Side {
        CLIENT,
        SERVER,
        HYBRID
    }

    @FunctionalInterface
    public interface ClientEvaluator {
        Object evaluate(StoryRuntimeContext context, StoryArgs args);
    }

    @FunctionalInterface
    public interface ServerEvaluator {
        Object evaluate(ServerPlayer player, StoryArgs args);
    }

    private final String name;
    private final int arity;
    private final Side side;
    private final boolean lookaheadSafe;
    private final Object defaultValue;
    private final ClientEvaluator clientEvaluator;
    private final ServerEvaluator serverEvaluator;

    public StoryFunction(
            String name,
            int arity,
            Side side,
            boolean lookaheadSafe,
            Object defaultValue,
            ClientEvaluator clientEvaluator,
            ServerEvaluator serverEvaluator) {
        if (name == null
                || name.length() > StoryFunctionCall.MAX_NAME_LENGTH
                || !VALID_NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("Invalid story function name: " + name);
        }
        if (arity < VARIADIC || arity > StoryFunctionCall.MAX_ARGS) {
            throw new IllegalArgumentException("Invalid story function arity for " + name + ": " + arity);
        }
        if (side == Side.CLIENT && clientEvaluator == null) {
            throw new IllegalArgumentException("Client story function requires a client evaluator: " + name);
        }
        if (side == Side.SERVER && serverEvaluator == null) {
            throw new IllegalArgumentException("Server story function requires a server evaluator: " + name);
        }
        if (side == Side.HYBRID && (clientEvaluator == null || serverEvaluator == null)) {
            throw new IllegalArgumentException("Hybrid story function requires both evaluators: " + name);
        }
        this.name = name;
        this.arity = arity;
        this.side = side;
        this.lookaheadSafe = lookaheadSafe;
        this.defaultValue = StoryValue.normalize(defaultValue);
        this.clientEvaluator = clientEvaluator;
        this.serverEvaluator = serverEvaluator;
    }

    public String name() {
        return name;
    }

    public int arity() {
        return arity;
    }

    public Side side() {
        return side;
    }

    public boolean lookaheadSafe() {
        return lookaheadSafe;
    }

    public Object defaultValue() {
        return defaultValue;
    }

    public boolean acceptsArity(int count) {
        return arity == VARIADIC || arity == count;
    }

    public boolean requiresServer() {
        return side == Side.SERVER || side == Side.HYBRID;
    }

    public boolean canEvaluateOnServer() {
        return serverEvaluator != null;
    }

    public Object evaluateOnClient(StoryRuntimeContext context, StoryArgs args) {
        if (!acceptsArity(args.size())) {
            throw new IllegalArgumentException(
                    "Story function '" + name + "' expects " + arity + " arguments, got " + args.size());
        }
        if (context.isValidationMode()) {
            return defaultValue;
        }
        if (side == Side.CLIENT) {
            return StoryValue.normalize(clientEvaluator.evaluate(context, args));
        }
        StoryFunctionCall call = new StoryFunctionCall(name, args.asList());
        Optional<Object> cached = context.lookupServerValue(call);
        if (cached.isPresent()) {
            return StoryValue.normalize(cached.get());
        }
        context.notifyServerValueMiss(call);
        if (side == Side.HYBRID && clientEvaluator != null) {
            return StoryValue.normalize(clientEvaluator.evaluate(context, args));
        }
        return defaultValue;
    }

    public Object evaluateOnServer(ServerPlayer player, StoryArgs args) {
        if (serverEvaluator == null) {
            throw new IllegalStateException("Story function cannot be evaluated on server: " + name);
        }
        if (!acceptsArity(args.size())) {
            throw new IllegalArgumentException(
                    "Story function '" + name + "' expects " + arity + " arguments, got " + args.size());
        }
        return StoryValue.normalize(serverEvaluator.evaluate(player, args));
    }
}
