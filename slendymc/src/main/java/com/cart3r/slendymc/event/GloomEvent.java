package com.cart3r.slendymc.event;

import com.cart3r.slendymc.ModEntities;
import com.cart3r.slendymc.ModItems;
import com.cart3r.slendymc.entity.GloomlingEntity;
import com.cart3r.slendymc.net.FogPayload;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

import java.util.*;

public final class GloomEvent {
    public static final int RELICS_REQUIRED = 5;
    private static final int MIN_PLAYTIME_TICKS = 20 * 60 * 5;
    private static final int AVG_TRIGGER_SECONDS = 180;

    private static final Map<UUID, Integer> TIMERS = new HashMap<>();
    private static final Map<UUID, Session> ACTIVE = new HashMap<>();

    private static final class Session {
        final ServerWorld world;
        UUID gloomling;
        final List<UUID> relics = new ArrayList<>();
        Session(ServerWorld world) { this.world = world; }
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(GloomEvent::tick);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> TIMERS.put(handler.player.getUuid(), 0));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            end(handler.player, false, true);
            TIMERS.remove(handler.player.getUuid());
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!(entity instanceof GloomlingEntity) || entity.getServer() == null) return;
            for (Map.Entry<UUID, Session> e : new ArrayList<>(ACTIVE.entrySet())) {
                if (entity.getUuid().equals(e.getValue().gloomling)) {
                    ServerPlayerEntity p = entity.getServer().getPlayerManager().getPlayer(e.getKey());
                    if (p != null) end(p, true, false);
                }
            }
        });
    }

    private static void tick(MinecraftServer server) {
        for (ServerPlayerEntity p : new ArrayList<>(server.getPlayerManager().getPlayerList())) {
            Session s = ACTIVE.get(p.getUuid());
            if (s != null) { tickSession(p, s); continue; }
            int t = TIMERS.merge(p.getUuid(), 1, Integer::sum);
            if (t >= MIN_PLAYTIME_TICKS && t % 20 == 0 && p.isAlive() && !p.isSpectator()
                    && p.getWorld().getRegistryKey() == World.OVERWORLD
                    && p.getRandom().nextInt(AVG_TRIGGER_SECONDS) == 0) {
                start(p);
            }
        }
    }

    public static boolean start(ServerPlayerEntity p) {
        if (ACTIVE.containsKey(p.getUuid()) || p.getWorld().getRegistryKey() != World.OVERWORLD) return false;
        ServerWorld w = p.getServerWorld();
        Session s = new Session(w);
        ACTIVE.put(p.getUuid(), s);

        spawnGloomling(p, s);
        for (int i = 0; i < RELICS_REQUIRED; i++) spawnRelic(p, s);

        ServerPlayNetworking.send(p, new FogPayload(true));
        w.playSound(null, p.getBlockPos(), SoundEvents.AMBIENT_CAVE.value(), SoundCategory.AMBIENT, 1.0F, 0.6F);
        p.sendMessage(Text.literal("The fog rolls in. Something is watching.").formatted(Formatting.DARK_RED, Formatting.ITALIC), false);
        p.sendMessage(Text.literal("Collect " + RELICS_REQUIRED + " Echo Relics on the surface. Do not look away.").formatted(Formatting.RED), false);
        return true;
    }

    public static boolean end(ServerPlayerEntity p, boolean won, boolean silent) {
        Session s = ACTIVE.remove(p.getUuid());
        if (s == null) return false;

        discard(s.world, s.gloomling);
        for (UUID id : s.relics) discard(s.world, id);

        PlayerInventory inv = p.getInventory();
        for (int i = 0; i < inv.size(); i++) {
            if (inv.getStack(i).isOf(ModItems.ECHO_RELIC)) inv.setStack(i, ItemStack.EMPTY);
        }

        TIMERS.put(p.getUuid(), 0);
        if (!silent) {
            ServerPlayNetworking.send(p, new FogPayload(false));
            if (won) p.sendMessage(Text.literal("The fog lifts. It lets you go... for now.").formatted(Formatting.GREEN), false);
            else p.sendMessage(Text.literal("The fog fades. It will be back.").formatted(Formatting.GRAY), false);
        }
        return true;
    }

    private static void tickSession(ServerPlayerEntity p, Session s) {
        if (!p.isAlive() || p.getServerWorld() != s.world) { end(p, false, false); return; }

        int have = p.getInventory().count(ModItems.ECHO_RELIC);
        if (have >= RELICS_REQUIRED) { end(p, true, false); return; }

        if (p.age % 20 == 0) {
            p.sendMessage(Text.literal("Echo Relics: " + have + "/" + RELICS_REQUIRED).formatted(Formatting.RED), true);
            Entity e = s.gloomling == null ? null : s.world.getEntity(s.gloomling);
            if (e instanceof GloomlingEntity g) {
                if (g.getTarget() == null) g.setTarget(p);
                if (g.squaredDistanceTo(p) > 90 * 90) {
                    BlockPos pos = surface(s.world, p.getBlockPos(), 32, 42, p.getRandom());
                    g.refreshPositionAndAngles(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, g.getYaw(), 0.0F);
                    g.getNavigation().stop();
                }
            } else if (e == null) {
                spawnGloomling(p, s);
            }
        }
    }

    private static void spawnGloomling(ServerPlayerEntity p, Session s) {
        BlockPos pos = surface(s.world, p.getBlockPos(), 32, 42, p.getRandom());
        GloomlingEntity g = ModEntities.GLOOMLING.create(s.world);
        if (g == null) return;
        g.refreshPositionAndAngles(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, p.getRandom().nextFloat() * 360.0F, 0.0F);
        g.setPersistent();
        g.setTarget(p);
        s.world.spawnEntity(g);
        s.gloomling = g.getUuid();
    }

    private static void spawnRelic(ServerPlayerEntity p, Session s) {
        BlockPos pos = surface(s.world, p.getBlockPos(), 15, 60, p.getRandom());
        ItemEntity ie = new ItemEntity(s.world, pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5,
                new ItemStack(ModItems.ECHO_RELIC));
        ie.setVelocity(Vec3d.ZERO);
        ie.setNeverDespawn();
        ie.setGlowing(true);
        ie.setInvulnerable(true);
        s.world.spawnEntity(ie);
        s.relics.add(ie.getUuid());
    }

    private static BlockPos surface(ServerWorld w, BlockPos origin, int min, int max, Random rng) {
        for (int i = 0; i < 24; i++) {
            double ang = rng.nextDouble() * Math.PI * 2;
            double dist = min + rng.nextDouble() * (max - min);
            int x = origin.getX() + (int) Math.round(Math.cos(ang) * dist);
            int z = origin.getZ() + (int) Math.round(Math.sin(ang) * dist);
            w.getChunk(x >> 4, z >> 4);
            int y = w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos pos = new BlockPos(x, y, z);
            if (w.getFluidState(pos.down()).isEmpty() && w.getWorldBorder().contains(pos)) return pos;
        }
        return origin;
    }

    private static void discard(ServerWorld w, UUID id) {
        if (id == null) return;
        Entity e = w.getEntity(id);
        if (e != null) e.discard();
    }

    private GloomEvent() {}
}
