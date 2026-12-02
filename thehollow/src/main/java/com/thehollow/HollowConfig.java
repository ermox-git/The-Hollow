package com.thehollow;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Tunable numbers, stored in config/thehollow.json (created on first launch).
 * Restart the game after editing the file. Bad values are clamped; a broken file falls back to defaults.
 */
public final class HollowConfig {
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
