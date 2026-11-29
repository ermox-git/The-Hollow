package com.thehollow;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Control panel traffic: the server opens the panel with the current settings, the client sends edits back. */
public final class ConfigNetworking {
    private ConfigNetworking() {}

    /** Server to client: open the panel showing these settings (JSON). */
    public record OpenPanelPayload(String json) implements CustomPayload {
        public static final CustomPayload.Id<OpenPanelPayload> ID =
                new CustomPayload.Id<>(Identifier.of(TheHollow.MOD_ID, "open_panel"));
        public static final PacketCodec<RegistryByteBuf, OpenPanelPayload> CODEC =
                PacketCodec.tuple(PacketCodecs.STRING, OpenPanelPayload::json, OpenPanelPayload::new);

        @Override
        public CustomPayload.Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    /** Client to server: apply these settings (JSON). Only operators are accepted. */
    public record ApplyConfigPayload(String json) implements CustomPayload {
        public static final CustomPayload.Id<ApplyConfigPayload> ID =
                new CustomPayload.Id<>(Identifier.of(TheHollow.MOD_ID, "apply_config"));
        public static final PacketCodec<RegistryByteBuf, ApplyConfigPayload> CODEC =
                PacketCodec.tuple(PacketCodecs.STRING, ApplyConfigPayload::json, ApplyConfigPayload::new);

        @Override
        public CustomPayload.Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(OpenPanelPayload.ID, OpenPanelPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(ApplyConfigPayload.ID, ApplyConfigPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(ApplyConfigPayload.ID, (payload, context) -> {
            ServerPlayerEntity player = context.player();
            if (!player.getCommandSource().hasPermissionLevel(2)) {
                player.sendMessage(Text.literal("You need operator permission to change Hollow settings."), true);
                return;
            }
            try {
                HollowConfig.apply(HollowConfig.fromJson(payload.json()));
                LiveStats.refreshAll(context.server());
                player.sendMessage(Text.literal("Hollow settings applied."), true);
            } catch (Exception e) {
                player.sendMessage(Text.literal("Those settings were not valid, nothing changed."), true);
            }
        });
    }

    /** /thehollow panel */
    public static int openPanel(CommandContext<ServerCommandSource> context) {
        ServerPlayerEntity player = context.getSource().getPlayer();
        if (player == null) {
            context.getSource().sendError(Text.literal("Only a player can open the panel."));
            return 0;
        }
        ServerPlayNetworking.send(player, new OpenPanelPayload(HollowConfig.get().toJson()));
        return Command.SINGLE_SUCCESS;
    }
}
