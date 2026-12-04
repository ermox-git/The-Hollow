package com.thehollow;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.datafixers.util.Pair;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.world.biome.source.util.MultiNoiseUtil;
import net.minecraft.world.gen.surfacebuilder.MaterialRules;
import terrablender.api.Region;
import terrablender.api.RegionType;

// ===== HollowConfig =====
/**
 * Tunable numbers, stored in config/thehollow.json (created on first launch).
 * Restart the game after editing the file. Bad values are clamped; a broken file falls back to defaults.
 */
final class HollowConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static HollowConfig instance = new HollowConfig();

    public String _readme = "Edit the numbers, save, and restart Minecraft. Delete this file to restore defaults. Times are in seconds unless the name says Ticks (20 ticks = 1 second).";

    public WatcherCfg watcher = new WatcherCfg();
    public MiniCfg mini = new MiniCfg();
    public TitanCfg titan = new TitanCfg();
    public PowersCfg powers = new PowersCfg();
    public DreadCfg dread = new DreadCfg();

    public static class WatcherCfg {
        public double maxHealth = 80.0;
        public double speed = 0.32;
        public double attackDamage = 7.0;
        public double enragedSpeed = 0.48;
        public double enragedAttackDamage = 12.0;
        public int spawnWeight = 4;
    }

    public static class MiniCfg {
        public double maxHealth = 14.0;
        public double damageMultiplier = 0.5;
        public double speedMultiplier = 0.4;
    }

    public static class TitanCfg {
        public double maxHealth = 400.0;
        public float boulderDamage = 9.0f;
        public float slamDamage = 10.0f;
        public int throwCooldownTicks = 50;
        public int enragedThrowCooldownTicks = 30;
        public int summonCooldownTicks = 200;
        public int enragedSummonCooldownTicks = 140;
        public int maxMinions = 6;
        /** Ticks between slams. The slam also has a short wind-up so you can step away. */
        public int slamCooldownTicks = 120;
        /** After this many attacks (slam, boulder, summon) the Titan is stunned. 0 = never. */
        public int attacksBeforeStun = 5;
        /** How long the stun lasts, in ticks. The Titan takes extra damage while stunned. */
        public int stunTicks = 120;
    }

    public static class PowersCfg {
        public int reaperCooldownSeconds = 100;
        public int wallDurationSeconds = 50;
        public int wallCooldownSeconds = 10;
        public int orbRadius = 40;
        public int orbFreezeSeconds = 10;
        public int orbCooldownSeconds = 60;
    }

    public static class DreadCfg {
        public boolean heartbeat = true;
        public boolean darknessPulses = true;
        public boolean torchSnuffing = true;
        public boolean ambientScares = true;
    }

    public static HollowConfig get() {
        return instance;
    }

    public static void load() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("thehollow.json");
        HollowConfig loaded = null;
        if (Files.exists(file)) {
            try (Reader reader = Files.newBufferedReader(file)) {
                loaded = GSON.fromJson(reader, HollowConfig.class);
            } catch (Exception e) {
                TheHollow.LOGGER.warn("Could not read {}, using defaults: {}", file, e.toString());
            }
        }
        if (loaded == null || loaded.watcher == null || loaded.mini == null || loaded.titan == null
                || loaded.powers == null || loaded.dread == null) {
            loaded = new HollowConfig();
        }
        loaded.sanitize();
        instance = loaded;
        save(); // also adds any keys missing from an older file
    }

    private static void save() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("thehollow.json");
        try {
            Files.writeString(file, GSON.toJson(instance));
        } catch (IOException e) {
            TheHollow.LOGGER.warn("Could not write {}: {}", file, e.toString());
        }
    }

    /** Used by the control panel: current settings as JSON. */
    public String toJson() {
        return GSON.toJson(this);
    }

    /** Parses settings sent over the network or typed in the panel. Throws if the text is not valid JSON. */
    public static HollowConfig fromJson(String json) {
        HollowConfig parsed = GSON.fromJson(json, HollowConfig.class);
        if (parsed == null || parsed.watcher == null || parsed.mini == null || parsed.titan == null
                || parsed.powers == null || parsed.dread == null) {
            parsed = new HollowConfig();
        }
        parsed.sanitize();
        return parsed;
    }

    /** Makes new settings live and writes them to config/thehollow.json. */
    public static void apply(HollowConfig newSettings) {
        newSettings.sanitize();
        instance = newSettings;
        save();
    }

    private static double atLeast(double value, double min) {
        return Double.isNaN(value) ? min : Math.max(min, value);
    }

    private static int atLeast(int value, int min) {
        return Math.max(min, value);
    }

    private void sanitize() {
        watcher.maxHealth = atLeast(watcher.maxHealth, 1.0);
        watcher.speed = atLeast(watcher.speed, 0.01);
        watcher.attackDamage = atLeast(watcher.attackDamage, 0.0);
        watcher.enragedSpeed = atLeast(watcher.enragedSpeed, 0.01);
        watcher.enragedAttackDamage = atLeast(watcher.enragedAttackDamage, 0.0);
        watcher.spawnWeight = atLeast(watcher.spawnWeight, 0);

        mini.maxHealth = atLeast(mini.maxHealth, 1.0);
        mini.damageMultiplier = atLeast(mini.damageMultiplier, 0.0);
        mini.speedMultiplier = atLeast(mini.speedMultiplier, 0.05);

        titan.maxHealth = atLeast(titan.maxHealth, 1.0);
        titan.boulderDamage = (float) atLeast(titan.boulderDamage, 0.0);
        titan.slamDamage = (float) atLeast(titan.slamDamage, 0.0);
        titan.throwCooldownTicks = atLeast(titan.throwCooldownTicks, 5);
        titan.enragedThrowCooldownTicks = atLeast(titan.enragedThrowCooldownTicks, 5);
        titan.summonCooldownTicks = atLeast(titan.summonCooldownTicks, 20);
        titan.enragedSummonCooldownTicks = atLeast(titan.enragedSummonCooldownTicks, 20);
        titan.maxMinions = atLeast(titan.maxMinions, 0);
        titan.slamCooldownTicks = atLeast(titan.slamCooldownTicks, 20);
        titan.attacksBeforeStun = atLeast(titan.attacksBeforeStun, 0);
        titan.stunTicks = atLeast(titan.stunTicks, 20);

        powers.reaperCooldownSeconds = atLeast(powers.reaperCooldownSeconds, 0);
        powers.wallDurationSeconds = atLeast(powers.wallDurationSeconds, 1);
        powers.wallCooldownSeconds = atLeast(powers.wallCooldownSeconds, 0);
        powers.orbRadius = Math.min(128, atLeast(powers.orbRadius, 1));
        powers.orbFreezeSeconds = atLeast(powers.orbFreezeSeconds, 1);
        powers.orbCooldownSeconds = atLeast(powers.orbCooldownSeconds, 0);
    }
}

// ===== LiveStats =====
/** Applies new settings to monsters that already exist in the world. */
final class LiveStats {
    private LiveStats() {}

    public static void setBase(LivingEntity entity, RegistryEntry<EntityAttribute> attribute, double value) {
        EntityAttributeInstance instance = entity.getAttributeInstance(attribute);
        if (instance != null) {
            instance.setBaseValue(value);
        }
    }

    /** Changes max health but keeps the same fraction of health the entity had. */
    public static void setMaxHealth(LivingEntity entity, double max) {
        float old = entity.getMaxHealth();
        float fraction = old > 0.0f ? entity.getHealth() / old : 1.0f;
        setBase(entity, EntityAttributes.GENERIC_MAX_HEALTH, max);
        entity.setHealth(Math.max(1.0f, fraction * entity.getMaxHealth()));
    }

    public static void refreshAll(MinecraftServer server) {
        for (ServerWorld world : server.getWorlds()) {
            for (Entity entity : world.iterateEntities()) {
                if (entity instanceof WatcherEntity watcher) {
                    watcher.refreshStats();
                } else if (entity instanceof MiniWatcherEntity mini) {
                    mini.refreshStats();
                } else if (entity instanceof HollowTitanEntity titan) {
                    titan.refreshStats();
                }
            }
        }
    }
}

// ===== Powers =====
/**
 * Hollow Relic logic. Choosing a power on the relic shatters it and gives you the matching item.
 * The wall and orb effects themselves live here and are triggered by their items.
 */
final class Powers {
    public static final int REAPER = 0;
    public static final int WALL = 1;
    public static final int ORB = 2;

    // Values come from config/thehollow.json (see HollowConfig).
    public static int wallDurationTicks() { return HollowConfig.get().powers.wallDurationSeconds * 20; }
    public static int wallCooldownTicks() { return HollowConfig.get().powers.wallCooldownSeconds * 20; }
    public static int orbRadius() { return HollowConfig.get().powers.orbRadius; }
    public static int orbFreezeTicks() { return HollowConfig.get().powers.orbFreezeSeconds * 20; }
    public static int orbCooldownTicks() { return HollowConfig.get().powers.orbCooldownSeconds * 20; }

    private record Frozen(RegistryKey<World> dim, UUID id, int expire) {}

    private static final List<Frozen> FROZEN = new ArrayList<>();

    private Powers() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(Powers::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(Powers::shutdown);
    }

    // ------------------------------------------------------------------ relic choice

    public static void activate(ServerPlayerEntity player, int power) {
        ItemStack relic = player.getMainHandStack().isOf(ModItems.HOLLOW_RELIC)
                ? player.getMainHandStack()
                : player.getOffHandStack();
        if (!relic.isOf(ModItems.HOLLOW_RELIC) || power < 0 || power > 2) return;

        Item reward = switch (power) {
            case REAPER -> ModItems.REAPERS_EDGE;
            case WALL -> ModItems.WALL_RUNE;
            default -> ModItems.STILLNESS_ORB;
        };

        relic.decrement(1);
        player.giveItemStack(new ItemStack(reward));

        ServerWorld world = (ServerWorld) player.getWorld();
        world.playSound(null, player.getBlockPos(), SoundEvents.ENTITY_ITEM_BREAK, SoundCategory.PLAYERS, 1.0f, 0.5f);
        world.spawnParticles(ParticleTypes.SOUL, player.getX(), player.getY() + 1.2, player.getZ(), 30, 0.4, 0.5, 0.4, 0.05);
        player.sendMessage(Text.literal("The relic shatters. Its power takes form."), true);
    }

    // ------------------------------------------------------------------ empowered items

    /** A power item crafted with two extra relics carries {tier:2}: shorter cooldown, stronger effect. */
    public static boolean isEmpowered(ItemStack stack) {
        net.minecraft.component.type.NbtComponent data = stack.get(net.minecraft.component.DataComponentTypes.CUSTOM_DATA);
        return data != null && data.copyNbt().getInt("tier") >= 2;
    }

    public static void addEmpoweredTooltip(List<Text> tooltip, ItemStack stack) {
        if (isEmpowered(stack)) {
            tooltip.add(Text.literal("Empowered: half the cooldown, stronger effect")
                    .formatted(net.minecraft.util.Formatting.AQUA));
        }
    }

    // ------------------------------------------------------------------ item effects

    /** Returns false if there was no room for the wall (so the item is not put on cooldown). */
    public static boolean useWall(ServerPlayerEntity player) {
        return useWall(player, false);
    }

    public static boolean useWall(ServerPlayerEntity player, boolean empowered) {
        int wallTicks = empowered ? wallDurationTicks() * 3 / 2 : wallDurationTicks();
        MinecraftServer server = player.getServer();
        if (server == null) return false;
        ServerWorld world = (ServerWorld) player.getWorld();

        Direction facing = player.getHorizontalFacing();
        Direction side = facing.rotateYClockwise();
        BlockPos center = player.getBlockPos().offset(facing, 3);
        BlockState wallState = ModBlocks.HOLLOW_BARRIER.getDefaultState();
        List<BlockPos> placed = new ArrayList<>();
        for (int sideStep = -3; sideStep <= 3; sideStep++) {
            for (int height = 0; height < 4; height++) {
                BlockPos pos = center.offset(side, sideStep).up(height);
                BlockState current = world.getBlockState(pos);
                if (current.isAir() || current.isReplaceable()) {
                    world.setBlockState(pos, wallState);
                    world.scheduleBlockTick(pos, ModBlocks.HOLLOW_BARRIER, wallTicks);
                    world.spawnParticles(ParticleTypes.FLAME, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                            4, 0.3, 0.3, 0.3, 0.02);
                    placed.add(pos);
                }
            }
        }
        if (placed.isEmpty()) {
            player.sendMessage(Text.literal("No room for a wall here."), true);
            return false;
        }
        world.spawnParticles(ParticleTypes.EXPLOSION, center.getX() + 0.5, center.getY() + 1.5, center.getZ() + 0.5, 1, 0.0, 0.0, 0.0, 0.0);
        world.playSound(null, center, SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.PLAYERS, 1.0f, 0.6f);
        return true;
    }

    public static void useOrb(ServerPlayerEntity caster) {
        useOrb(caster, false);
    }

    public static void useOrb(ServerPlayerEntity caster, boolean empowered) {
        int orbR = empowered ? Math.min(128, orbRadius() * 3 / 2) : orbRadius();
        int freezeT = empowered ? orbFreezeTicks() * 3 / 2 : orbFreezeTicks();
        MinecraftServer server = caster.getServer();
        if (server == null) return;
        ServerWorld world = (ServerWorld) caster.getWorld();
        int now = server.getTicks();

        Box area = new Box(caster.getBlockPos()).expand(orbR);
        double maxSq = (double) orbR * orbR;
        List<LivingEntity> targets = world.getEntitiesByClass(LivingEntity.class, area,
                e -> e != caster && e.isAlive() && e.squaredDistanceTo(caster) <= maxSq);
        for (LivingEntity target : targets) {
            if (target instanceof MobEntity mob) {
                if (!mob.isAiDisabled()) {
                    mob.setAiDisabled(true);
                    FROZEN.add(new Frozen(world.getRegistryKey(), mob.getUuid(), now + freezeT));
                }
                mob.getNavigation().stop();
            } else {
                target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, freezeT, 9, false, true));
            }
            world.spawnParticles(ParticleTypes.SNOWFLAKE, target.getX(), target.getY() + target.getHeight() / 2.0,
                    target.getZ(), 12, 0.3, 0.5, 0.3, 0.02);
        }
        world.spawnParticles(ParticleTypes.SNOWFLAKE, caster.getX(), caster.getY() + 1.0, caster.getZ(),
                200, 6.0, 2.0, 6.0, 0.1);
        for (int radius = 3; radius <= 15; radius += 4) {
            for (int i = 0; i < 24; i++) {
                double angle = i * Math.PI / 12.0;
                world.spawnParticles(ParticleTypes.END_ROD, caster.getX() + Math.cos(angle) * radius, caster.getY() + 0.3,
                        caster.getZ() + Math.sin(angle) * radius, 1, 0.0, 0.05, 0.0, 0.01);
            }
        }
        world.playSound(null, caster.getBlockPos(), SoundEvents.ENTITY_PLAYER_HURT_FREEZE, SoundCategory.PLAYERS, 1.5f, 0.5f);
        caster.sendMessage(Text.literal("Everything within " + orbR + " blocks goes still."), true);
    }

    // ------------------------------------------------------------------ timers

    private static void tick(MinecraftServer server) {
        int now = server.getTicks();

        Iterator<Frozen> frozen = FROZEN.iterator();
        while (frozen.hasNext()) {
            Frozen f = frozen.next();
            if (now % 10 == 0) {
                ServerWorld frozenWorld = server.getWorld(f.dim());
                if (frozenWorld != null) {
                    Entity frozenEntity = frozenWorld.getEntity(f.id());
                    if (frozenEntity != null) {
                        frozenWorld.spawnParticles(ParticleTypes.SNOWFLAKE, frozenEntity.getX(),
                                frozenEntity.getY() + frozenEntity.getHeight() / 2.0, frozenEntity.getZ(),
                                4, 0.3, 0.5, 0.3, 0.01);
                    }
                }
            }
            if (now >= f.expire()) {
                unfreeze(server, f);
                frozen.remove();
            }
        }
    }

    private static void unfreeze(MinecraftServer server, Frozen f) {
        ServerWorld world = server.getWorld(f.dim());
        if (world == null) return;
        Entity entity = world.getEntity(f.id());
        if (entity instanceof MobEntity mob) {
            mob.setAiDisabled(false);
        }
    }

    /** Clean up so nothing stays frozen when the world closes (walls expire on their own scheduled tick). */
    private static void shutdown(MinecraftServer server) {
        for (Frozen f : FROZEN) unfreeze(server, f);
        FROZEN.clear();
    }
}

// ===== PowerNetworking =====
final class PowerNetworking {
    private PowerNetworking() {}

    /** Client -> server: "I picked power N on my relic". The server re-checks everything. */
    public record SelectPowerPayload(int power) implements CustomPayload {
        public static final CustomPayload.Id<SelectPowerPayload> ID =
                new CustomPayload.Id<>(Identifier.of(TheHollow.MOD_ID, "select_power"));
        public static final PacketCodec<RegistryByteBuf, SelectPowerPayload> CODEC =
                PacketCodec.tuple(PacketCodecs.INTEGER, SelectPowerPayload::power, SelectPowerPayload::new);

        @Override
        public CustomPayload.Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(SelectPowerPayload.ID, SelectPowerPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SelectPowerPayload.ID,
                (payload, context) -> Powers.activate(context.player(), payload.power()));
    }
}

// ===== ConfigNetworking =====
/** Control panel traffic: the server opens the panel with the current settings, the client sends edits back. */
final class ConfigNetworking {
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

// ===== Altar =====
/** Right-click a Hollow Altar while holding a Hollow Relic to sacrifice it and wake the Titan. */
final class Altar {
    private Altar() {}

    public static void register() {
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            BlockPos pos = hit.getBlockPos();
            if (!world.getBlockState(pos).isOf(ModBlocks.HOLLOW_ALTAR)) return ActionResult.PASS;
            ItemStack held = player.getStackInHand(hand);
            if (!held.isOf(ModItems.HOLLOW_RELIC)) return ActionResult.PASS;
            if (world.isClient) return ActionResult.SUCCESS;
            summon((ServerWorld) world, pos, player, held);
            return ActionResult.SUCCESS;
        });
    }

    private static void summon(ServerWorld world, BlockPos altar, PlayerEntity player, ItemStack relic) {
        List<HollowTitanEntity> existing = world.getEntitiesByClass(HollowTitanEntity.class,
                new Box(altar).expand(64.0), HollowTitanEntity::isAlive);
        if (!existing.isEmpty()) {
            player.sendMessage(Text.literal("A Titan already stands."), true);
            return;
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = 1; dy <= 5; dy++) {
                    BlockPos check = altar.add(dx, dy, dz);
                    var state = world.getBlockState(check);
                    if (!(state.isAir() || state.isReplaceable())) {
                        player.sendMessage(Text.literal("Not enough room above the altar."), true);
                        return;
                    }
                }
            }
        }

        HollowTitanEntity titan = ModEntities.HOLLOW_TITAN.create(world);
        if (titan == null) return;

        relic.decrement(1);
        titan.refreshPositionAndAngles(altar.getX() + 0.5, altar.getY() + 1.0, altar.getZ() + 0.5,
                player.getYaw() + 180.0f, 0.0f);
        world.spawnEntity(titan);

        world.playSound(null, altar, SoundEvents.ENTITY_WARDEN_EMERGE, SoundCategory.HOSTILE, 3.0f, 0.6f);
        world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, altar.getX() + 0.5, altar.getY() + 1.2, altar.getZ() + 0.5,
                60, 1.0, 0.6, 1.0, 0.05);
        for (int i = 0; i < 32; i++) {
            double angle = i * Math.PI / 16.0;
            world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, altar.getX() + 0.5 + Math.cos(angle) * 3.0, altar.getY() + 1.1,
                    altar.getZ() + 0.5 + Math.sin(angle) * 3.0, 2, 0.05, 0.4, 0.05, 0.02);
        }
        player.sendMessage(Text.literal("The relic crumbles. Something answers from below."), true);
    }
}

// ===== DreadEvents =====
/**
 * Atmosphere. Ambient scares when you are in the dark, plus proximity dread:
 * a heartbeat that speeds up as a Watcher gets closer, darkness pulses, and whispers behind you.
 * Wearing the Hollow Mask makes all of it stronger.
 */
final class DreadEvents {
    private static final Map<UUID, Long> NEXT_BEAT = new HashMap<>();
    /** Ticks each player has spent in the Hollowwood. The longer they stay, the worse it gets. */
    private static final Map<UUID, Integer> EXPOSURE = new HashMap<>();

    private DreadEvents() {}

    public static void register() {
        ServerTickEvents.END_WORLD_TICK.register(DreadEvents::tick);
    }

    private static boolean masked(ServerPlayerEntity player) {
        return player.getEquippedStack(EquipmentSlot.HEAD).isOf(ModItems.HOLLOW_MASK);
    }

    private static void tick(ServerWorld world) {
        long time = world.getTime();
        if (time % 4 == 0) proximity(world, time);
        if (time % 8 == 0) maskAura(world);
        if (time % 160 == 0) hollowwood(world);
        if (time % 100 == 0 && HollowConfig.get().dread.ambientScares) ambient(world);
    }

    /** Whoever wears the mask trails faint soul wisps. */
    private static void maskAura(ServerWorld world) {
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (player.isSpectator() || !masked(player)) continue;
            world.spawnParticles(ParticleTypes.SOUL, player.getX(), player.getEyeY(), player.getZ(), 2, 0.25, 0.3, 0.25, 0.01);
        }
    }

    /** Hollow relics, sigils and power items the player is carrying (counted up to 3). */
    private static int carried(ServerPlayerEntity player) {
        int count = player.getInventory().count(ModItems.HOLLOW_RELIC)
                + player.getInventory().count(ModItems.HOLLOW_SIGIL)
                + player.getInventory().count(ModItems.REAPERS_EDGE)
                + player.getInventory().count(ModItems.WALL_RUNE)
                + player.getInventory().count(ModItems.STILLNESS_ORB);
        return Math.min(3, count);
    }

    // ------------------------------------------------------------------ the Hollowwood

    /**
     * Inside the Hollowwood the dread builds the longer you stay (every 90 seconds a new level, up to 3):
     * whispers, then darkness pulses, then a heartbeat. Carrying hollow items makes it build faster.
     */
    private static void hollowwood(ServerWorld world) {
        for (ServerPlayerEntity player : world.getPlayers()) {
            UUID id = player.getUuid();
            int exposure = EXPOSURE.getOrDefault(id, 0);
            boolean inside = !player.isSpectator()
                    && world.getBiome(player.getBlockPos()).matchesKey(HollowRegion.HOLLOW_FOREST);
            if (inside) {
                exposure = Math.min(7200, exposure + 160 + 40 * carried(player));
            } else {
                exposure = Math.max(0, exposure - 320);
            }
            if (exposure == 0) EXPOSURE.remove(id); else EXPOSURE.put(id, exposure);
            if (!inside) continue;

            int level = Math.min(3, exposure / 1800);
            if (HollowConfig.get().dread.ambientScares && world.random.nextInt(Math.max(1, 4 - level)) == 0) {
                Vec3d behind = player.getRotationVec(1.0f).multiply(-1.0);
                world.playSound(null, player.getX() + behind.x * 4.0, player.getY(), player.getZ() + behind.z * 4.0,
                        ModSounds.DREAD_WHISPER, SoundCategory.AMBIENT, 0.4f + 0.2f * level, 0.6f);
            }
            if (HollowConfig.get().dread.darknessPulses && level >= 1 && world.random.nextInt(5 - level) == 0) {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, 60 + 20 * level, 0, false, false));
            }
            if (HollowConfig.get().dread.heartbeat && level >= 3) {
                world.playSound(null, player.getX(), player.getY(), player.getZ(),
                        ModSounds.DREAD_HEARTBEAT, SoundCategory.AMBIENT, 0.6f, 0.8f);
            }
        }
    }

    // ------------------------------------------------------------------ proximity dread

    private static void proximity(ServerWorld world, long time) {
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (player.isSpectator()) continue;
            List<HostileEntity> near = world.getEntitiesByClass(HostileEntity.class,
                    player.getBoundingBox().expand(32.0),
                    e -> e.isAlive() && (e instanceof WatcherEntity || e instanceof HollowTitanEntity));
            if (near.isEmpty()) continue;

            double best = 32.0;
            for (HostileEntity e : near) {
                best = Math.min(best, e.distanceTo(player));
            }
            double closeness = 1.0 - best / 32.0;
            boolean isMasked = masked(player);

            long next = NEXT_BEAT.getOrDefault(player.getUuid(), 0L);
            if (HollowConfig.get().dread.heartbeat && time >= next) {
                float volume = (float) (0.6 + closeness * 0.9 + (isMasked ? 0.3 : 0.0) + 0.1 * carried(player));
                float pitch = (float) (0.8 + closeness * 0.5);
                world.playSound(null, player.getX(), player.getY(), player.getZ(),
                        ModSounds.DREAD_HEARTBEAT, SoundCategory.AMBIENT, volume, pitch);
                NEXT_BEAT.put(player.getUuid(), time + (long) Math.max(10.0, Math.min(52.0, 10.0 + best * 1.3)));
            }

            if (HollowConfig.get().dread.darknessPulses && best < 14.0 && time % 80 == 0) {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, 80, 0, false, false));
            }
            if (best < 10.0 && world.random.nextInt(isMasked ? 30 : 60) == 0) {
                Vec3d behind = player.getRotationVec(1.0f).multiply(-1.0);
                world.playSound(null, player.getX() + behind.x * 3.0, player.getY(), player.getZ() + behind.z * 3.0,
                        ModSounds.DREAD_WHISPER, SoundCategory.AMBIENT, 1.0f, 0.7f);
            }
        }
    }

    // ------------------------------------------------------------------ ambient scares

    private static void ambient(ServerWorld world) {
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (player.isSpectator()) continue;
            BlockPos pos = player.getBlockPos();
            if (world.getLightLevel(pos) > 7) continue;
            if (world.random.nextInt(masked(player) ? 3 : 8) != 0) continue;

            Vec3d behind = player.getRotationVec(1.0f).multiply(-1.0);
            double x = player.getX() + behind.x * 5.0;
            double y = player.getY();
            double z = player.getZ() + behind.z * 5.0;

            SoundEvent sound;
            float pitch = 0.8f;
            switch (world.random.nextInt(3)) {
                case 0 -> sound = SoundEvents.BLOCK_STONE_STEP;
                case 1 -> {
                    sound = SoundEvents.ENTITY_ZOMBIE_ATTACK_WOODEN_DOOR;
                    x = player.getX() + (world.random.nextDouble() - 0.5) * 16.0;
                    z = player.getZ() + (world.random.nextDouble() - 0.5) * 16.0;
                }
                default -> {
                    sound = SoundEvents.ENTITY_ENDERMAN_STARE;
                    pitch = 0.5f;
                }
            }
            world.playSound(null, x, y, z, sound, SoundCategory.AMBIENT, 1.0f, pitch);
        }
    }
}

// ===== HollowCommands =====
/** All /thehollow subcommands in one place. */
final class HollowCommands {
    private HollowCommands() {}

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(CommandManager.literal("thehollow")
                        .then(CommandManager.literal("panel")
                                .requires(source -> source.hasPermissionLevel(2))
                                .executes(ConfigNetworking::openPanel))));
    }
}

// ===== HollowRegion =====
/**
 * A slice of the overworld where ordinary forests are replaced by the Hollowwood:
 * soul sand ground with bare soul sand trees. The Hollow Shrine only generates inside it.
 */
class HollowRegion extends Region {
    public static final RegistryKey<Biome> HOLLOW_FOREST =
            RegistryKey.of(RegistryKeys.BIOME, Identifier.of(TheHollow.MOD_ID, "hollow_forest"));

    public HollowRegion(Identifier name, int weight) {
        super(name, RegionType.OVERWORLD, weight);
    }

    @Override
    public void addBiomes(Registry<Biome> registry, Consumer<Pair<MultiNoiseUtil.NoiseHypercube, RegistryKey<Biome>>> mapper) {
        this.addModifiedVanillaOverworldBiomes(mapper, builder -> {
            builder.replaceBiome(BiomeKeys.FOREST, HOLLOW_FOREST);
            builder.replaceBiome(BiomeKeys.DARK_FOREST, HOLLOW_FOREST);
            builder.replaceBiome(BiomeKeys.BIRCH_FOREST, HOLLOW_FOREST);
        });
    }
}

// ===== HollowSurfaceRules =====
/** Soul sand on top, soul soil just below, only inside the Hollowwood. */
final class HollowSurfaceRules {
    private static final MaterialRules.MaterialRule SOUL_SAND = MaterialRules.block(Blocks.SOUL_SAND.getDefaultState());
    private static final MaterialRules.MaterialRule SOUL_SOIL = MaterialRules.block(Blocks.SOUL_SOIL.getDefaultState());

    private HollowSurfaceRules() {}

    public static MaterialRules.MaterialRule make() {
        MaterialRules.MaterialRule ground = MaterialRules.sequence(
                // top layer: soul sand, unless it would sit under water
                MaterialRules.condition(MaterialRules.STONE_DEPTH_FLOOR,
                        MaterialRules.condition(MaterialRules.water(-1, 0), SOUL_SAND)),
                // the layers below it (and lake bottoms): soul soil
                MaterialRules.condition(MaterialRules.STONE_DEPTH_FLOOR_WITH_SURFACE_DEPTH, SOUL_SOIL));
        return MaterialRules.condition(MaterialRules.biome(HollowRegion.HOLLOW_FOREST),
                MaterialRules.condition(MaterialRules.surface(), ground));
    }
}
