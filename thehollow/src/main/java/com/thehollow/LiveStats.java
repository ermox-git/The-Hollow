package com.thehollow;

import com.thehollow.entity.HollowTitanEntity;
import com.thehollow.entity.MiniWatcherEntity;
import com.thehollow.entity.WatcherEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;

/** Applies new settings to monsters that already exist in the world. */
public final class LiveStats {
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
