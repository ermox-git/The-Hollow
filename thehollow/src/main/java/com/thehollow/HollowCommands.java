package com.thehollow;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.server.command.CommandManager;

/** All /thehollow subcommands in one place. */
public final class HollowCommands {
    private HollowCommands() {}

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(CommandManager.literal("thehollow")
                        .requires(source -> !HollowConfig.get().commands.altarRequiresOp
                                || source.hasPermissionLevel(2))
                        .then(CommandManager.literal("altar").executes(AltarFinder::run))
                        .then(CommandManager.literal("panel")
                                .requires(source -> source.hasPermissionLevel(2))
                                .executes(ConfigNetworking::openPanel))));
    }
}
