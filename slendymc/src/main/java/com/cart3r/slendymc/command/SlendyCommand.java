package com.cart3r.slendymc.command;

import com.cart3r.slendymc.event.GloomEvent;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

public final class SlendyCommand {
    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            for (String root : new String[]{"slendymc", "SlendyMC"}) {
                dispatcher.register(CommandManager.literal(root)
                        .requires(src -> src.hasPermissionLevel(2))
                        .then(CommandManager.literal("gloomling").executes(ctx -> {
                            ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                            if (!GloomEvent.start(p)) {
                                ctx.getSource().sendError(Text.literal("Event already active, or you are not in the Overworld."));
                                return 0;
                            }
                            ctx.getSource().sendFeedback(() -> Text.literal("Gloomling event started."), true);
                            return 1;
                        }))
                        .then(CommandManager.literal("stop").executes(ctx -> {
                            ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                            boolean ended = GloomEvent.end(p, false, false);
                            ctx.getSource().sendFeedback(() -> Text.literal(ended ? "Event stopped." : "No active event."), false);
                            return ended ? 1 : 0;
                        })));
            }
        });
    }

    private SlendyCommand() {}
}
