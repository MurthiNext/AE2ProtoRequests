package com.murthinext.ae2pr.core.registry;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.murthinext.ae2pr.core.network.ModNetwork;
import com.murthinext.ae2pr.item.angel_halo.AngelHaloProtection;
import com.murthinext.ae2pr.item.proto_terminal.network.StorySyncPacket;
import com.murthinext.ae2pr.item.proto_terminal.story.ProgressStore;
import com.murthinext.ae2pr.item.proto_terminal.story.StoryTracker;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;

public final class ModCommands {

    private static final int STORY_PERMISSION = 2;

    private ModCommands() {}

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher()
                .register(Commands.literal("ae2pr")
                        .then(storyBranch())
                        .then(seeyouBranch())
                        .executes(context -> storyUsage(context.getSource())));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> storyBranch() {
        return Commands.literal("story")
                .requires(source -> source.hasPermission(STORY_PERMISSION))
                .then(Commands.literal("resetAll")
                        .executes(context -> resetAllStory(context.getSource(), self(context)))
                        .then(targets()
                                .executes(context -> resetAllStory(
                                        context.getSource(),
                                        List.copyOf(EntityArgument.getPlayers(context, "targets"))))))
                .then(Commands.literal("reset")
                        .then(Commands.argument("block", StringArgumentType.string())
                                .executes(context -> resetStoryBlock(
                                        context.getSource(),
                                        StringArgumentType.getString(context, "block"),
                                        self(context)))
                                .then(targets()
                                        .executes(context -> resetStoryBlock(
                                                context.getSource(),
                                                StringArgumentType.getString(context, "block"),
                                                List.copyOf(EntityArgument.getPlayers(context, "targets")))))))
                .executes(context -> storyUsage(context.getSource()));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> seeyouBranch() {
        return Commands.literal("seeyou").requires(ModCommands::isSelfPlayer).executes(ModCommands::seeyou);
    }

    private static boolean isSelfPlayer(CommandSourceStack source) {
        return source.source instanceof ServerPlayer sender && source.getEntity() == sender;
    }

    private static int seeyou(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        if (!(source.source instanceof ServerPlayer player) || source.getEntity() != player) {
            source.sendFailure(Component.translatable("commands.ae2pr.seeyou.self_only"));
            return 0;
        }
        if (!AngelHaloProtection.isWearing(player)) {
            source.sendFailure(Component.translatable("commands.ae2pr.seeyou.not_wearing"));
            return 0;
        }
        return AngelHaloProtection.forceKill(player) ? 1 : 0;
    }

    private static RequiredArgumentBuilder<CommandSourceStack, ?> targets() {
        return Commands.argument("targets", EntityArgument.players());
    }

    private static List<ServerPlayer> self(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        return List.of(context.getSource().getPlayerOrException());
    }

    private static int resetAllStory(CommandSourceStack source, List<ServerPlayer> targets) {
        ProgressStore data = ProgressStore.get(source.getServer());
        for (ServerPlayer player : targets) {
            data.resetAll(player.getUUID());
            StoryTracker.onProgressReset(player);
            syncStory(data, player);
        }
        source.sendSuccess(
                () -> Component.translatable("commands.ae2pr.story.reset_all.success", names(targets)), true);
        return targets.size();
    }

    private static int resetStoryBlock(CommandSourceStack source, String block, List<ServerPlayer> targets) {
        ResourceLocation location = ResourceLocation.tryParse(block.contains(":") ? block : "ae2pr:" + block);
        if (location == null) {
            return storyUsage(source);
        }
        ProgressStore data = ProgressStore.get(source.getServer());
        List<ServerPlayer> reset = new ArrayList<>();
        for (ServerPlayer player : targets) {
            if (data.resetNode(player.getUUID(), location.toString())) {
                reset.add(player);
            }
            StoryTracker.onProgressReset(player);
            syncStory(data, player);
        }
        if (reset.isEmpty()) {
            source.sendFailure(Component.translatable("commands.ae2pr.story.reset.none", names(targets), block));
            return 0;
        }
        source.sendSuccess(
                () -> Component.translatable("commands.ae2pr.story.reset.success", names(reset), block), true);
        return reset.size();
    }

    private static void syncStory(ProgressStore data, ServerPlayer player) {
        ModNetwork.sendToPlayer(player, new StorySyncPacket(data.get(player.getUUID())));
    }

    private static String names(List<ServerPlayer> players) {
        return players.stream().map(ServerPlayer::getScoreboardName).collect(Collectors.joining(", "));
    }

    private static int storyUsage(CommandSourceStack source) {
        source.sendFailure(Component.translatable("commands.ae2pr.story.usage"));
        return 0;
    }
}
