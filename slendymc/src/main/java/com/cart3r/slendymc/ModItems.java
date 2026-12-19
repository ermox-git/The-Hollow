package com.cart3r.slendymc;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;

public final class ModItems {
    public static final Item ECHO_RELIC = register("echo_relic",
            new RelicItem(new Item.Settings().maxCount(16).rarity(Rarity.EPIC)));

    public static final Item GLOOMLING_SPAWN_EGG = register("gloomling_spawn_egg",
            new SpawnEggItem(ModEntities.GLOOMLING, 0x2F4A4F, 0xFF5A3C, new Item.Settings()));

    public static class RelicItem extends Item {
        public RelicItem(Settings settings) { super(settings); }
        @Override public boolean hasGlint(ItemStack stack) { return true; }
    }

    private static Item register(String name, Item item) {
        return Registry.register(Registries.ITEM, Identifier.of(SlendyMC.MOD_ID, name), item);
    }

    public static void register() {
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.SPAWN_EGGS).register(e -> e.add(GLOOMLING_SPAWN_EGG));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(e -> e.add(ECHO_RELIC));
    }

    private ModItems() {}
}
