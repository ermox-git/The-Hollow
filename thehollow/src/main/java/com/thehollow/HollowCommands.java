package com.thehollow;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.server.command.CommandManager;

/** All /thehollow subcommands in one place. */
public final class HollowCommands {
    private HollowCommands() {}

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(CommandManager.literal("thehollow")
                        .then(CommandManager.literal("panel")
                                .requires(source -> source.hasPermissionLevel(2))
                                .executes(ConfigNetworking::openPanel))));
    }
}
