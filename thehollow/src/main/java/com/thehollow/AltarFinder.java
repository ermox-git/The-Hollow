package com.thehollow;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;

/**
 * /thehollow altar: finds the nearest Hollow Altar in the chunks that are currently loaded
 * around you (it never loads or generates chunks, so it is instant and safe).
 */
public final class AltarFinder {
    private static final int CHUNK_RADIUS = 24; // about 384 blocks, limited by what is loaded
    private static final String[] COMPASS = {
            "north", "north-east", "east", "south-east", "south", "south-west", "west", "north-west"
    };

    private AltarFinder() {}

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(CommandManager.literal("thehollow")
                        .requires(source -> !HollowConfig.get().commands.altarRequiresOp
                                || source.hasPermissionLevel(2))
                        .then(CommandManager.literal("altar").executes(AltarFinder::run))));
    }

    private static int run(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        ServerWorld world = source.getWorld();
        Vec3d origin = source.getPosition();
        int originChunkX = ((int) Math.floor(origin.x)) >> 4;
        int originChunkZ = ((int) Math.floor(origin.z)) >> 4;

        BlockPos best = null;
        double bestDistSq = Double.MAX_VALUE;
        int found = 0;

        for (int cx = originChunkX - CHUNK_RADIUS; cx <= originChunkX + CHUNK_RADIUS; cx++) {
            for (int cz = originChunkZ - CHUNK_RADIUS; cz <= originChunkZ + CHUNK_RADIUS; cz++) {
                WorldChunk chunk = world.getChunkManager().getWorldChunk(cx, cz);
                if (chunk == null) continue; // not loaded: skip, never load it
                ChunkSection[] sections = chunk.getSectionArray();
                for (int i = 0; i < sections.length; i++) {
                    ChunkSection section = sections[i];
                    if (section == null || section.isEmpty()) continue;
                    if (!section.hasAny(state -> state.isOf(ModBlocks.HOLLOW_ALTAR))) continue;
                    int baseY = (chunk.getBottomSectionCoord() + i) << 4;
                    for (int x = 0; x < 16; x++) {
                        for (int y = 0; y < 16; y++) {
                            for (int z = 0; z < 16; z++) {
                                if (!section.getBlockState(x, y, z).isOf(ModBlocks.HOLLOW_ALTAR)) continue;
                                BlockPos pos = new BlockPos((cx << 4) + x, baseY + y, (cz << 4) + z);
                                found++;
                                double distSq = origin.squaredDistanceTo(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
                                if (distSq < bestDistSq) {
                                    bestDistSq = distSq;
                                    best = pos;
                                }
                            }
                        }
                    }
                }
            }
        }

        if (best == null) {
            source.sendError(Text.literal("No Hollow Altar in the loaded area around you. Get closer and try again."));
            return 0;
        }

        double dx = best.getX() + 0.5 - origin.x;
        double dz = best.getZ() + 0.5 - origin.z;
        double degrees = Math.toDegrees(Math.atan2(dx, -dz)); // 0 = north, 90 = east
        if (degrees < 0) degrees += 360.0;
        String direction = COMPASS[(int) Math.round(degrees / 45.0) % 8];
        long distance = Math.round(Math.sqrt(bestDistSq));

        String coords = best.getX() + " " + best.getY() + " " + best.getZ();
        MutableText coordText = Text.literal("[" + coords + "]").setStyle(Style.EMPTY
                .withColor(Formatting.GOLD)
                .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/tp @s " + coords)));
        MutableText message = Text.literal("Nearest Hollow Altar: ")
                .append(coordText)
                .append(Text.literal(" " + distance + " blocks to the " + direction
                        + (found > 1 ? " (" + found + " found nearby)" : "")));
        source.sendFeedback(() -> message, false);
        return Command.SINGLE_SUCCESS;
    }
}
