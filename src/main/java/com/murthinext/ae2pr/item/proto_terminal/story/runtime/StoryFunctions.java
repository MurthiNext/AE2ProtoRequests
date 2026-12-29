package com.murthinext.ae2pr.item.proto_terminal.story.runtime;

import com.bladecoder.ink.runtime.Story;
import com.murthinext.ae2pr.ae2pr;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiPredicate;
import net.minecraft.server.level.ServerPlayer;

/**
 * Ink 剧情外部函数统一注册表。
 */
public final class StoryFunctions {

    private static final Map<String, StoryFunction> REGISTRY = new ConcurrentHashMap<>();
    private static volatile boolean builtinsInitialized;
    private static volatile BiPredicate<ServerPlayer, String> serverCompletedLookup = (player, nodeId) -> false;

    private StoryFunctions() {}

    public static void installCompletedLookup(BiPredicate<ServerPlayer, String> lookup) {
        serverCompletedLookup = Objects.requireNonNull(lookup, "lookup");
    }

    static boolean isStoryCompletedOnServer(ServerPlayer player, String nodeId) {
        return serverCompletedLookup.test(player, nodeId);
    }

    public static void ensureBuiltins() {
        if (!builtinsInitialized) {
            synchronized (StoryFunctions.class) {
                if (!builtinsInitialized) {
                    builtinsInitialized = true;
                    BuiltinStoryFunctions.registerAll();
                }
            }
        }
    }

    public static void register(StoryFunction function) {
        ensureBuiltins();
        StoryFunction existing = REGISTRY.putIfAbsent(function.name(), function);
        if (existing != null) {
            throw new IllegalStateException("Duplicate story external function: " + function.name());
        }
    }

    public static void registerClient(
            String name,
            int arity,
            boolean lookaheadSafe,
            Object defaultValue,
            StoryFunction.ClientEvaluator evaluator) {
        registerClient(name, arity, lookaheadSafe, defaultValue, evaluator, null);
    }

    public static void registerClient(
            String name,
            int arity,
            boolean lookaheadSafe,
            Object defaultValue,
            StoryFunction.ClientEvaluator clientEvaluator,
            StoryFunction.ServerEvaluator serverEvaluator) {
        register(new StoryFunction(
                name, arity, StoryFunction.Side.CLIENT, lookaheadSafe, defaultValue, clientEvaluator, serverEvaluator));
    }

    public static void registerServer(
            String name,
            int arity,
            boolean lookaheadSafe,
            Object defaultValue,
            StoryFunction.ServerEvaluator evaluator) {
        register(new StoryFunction(
                name, arity, StoryFunction.Side.SERVER, lookaheadSafe, defaultValue, null, evaluator));
    }

    public static void registerHybrid(
            String name,
            int arity,
            boolean lookaheadSafe,
            Object defaultValue,
            StoryFunction.ServerEvaluator serverEvaluator,
            StoryFunction.ClientEvaluator clientFallback) {
        register(new StoryFunction(
                name, arity, StoryFunction.Side.HYBRID, lookaheadSafe, defaultValue, clientFallback, serverEvaluator));
    }

    public static Optional<StoryFunction> get(String name) {
        ensureBuiltins();
        return Optional.ofNullable(REGISTRY.get(name));
    }

    public static Collection<StoryFunction> all() {
        ensureBuiltins();
        return Collections.unmodifiableCollection(REGISTRY.values());
    }

    public static void validateCalls(Map<String, Integer> calls) {
        ensureBuiltins();
        for (Map.Entry<String, Integer> entry : calls.entrySet()) {
            String name = entry.getKey();
            int arity = entry.getValue();
            StoryFunction function = REGISTRY.get(name);
            if (function == null) {
                throw new IllegalArgumentException("Unregistered Ink external function: " + name);
            }
            if (!function.acceptsArity(arity)) {
                throw new IllegalArgumentException("Ink external function '" + name + "' expects " + function.arity()
                        + " arguments, script passes " + arity);
            }
        }
    }

    public static void bindAll(Story story, StoryRuntimeContext context) throws Exception {
        bindAll(story, context, true);
    }

    public static void bindAll(Story story, StoryRuntimeContext context, boolean allowLookahead) throws Exception {
        ensureBuiltins();
        for (StoryFunction function : REGISTRY.values()) {
            story.bindExternalFunction(
                    function.name(),
                    rawArgs -> invokeSafely(function, context, rawArgs),
                    allowLookahead && function.lookaheadSafe());
        }
        story.validateExternalBindings();
    }

    private static Object invokeSafely(StoryFunction function, StoryRuntimeContext context, Object... rawArgs) {
        StoryArgs args = StoryArgs.of(rawArgs);
        Object result;
        try {
            result = function.evaluateOnClient(context, args);
        } catch (RuntimeException exception) {
            ae2pr.LOGGER.error("Story external function '{}' threw an exception", function.name(), exception);
            result = function.defaultValue();
        }
        context.recordToolCall(function.name(), args.asList(), result);
        return result;
    }

    public static Optional<Object> evaluateOnServer(ServerPlayer player, StoryFunctionCall call) {
        ensureBuiltins();
        StoryFunction function = REGISTRY.get(call.name());
        if (function == null
                || !function.canEvaluateOnServer()
                || !function.acceptsArity(call.args().size())) {
            return Optional.empty();
        }
        try {
            return Optional.ofNullable(function.evaluateOnServer(player, call.toArgs()));
        } catch (RuntimeException exception) {
            ae2pr.LOGGER.error(
                    "Server story external function '{}' failed for player {}",
                    call.name(),
                    player.getUUID(),
                    exception);
            return Optional.ofNullable(function.defaultValue());
        }
    }
}
