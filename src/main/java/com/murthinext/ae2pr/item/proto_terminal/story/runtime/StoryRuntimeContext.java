package com.murthinext.ae2pr.item.proto_terminal.story.runtime;

import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public final class StoryRuntimeContext {

    @FunctionalInterface
    public interface ToolCallListener {
        void onToolCall(String name, List<Object> args, Object result);
    }

    private static final ToolCallListener NO_OP_LISTENER = (name, args, result) -> {};
    private static final BooleanSupplier NEVER_SUPPRESSED = () -> false;

    private final boolean validationMode;
    private final String playerName;
    private final Supplier<Player> playerSupplier;
    private final Supplier<Level> levelSupplier;
    private final Predicate<String> completedLookup;
    private final Function<StoryFunctionCall, Optional<Object>> serverValueLookup;
    private final Consumer<StoryFunctionCall> onServerValueMiss;
    private final ToolCallListener toolCallListener;
    private final BooleanSupplier silentMode;
    private final RandomSource random;

    private StoryRuntimeContext(
            boolean validationMode,
            String playerName,
            Supplier<Player> playerSupplier,
            Supplier<Level> levelSupplier,
            Predicate<String> completedLookup,
            Function<StoryFunctionCall, Optional<Object>> serverValueLookup,
            Consumer<StoryFunctionCall> onServerValueMiss,
            ToolCallListener toolCallListener,
            BooleanSupplier silentMode,
            RandomSource random) {
        this.validationMode = validationMode;
        this.playerName = playerName == null ? "?" : playerName;
        this.playerSupplier = playerSupplier;
        this.levelSupplier = levelSupplier;
        this.completedLookup = completedLookup;
        this.serverValueLookup = serverValueLookup;
        this.onServerValueMiss = onServerValueMiss;
        this.toolCallListener = toolCallListener == null ? NO_OP_LISTENER : toolCallListener;
        this.silentMode = silentMode == null ? NEVER_SUPPRESSED : silentMode;
        this.random = random;
    }

    public static StoryRuntimeContext validation(String playerName) {
        return new StoryRuntimeContext(
                true,
                playerName,
                () -> null,
                () -> null,
                id -> false,
                call -> Optional.empty(),
                call -> {},
                NO_OP_LISTENER,
                NEVER_SUPPRESSED,
                RandomSource.create(0L));
    }

    public static StoryRuntimeContext live(
            String playerName,
            Supplier<Player> playerSupplier,
            Supplier<Level> levelSupplier,
            Predicate<String> completedLookup,
            Function<StoryFunctionCall, Optional<Object>> serverValueLookup,
            Consumer<StoryFunctionCall> onServerValueMiss) {
        return new StoryRuntimeContext(
                false,
                playerName,
                playerSupplier,
                levelSupplier,
                completedLookup,
                serverValueLookup,
                onServerValueMiss,
                NO_OP_LISTENER,
                NEVER_SUPPRESSED,
                RandomSource.create());
    }

    public StoryRuntimeContext withCompletedLookup(Predicate<String> lookup) {
        return new StoryRuntimeContext(
                validationMode,
                playerName,
                playerSupplier,
                levelSupplier,
                lookup,
                serverValueLookup,
                onServerValueMiss,
                toolCallListener,
                silentMode,
                random);
    }

    public StoryRuntimeContext withToolCallListener(ToolCallListener listener) {
        return new StoryRuntimeContext(
                validationMode,
                playerName,
                playerSupplier,
                levelSupplier,
                completedLookup,
                serverValueLookup,
                onServerValueMiss,
                listener,
                silentMode,
                random);
    }

    public StoryRuntimeContext withSilentMode(BooleanSupplier silent) {
        return new StoryRuntimeContext(
                validationMode,
                playerName,
                playerSupplier,
                levelSupplier,
                completedLookup,
                serverValueLookup,
                onServerValueMiss,
                toolCallListener,
                silent,
                random);
    }

    public boolean isValidationMode() {
        return validationMode;
    }

    public String playerName() {
        return playerName;
    }

    public Player player() {
        return playerSupplier.get();
    }

    public Level level() {
        return levelSupplier.get();
    }

    public boolean isCompleted(String nodeId) {
        return completedLookup.test(nodeId);
    }

    public Optional<Object> lookupServerValue(StoryFunctionCall call) {
        return serverValueLookup.apply(call);
    }

    public void notifyServerValueMiss(StoryFunctionCall call) {
        if (!silentMode.getAsBoolean()) {
            onServerValueMiss.accept(call);
        }
    }

    public void recordToolCall(String name, List<Object> args, Object result) {
        if (!validationMode && !silentMode.getAsBoolean()) {
            toolCallListener.onToolCall(name, args, result);
        }
    }

    public RandomSource random() {
        return random;
    }
}
