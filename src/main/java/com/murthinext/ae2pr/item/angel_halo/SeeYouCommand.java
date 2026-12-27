package com.murthinext.ae2pr.item.angel_halo;

import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;

final class SeeYouCommand {

    private SeeYouCommand() {}

    static void register(RegisterCommandsEvent event) {
        event.getDispatcher()
                .register(Commands.literal("ae2pr")
                        .then(Commands.literal("seeyou")
                                .requires(SeeYouCommand::isSelfPlayer)
                                .executes(SeeYouCommand::execute)));
    }

    private static boolean isSelfPlayer(CommandSourceStack source) {
        return source.source instanceof ServerPlayer sender && source.getEntity() == sender;
    }

    private static int execute(CommandContext<CommandSourceStack> context) {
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
}
