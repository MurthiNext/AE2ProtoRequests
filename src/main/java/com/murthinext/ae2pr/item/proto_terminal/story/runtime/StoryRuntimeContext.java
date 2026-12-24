package com.murthinext.ae2pr.item.proto_terminal.story.runtime;

import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public final class StoryRuntimeContext {

    private final boolean validationMode;
    private final String playerName;
    private final Supplier<Player> playerSupplier;
    private final Supplier<Level> levelSupplier;
    private final Predicate<String> completedLookup;
    private final Function<StoryFunctionCall, Optional<Object>> serverValueLookup;
    private final Consumer<StoryFunctionCall> onServerValueMiss;
    private final RandomSource random;

    private StoryRuntimeContext(
            boolean validationMode,
            String playerName,
            Supplier<Player> playerSupplier,
            Supplier<Level> levelSupplier,
            Predicate<String> completedLookup,
            Function<StoryFunctionCall, Optional<Object>> serverValueLookup,
            Consumer<StoryFunctionCall> onServerValueMiss,
            RandomSource random) {
        this.validationMode = validationMode;
        this.playerName = playerName == null ? "?" : playerName;
        this.playerSupplier = playerSupplier;
        this.levelSupplier = levelSupplier;
        this.completedLookup = completedLookup;
        this.serverValueLookup = serverValueLookup;
        this.onServerValueMiss = onServerValueMiss;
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
        onServerValueMiss.accept(call);
    }

    public RandomSource random() {
        return random;
    }
}
