package com.thehollow;

import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.MapColor;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.SpawnLocationTypes;
import net.minecraft.entity.SpawnRestriction;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.ArmorMaterial;
import net.minecraft.item.AxeItem;
import net.minecraft.item.BlockItem;
import net.minecraft.item.HoeItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.item.PickaxeItem;
import net.minecraft.item.ShovelItem;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.item.SwordItem;
import net.minecraft.item.ToolMaterial;
import net.minecraft.item.ToolMaterials;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.recipe.Ingredient;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockView;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import net.minecraft.recipe.SpecialCraftingRecipe;
import net.minecraft.recipe.SpecialRecipeSerializer;
import net.minecraft.recipe.RecipeSerializer;
import net.minecraft.recipe.book.CraftingRecipeCategory;
import net.minecraft.recipe.input.CraftingRecipeInput;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtElement;
import java.util.ArrayList;

// ===== ModItems =====
final class ModItems {
    public static final Item HOLLOW_SIGIL = add("hollow_sigil",
            new Item(new Item.Settings().maxCount(1).rarity(Rarity.EPIC).fireproof()));

    public static final Item VEILCUTTER = add("veilcutter",
            new SwordItem(ToolMaterials.NETHERITE, new Item.Settings()
                    .rarity(Rarity.EPIC)
                    .fireproof()
                    .attributeModifiers(SwordItem.createAttributeModifiers(ToolMaterials.NETHERITE, 4, -2.2f))));

    public static final Item WARD_LANTERN = add("ward_lantern",
            new Item(new Item.Settings().maxCount(1).rarity(Rarity.UNCOMMON)));

    // One spawn egg per kind of Watcher. The variant is stored in the egg's entity data.
    public static final Item WATCHER_SPAWN_EGG = add("watcher_spawn_egg",
            watcherEgg(WatcherEntity.VARIANT_NORMAL, 0xE8E4D8, 0x1A0000));

    public static final Item STALKER_WATCHER_SPAWN_EGG = add("stalker_watcher_spawn_egg",
            watcherEgg(WatcherEntity.VARIANT_STALKER, 0xA9C9E8, 0x1B2A44));

    public static final Item BRUTE_WATCHER_SPAWN_EGG = add("brute_watcher_spawn_egg",
            watcherEgg(WatcherEntity.VARIANT_BRUTE, 0x3A3A40, 0xC05A28));

    public static final Item LOST_SOUL_SPAWN_EGG = add("lost_soul_spawn_egg",
            new SpawnEggItem(ModEntities.MINI_WATCHER, 0xBFC4C8, 0x4A4F5C, new Item.Settings()));

    public static final Item HOLLOW_RELIC = add("hollow_relic",
            new RelicItem(new Item.Settings().maxCount(1).rarity(Rarity.EPIC).fireproof()));

    public static final Item REAPERS_EDGE = add("reapers_edge",
            new ReaperBladeItem(new Item.Settings()
                    .rarity(Rarity.EPIC)
                    .fireproof()
                    .attributeModifiers(SwordItem.createAttributeModifiers(ToolMaterials.NETHERITE, 4, -2.2f))));

    public static final Item WALL_RUNE = add("wall_rune",
            new WallRuneItem(new Item.Settings().maxCount(1).rarity(Rarity.EPIC).fireproof()));

    public static final Item STILLNESS_ORB = add("stillness_orb",
            new StillnessOrbItem(new Item.Settings().maxCount(1).rarity(Rarity.EPIC).fireproof()));

    public static final Item HOLLOW_MASK = add("hollow_mask",
            new ArmorItem(ModArmorMaterials.HOLLOW_MASK, ArmorItem.Type.HELMET,
                    new Item.Settings().maxCount(1).rarity(Rarity.EPIC).fireproof()));

    public static final Item HOLLOW_ALTAR = add("hollow_altar",
            new BlockItem(ModBlocks.HOLLOW_ALTAR, new Item.Settings().rarity(Rarity.EPIC)));

    // ---- Hollowsteel: better than netherite, and the ingots only drop from the Hollow Titan
    public static final Item HOLLOWSTEEL_INGOT = add("hollowsteel_ingot",
            new Item(new Item.Settings().rarity(Rarity.EPIC).fireproof()));

    public static final Item HOLLOWSTEEL_SWORD = add("hollowsteel_sword",
            new SwordItem(ModToolMaterials.HOLLOWSTEEL, new Item.Settings().rarity(Rarity.EPIC).fireproof()
                    .attributeModifiers(SwordItem.createAttributeModifiers(ModToolMaterials.HOLLOWSTEEL, 3, -2.4f))));

    public static final Item HOLLOWSTEEL_PICKAXE = add("hollowsteel_pickaxe",
            new PickaxeItem(ModToolMaterials.HOLLOWSTEEL, new Item.Settings().rarity(Rarity.EPIC).fireproof()
                    .attributeModifiers(PickaxeItem.createAttributeModifiers(ModToolMaterials.HOLLOWSTEEL, 1.0f, -2.8f))));

    public static final Item HOLLOWSTEEL_AXE = add("hollowsteel_axe",
            new AxeItem(ModToolMaterials.HOLLOWSTEEL, new Item.Settings().rarity(Rarity.EPIC).fireproof()
                    .attributeModifiers(AxeItem.createAttributeModifiers(ModToolMaterials.HOLLOWSTEEL, 5.0f, -3.0f))));

    public static final Item HOLLOWSTEEL_SHOVEL = add("hollowsteel_shovel",
            new ShovelItem(ModToolMaterials.HOLLOWSTEEL, new Item.Settings().rarity(Rarity.EPIC).fireproof()
                    .attributeModifiers(ShovelItem.createAttributeModifiers(ModToolMaterials.HOLLOWSTEEL, 1.5f, -3.0f))));

    public static final Item HOLLOWSTEEL_HOE = add("hollowsteel_hoe",
            new HoeItem(ModToolMaterials.HOLLOWSTEEL, new Item.Settings().rarity(Rarity.EPIC).fireproof()
                    .attributeModifiers(HoeItem.createAttributeModifiers(ModToolMaterials.HOLLOWSTEEL, -5.0f, 0.0f))));

    public static final Item HOLLOWSTEEL_HELMET = add("hollowsteel_helmet",
            new ArmorItem(ModArmorMaterials.HOLLOWSTEEL, ArmorItem.Type.HELMET,
                    new Item.Settings().maxDamage(ArmorItem.Type.HELMET.getMaxDamage(46)).rarity(Rarity.EPIC).fireproof()));

    public static final Item HOLLOWSTEEL_CHESTPLATE = add("hollowsteel_chestplate",
            new ArmorItem(ModArmorMaterials.HOLLOWSTEEL, ArmorItem.Type.CHESTPLATE,
                    new Item.Settings().maxDamage(ArmorItem.Type.CHESTPLATE.getMaxDamage(46)).rarity(Rarity.EPIC).fireproof()));

    public static final Item HOLLOWSTEEL_LEGGINGS = add("hollowsteel_leggings",
            new ArmorItem(ModArmorMaterials.HOLLOWSTEEL, ArmorItem.Type.LEGGINGS,
                    new Item.Settings().maxDamage(ArmorItem.Type.LEGGINGS.getMaxDamage(46)).rarity(Rarity.EPIC).fireproof()));

    public static final Item HOLLOWSTEEL_BOOTS = add("hollowsteel_boots",
            new ArmorItem(ModArmorMaterials.HOLLOWSTEEL, ArmorItem.Type.BOOTS,
                    new Item.Settings().maxDamage(ArmorItem.Type.BOOTS.getMaxDamage(46)).rarity(Rarity.EPIC).fireproof()));

    // ---- lore
    public static final Item HOLLOW_PAGE = add("hollow_page",
            new LorePageItem(new Item.Settings().maxCount(1).rarity(Rarity.UNCOMMON)));

    private ModItems() {}

    private static Item watcherEgg(int variant, int primary, int secondary) {
        NbtCompound data = new NbtCompound();
        data.putString("id", "thehollow:watcher");
        data.putInt("WatcherVariant", variant);
        return new SpawnEggItem(ModEntities.WATCHER, primary, secondary,
                new Item.Settings().component(DataComponentTypes.ENTITY_DATA, NbtComponent.of(data)));
    }

    private static Item add(String id, Item item) {
        return Registry.register(Registries.ITEM, Identifier.of(TheHollow.MOD_ID, id), item);
    }

    public static void register() {
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.INGREDIENTS).register(e -> {
            e.add(HOLLOW_SIGIL);
            e.add(HOLLOW_RELIC);
            e.add(HOLLOWSTEEL_INGOT);
            e.add(HOLLOW_PAGE);
        });
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT).register(e -> {
            e.add(VEILCUTTER);
            e.add(REAPERS_EDGE);
            e.add(HOLLOW_MASK);
            e.add(HOLLOWSTEEL_SWORD);
            e.add(HOLLOWSTEEL_AXE);
            e.add(HOLLOWSTEEL_HELMET);
            e.add(HOLLOWSTEEL_CHESTPLATE);
            e.add(HOLLOWSTEEL_LEGGINGS);
            e.add(HOLLOWSTEEL_BOOTS);
        });
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.FUNCTIONAL).register(e -> e.add(HOLLOW_ALTAR));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(e -> {
            e.add(WARD_LANTERN);
            e.add(WALL_RUNE);
            e.add(STILLNESS_ORB);
            e.add(HOLLOWSTEEL_PICKAXE);
            e.add(HOLLOWSTEEL_AXE);
            e.add(HOLLOWSTEEL_SHOVEL);
            e.add(HOLLOWSTEEL_HOE);
        });
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.SPAWN_EGGS).register(e -> {
            e.add(WATCHER_SPAWN_EGG);
            e.add(STALKER_WATCHER_SPAWN_EGG);
            e.add(BRUTE_WATCHER_SPAWN_EGG);
            e.add(LOST_SOUL_SPAWN_EGG);
        });
    }
}

// ===== ModBlocks =====
final class ModBlocks {
    public static final Block HOLLOW_ALTAR = Registry.register(
            Registries.BLOCK,
            Identifier.of(TheHollow.MOD_ID, "hollow_altar"),
            new Block(AbstractBlock.Settings.create()
                    .strength(5.0f, 1200.0f)
                    .requiresTool()
                    .sounds(BlockSoundGroup.DEEPSLATE)
                    .luminance(state -> 5)));

    /** Placed by the Wall Rune. Not obtainable as an item. */
    public static final Block HOLLOW_BARRIER = Registry.register(
            Registries.BLOCK,
            Identifier.of(TheHollow.MOD_ID, "hollow_barrier"),
            new HollowBarrierBlock(AbstractBlock.Settings.create()
                    .mapColor(MapColor.CLEAR)
                    .strength(-1.0f, 3600000.0f)
                    .dropsNothing()
                    .nonOpaque()
                    .noBlockBreakParticles()));

    private ModBlocks() {}

    /** Touching this class registers the blocks. */
    public static void register() {}
}

// ===== ModEntities =====
final class ModEntities {
    public static final EntityType<WatcherEntity> WATCHER = Registry.register(
            Registries.ENTITY_TYPE,
            Identifier.of(TheHollow.MOD_ID, "watcher"),
            EntityType.Builder.create(WatcherEntity::new, SpawnGroup.MONSTER)
                    .dimensions(0.6f, 2.9f)
                    .maxTrackingRange(10)
                    .build("watcher"));

    public static final EntityType<MiniWatcherEntity> MINI_WATCHER = Registry.register(
            Registries.ENTITY_TYPE,
            Identifier.of(TheHollow.MOD_ID, "mini_watcher"),
            EntityType.Builder.create(MiniWatcherEntity::new, SpawnGroup.MONSTER)
                    .dimensions(0.35f, 1.45f)
                    .maxTrackingRange(8)
                    .build("mini_watcher"));

    public static final EntityType<HollowTitanEntity> HOLLOW_TITAN = Registry.register(
            Registries.ENTITY_TYPE,
            Identifier.of(TheHollow.MOD_ID, "hollow_titan"),
            EntityType.Builder.create(HollowTitanEntity::new, SpawnGroup.MONSTER)
                    .dimensions(4.8f, 4.6f)
                    .maxTrackingRange(16)
                    .build("hollow_titan"));

    public static final EntityType<HollowBoulderEntity> HOLLOW_BOULDER = Registry.register(
            Registries.ENTITY_TYPE,
            Identifier.of(TheHollow.MOD_ID, "hollow_boulder"),
            EntityType.Builder.<HollowBoulderEntity>create(HollowBoulderEntity::new, SpawnGroup.MISC)
                    .dimensions(0.6f, 0.6f)
                    .maxTrackingRange(8)
                    .trackingTickInterval(5)
                    .build("hollow_boulder"));

    private ModEntities() {}

    public static void register() {
        FabricDefaultAttributeRegistry.register(WATCHER, WatcherEntity.createWatcherAttributes());
        FabricDefaultAttributeRegistry.register(MINI_WATCHER, MiniWatcherEntity.createMiniAttributes());
        FabricDefaultAttributeRegistry.register(HOLLOW_TITAN, HollowTitanEntity.createTitanAttributes());
        SpawnRestriction.register(WATCHER, SpawnLocationTypes.ON_GROUND,
                Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, HostileEntity::canSpawnInDark);
        int spawnWeight = HollowConfig.get().watcher.spawnWeight;
        if (spawnWeight > 0) {
            BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld(), SpawnGroup.MONSTER, WATCHER, spawnWeight, 1, 1);
        }
    }
}

// ===== ModSounds =====
/**
 * Every sound the mod plays has its own event, so you can swap in custom audio later.
 * Today each one points at a vanilla sound in assets/thehollow/sounds.json. To use your own audio,
 * put .ogg files in assets/thehollow/sounds/ and change that event's entry to {"name": "thehollow:yourfile"}.
 */
final class ModSounds {
    public static final SoundEvent WATCHER_AMBIENT = register("watcher.ambient");
    public static final SoundEvent WATCHER_HURT = register("watcher.hurt");
    public static final SoundEvent WATCHER_DEATH = register("watcher.death");
    public static final SoundEvent WATCHER_ROAR = register("watcher.roar");
    public static final SoundEvent WATCHER_BLINK = register("watcher.blink");
    public static final SoundEvent TITAN_RISE = register("titan.rise");
    public static final SoundEvent TITAN_ROAR = register("titan.roar");
    public static final SoundEvent TITAN_SLAM = register("titan.slam");
    public static final SoundEvent TITAN_WINDUP = register("titan.windup");
    public static final SoundEvent TITAN_THROW = register("titan.throw");
    public static final SoundEvent TITAN_STUN = register("titan.stun");
    public static final SoundEvent TITAN_AMBIENT = register("titan.ambient");
    public static final SoundEvent TITAN_HURT = register("titan.hurt");
    public static final SoundEvent TITAN_DEATH = register("titan.death");
    public static final SoundEvent DREAD_HEARTBEAT = register("dread.heartbeat");
    public static final SoundEvent DREAD_WHISPER = register("dread.whisper");

    private ModSounds() {}

    private static SoundEvent register(String name) {
        Identifier id = Identifier.of(TheHollow.MOD_ID, name);
        return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
    }

    /** Touching this class registers the events. */
    public static void register() {}
}

// ===== ModArmorMaterials =====
final class ModArmorMaterials {
    public static final RegistryEntry<ArmorMaterial> HOLLOW_MASK = Registry.registerReference(
            Registries.ARMOR_MATERIAL,
            Identifier.of(TheHollow.MOD_ID, "hollow_mask"),
            new ArmorMaterial(
                    Map.of(ArmorItem.Type.HELMET, 2,
                            ArmorItem.Type.CHESTPLATE, 0,
                            ArmorItem.Type.LEGGINGS, 0,
                            ArmorItem.Type.BOOTS, 0),
                    10,
                    SoundEvents.ITEM_ARMOR_EQUIP_GENERIC,
                    () -> Ingredient.ofItems(ModItems.HOLLOW_SIGIL),
                    List.of(new ArmorMaterial.Layer(Identifier.of(TheHollow.MOD_ID, "hollow_mask"))),
                    0.0f,
                    0.0f));

    /** Netherite is 3/8/6/3 armor, 3 toughness, 0.1 knockback resistance. */
    public static final RegistryEntry<ArmorMaterial> HOLLOWSTEEL = Registry.registerReference(
            Registries.ARMOR_MATERIAL,
            Identifier.of(TheHollow.MOD_ID, "hollowsteel"),
            new ArmorMaterial(
                    Map.of(ArmorItem.Type.HELMET, 4,
                            ArmorItem.Type.CHESTPLATE, 9,
                            ArmorItem.Type.LEGGINGS, 7,
                            ArmorItem.Type.BOOTS, 4),
                    22,
                    SoundEvents.ITEM_ARMOR_EQUIP_NETHERITE,
                    () -> Ingredient.ofItems(ModItems.HOLLOWSTEEL_INGOT),
                    List.of(new ArmorMaterial.Layer(Identifier.of(TheHollow.MOD_ID, "hollowsteel"))),
                    4.0f,
                    0.2f));

    private ModArmorMaterials() {}
}

// ===== ModToolMaterials =====
/** Hollowsteel: stronger than netherite in every stat. Only the Hollow Titan drops the ingots. */
enum ModToolMaterials implements ToolMaterial {
    // durability (netherite 2031), mining speed (9.0), attack bonus (4.0), enchantability (15)
    HOLLOWSTEEL(3600, 11.0f, 5.0f, 22);

    private final int durability;
    private final float miningSpeed;
    private final float attackDamage;
    private final int enchantability;

    ModToolMaterials(int durability, float miningSpeed, float attackDamage, int enchantability) {
        this.durability = durability;
        this.miningSpeed = miningSpeed;
        this.attackDamage = attackDamage;
        this.enchantability = enchantability;
    }

    @Override
    public int getDurability() {
        return this.durability;
    }

    @Override
    public float getMiningSpeedMultiplier() {
        return this.miningSpeed;
    }

    @Override
    public float getAttackDamage() {
        return this.attackDamage;
    }

    @Override
    public TagKey<Block> getInverseTag() {
        return BlockTags.INCORRECT_FOR_NETHERITE_TOOL;
    }

    @Override
    public int getEnchantability() {
        return this.enchantability;
    }

    @Override
    public Ingredient getRepairIngredient() {
        return Ingredient.ofItems(ModItems.HOLLOWSTEEL_INGOT);
    }
}

// ===== LorePageItem =====
/**
 * A torn journal page. Which page it is lives in the stack's custom data ({page:N}); loot tables set it.
 * A page with no number (creative menu) picks a random one when read. Right-click to read.
 */
class LorePageItem extends Item {
    public static final String[] PAGES = {
            "Day 3. The locals call the forest of soul sand the Hollowwood. They will not cut a single tree. They say the trees are not trees.",
            "Day 6. Something walks behind me and stops when I turn. It does not breathe. When I look away, I hear the soil settle under its feet.",
            "Day 9. Iron does nothing. Fire does nothing. The carvings in the shrine show a blade that cuts the veil itself. I will call it the Veilcutter.",
            "Day 12. The carvings mention a sigil and an altar. Whoever lights the altar wakes what sleeps under it. I do not think anyone has done it and walked away.",
            "Day 15. It has a cousin: a titan, rooted to its altar. It cannot move. It does not need to. It throws the stones from its own grave.",
            "Day 17. When the titan tires of its attacks, it staggers. The carvings are clear: that is the only moment it can be wounded deeply. Count its blows.",
            "Day 20. A relic fell from the creature. It hums. Break it and it takes the shape of what you fear most: a blade, a wall, or a stillness.",
            "Day 24. The titan's heart is a metal that drinks light. I am calling it hollowsteel. It is harder than anything I have held. I am not going back for more."
    };

    public LorePageItem(Item.Settings settings) {
        super(settings);
    }

    public static int pageOf(ItemStack stack) {
        NbtComponent data = stack.get(DataComponentTypes.CUSTOM_DATA);
        return data == null ? 0 : data.copyNbt().getInt("page");
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (!world.isClient) {
            int page = pageOf(stack);
            if (page < 1 || page > PAGES.length) {
                page = 1 + world.random.nextInt(PAGES.length);
            }
            user.sendMessage(Text.literal("- Torn page " + page + " -").formatted(Formatting.DARK_RED, Formatting.ITALIC), false);
            user.sendMessage(Text.literal(PAGES[page - 1]).formatted(Formatting.GRAY, Formatting.ITALIC), false);
            world.playSound(null, user.getBlockPos(), SoundEvents.ITEM_BOOK_PAGE_TURN, SoundCategory.PLAYERS, 1.0f, 0.7f);
        }
        return TypedActionResult.success(stack);
    }

    @Override
    public void appendTooltip(ItemStack stack, Item.TooltipContext context, List<Text> tooltip, TooltipType type) {
        int page = pageOf(stack);
        String line = page > 0 ? "Page " + page + ". Right-click to read." : "Right-click to read.";
        tooltip.add(Text.literal(line).formatted(Formatting.GRAY));
    }
}

// ===== ReaperBladeItem =====
/**
 * Reaper's Edge: instantly kills what it hits, then goes on a 100 second cooldown
 * (during the cooldown it is a normal netherite-strength sword).
 * Does not instakill players, and does not work on the Watcher (only the Veilcutter does).
 */
class ReaperBladeItem extends SwordItem {
    public static int cooldownTicks() {
        return HollowConfig.get().powers.reaperCooldownSeconds * 20;
    }

    public ReaperBladeItem(net.minecraft.item.Item.Settings settings) {
        super(ToolMaterials.NETHERITE, settings);
    }

    @Override
    public boolean postHit(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (!attacker.getWorld().isClient
                && attacker instanceof PlayerEntity player
                && !(target instanceof PlayerEntity)
                && !(target instanceof WatcherEntity)
                && !(target instanceof HollowTitanEntity)
                && !player.getItemCooldownManager().isCoolingDown(this)) {
            target.damage(player.getDamageSources().playerAttack(player), Float.MAX_VALUE);
            if (target.isAlive()) {
                target.kill();
            }
            player.getItemCooldownManager().set(this,
                    Powers.isEmpowered(stack) ? cooldownTicks() / 2 : cooldownTicks());
            if (attacker.getWorld() instanceof ServerWorld sw) {
                sw.spawnParticles(ParticleTypes.SOUL, target.getX(), target.getY() + 1.0, target.getZ(),
                        25, 0.4, 0.8, 0.4, 0.05);
                sw.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, target.getX(), target.getY() + 0.5, target.getZ(),
                        15, 0.3, 0.9, 0.3, 0.05);
                sw.spawnParticles(ParticleTypes.SWEEP_ATTACK, target.getX(), target.getY() + 1.0, target.getZ(),
                        1, 0.0, 0.0, 0.0, 0.0);
            }
        }
        return super.postHit(stack, target, attacker);
    }

    @Override
    public boolean hasGlint(net.minecraft.item.ItemStack stack) {
        return Powers.isEmpowered(stack) || super.hasGlint(stack);
    }

    @Override
    public void appendTooltip(net.minecraft.item.ItemStack stack, net.minecraft.item.Item.TooltipContext context,
                              java.util.List<net.minecraft.text.Text> tooltip, net.minecraft.item.tooltip.TooltipType type) {
        super.appendTooltip(stack, context, tooltip, type);
        Powers.addEmpoweredTooltip(tooltip, stack);
    }
}

// ===== RelicItem =====
/** Dropped by the Watcher. Right-click opens the power selection screen (client side). */
class RelicItem extends Item {
    /** Set by the client entrypoint so this common class never touches client-only code. */
    public static Runnable openScreen = () -> {};

    public RelicItem(Item.Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        if (world.isClient) {
            openScreen.run();
        }
        return TypedActionResult.success(user.getStackInHand(hand));
    }
}

// ===== StillnessOrbItem =====
/** Right-click: everything within 40 blocks goes still. Reusable, with a cooldown. */
class StillnessOrbItem extends Item {
    public StillnessOrbItem(Item.Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (!world.isClient && user instanceof ServerPlayerEntity player) {
            boolean empowered = Powers.isEmpowered(stack);
            Powers.useOrb(player, empowered);
            user.getItemCooldownManager().set(this,
                    empowered ? Powers.orbCooldownTicks() / 2 : Powers.orbCooldownTicks());
        }
        return TypedActionResult.success(stack);
    }

    @Override
    public boolean hasGlint(net.minecraft.item.ItemStack stack) {
        return Powers.isEmpowered(stack) || super.hasGlint(stack);
    }

    @Override
    public void appendTooltip(net.minecraft.item.ItemStack stack, net.minecraft.item.Item.TooltipContext context,
                              java.util.List<net.minecraft.text.Text> tooltip, net.minecraft.item.tooltip.TooltipType type) {
        super.appendTooltip(stack, context, tooltip, type);
        Powers.addEmpoweredTooltip(tooltip, stack);
    }
}

// ===== WallRuneItem =====
/** Right-click: raises a wall in front of you for 50 seconds. Reusable, with a cooldown. */
class WallRuneItem extends Item {
    public WallRuneItem(Item.Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (!world.isClient && user instanceof ServerPlayerEntity player) {
            boolean empowered = Powers.isEmpowered(stack);
            if (!Powers.useWall(player, empowered)) {
                return TypedActionResult.fail(stack);
            }
            user.getItemCooldownManager().set(this,
                    empowered ? Powers.wallCooldownTicks() / 2 : Powers.wallCooldownTicks());
        }
        return TypedActionResult.success(stack);
    }

    @Override
    public boolean hasGlint(net.minecraft.item.ItemStack stack) {
        return Powers.isEmpowered(stack) || super.hasGlint(stack);
    }

    @Override
    public void appendTooltip(net.minecraft.item.ItemStack stack, net.minecraft.item.Item.TooltipContext context,
                              java.util.List<net.minecraft.text.Text> tooltip, net.minecraft.item.tooltip.TooltipType type) {
        super.appendTooltip(stack, context, tooltip, type);
        Powers.addEmpoweredTooltip(tooltip, stack);
    }
}

// ===== HollowBarrierBlock =====
/**
 * The Wall Rune's wall: solid, invisible, cannot be broken in survival, and it removes itself
 * when its scheduled tick fires (so it also expires correctly across world reloads).
 * Orange flame particles show where it stands.
 */
class HollowBarrierBlock extends Block {
    public HollowBarrierBlock(AbstractBlock.Settings settings) {
        super(settings);
    }

    @Override
    protected BlockRenderType getRenderType(BlockState state) {
        return BlockRenderType.INVISIBLE;
    }

    @Override
    protected float getAmbientOcclusionLightLevel(BlockState state, BlockView world, BlockPos pos) {
        return 1.0f;
    }

    /** Expiry: the Wall Rune schedules this tick when it places the block. */
    @Override
    protected void scheduledTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
        world.setBlockState(pos, Blocks.AIR.getDefaultState());
        world.spawnParticles(ParticleTypes.FLAME, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                8, 0.3, 0.3, 0.3, 0.03);
    }

    /** Client side: orange sparks drifting up from the invisible wall. */
    @Override
    public void randomDisplayTick(BlockState state, World world, BlockPos pos, Random random) {
        for (int i = 0; i < 4; i++) {
            world.addParticle(ParticleTypes.FLAME,
                    pos.getX() + random.nextDouble(),
                    pos.getY() + random.nextDouble(),
                    pos.getZ() + random.nextDouble(),
                    0.0, 0.01, 0.0);
        }
    }
}

// ===== HollowsteelRecipe =====
/**
 * One recipe type for all Hollowsteel crafting, so the mod needs a single recipe file instead of twelve.
 *  - tools and armor use the same shapes as diamond gear (ingots, plus sticks for tools)
 *  - a Reaper's Edge, Wall Rune or Stillness Orb plus two Hollow Relics makes an Empowered one
 * Special recipes do not show in the recipe book.
 */
class HollowsteelRecipe extends SpecialCraftingRecipe {
    private static final String[][] SHAPES = {
            {"I", "I", "S"},            // sword
            {"III", " S ", " S "},      // pickaxe
            {"II", "IS", " S"},         // axe
            {"I", "S", "S"},            // shovel
            {"II", " S", " S"},         // hoe
            {"III", "I I"},             // helmet
            {"I I", "III", "III"},      // chestplate
            {"III", "I I", "I I"},      // leggings
            {"I I", "I I"},             // boots
    };

    public HollowsteelRecipe(CraftingRecipeCategory category) {
        super(category);
    }

    private static Item[] results() {
        return new Item[] {
                ModItems.HOLLOWSTEEL_SWORD, ModItems.HOLLOWSTEEL_PICKAXE, ModItems.HOLLOWSTEEL_AXE,
                ModItems.HOLLOWSTEEL_SHOVEL, ModItems.HOLLOWSTEEL_HOE, ModItems.HOLLOWSTEEL_HELMET,
                ModItems.HOLLOWSTEEL_CHESTPLATE, ModItems.HOLLOWSTEEL_LEGGINGS, ModItems.HOLLOWSTEEL_BOOTS};
    }

    private static boolean isPower(ItemStack stack) {
        return stack.isOf(ModItems.REAPERS_EDGE) || stack.isOf(ModItems.WALL_RUNE) || stack.isOf(ModItems.STILLNESS_ORB);
    }

    /** What the grid makes, or an empty stack when it is not one of our recipes. */
    private static ItemStack forge(CraftingRecipeInput input) {
        int w = input.getWidth();
        int h = input.getHeight();

        // --- Empowering: exactly three items, one power item plus two relics
        List<ItemStack> filled = new ArrayList<>();
        for (ItemStack s : input.getStacks()) {
            if (!s.isEmpty()) filled.add(s);
        }
        if (filled.size() == 3) {
            ItemStack power = ItemStack.EMPTY;
            int relics = 0;
            for (ItemStack s : filled) {
                if (s.isOf(ModItems.HOLLOW_RELIC)) relics++;
                else if (isPower(s) && power.isEmpty()) power = s;
            }
            if (relics == 2 && !power.isEmpty() && !Powers.isEmpowered(power)) {
                ItemStack out = power.copyWithCount(1);
                NbtComponent old = out.get(DataComponentTypes.CUSTOM_DATA);
                NbtCompound tag = old == null ? new NbtCompound() : old.copyNbt();
                tag.putInt("tier", 2);
                out.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(tag));
                return out;
            }
        }

        // --- Shaped crafting: trim the grid to the used area and compare it with each shape
        int minX = w, minY = h, maxX = -1, maxY = -1;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (!input.getStackInSlot(x, y).isEmpty()) {
                    minX = Math.min(minX, x);
                    maxX = Math.max(maxX, x);
                    minY = Math.min(minY, y);
                    maxY = Math.max(maxY, y);
                }
            }
        }
        if (maxX < 0) return ItemStack.EMPTY;
        int gw = maxX - minX + 1;
        int gh = maxY - minY + 1;
        char[][] grid = new char[gh][gw];
        for (int y = 0; y < gh; y++) {
            for (int x = 0; x < gw; x++) {
                ItemStack s = input.getStackInSlot(minX + x, minY + y);
                if (s.isEmpty()) grid[y][x] = ' ';
                else if (s.isOf(ModItems.HOLLOWSTEEL_INGOT)) grid[y][x] = 'I';
                else if (s.isOf(Items.STICK)) grid[y][x] = 'S';
                else return ItemStack.EMPTY;
            }
        }
        Item[] results = results();
        for (int i = 0; i < SHAPES.length; i++) {
            String[] shape = SHAPES[i];
            if (shape.length != gh || shape[0].length() != gw) continue;
            if (matchesShape(grid, shape, false) || matchesShape(grid, shape, true)) {
                return new ItemStack(results[i]);
            }
        }
        return ItemStack.EMPTY;
    }

    private static boolean matchesShape(char[][] grid, String[] shape, boolean mirrored) {
        for (int y = 0; y < shape.length; y++) {
            for (int x = 0; x < shape[y].length(); x++) {
                char want = shape[y].charAt(mirrored ? shape[y].length() - 1 - x : x);
                if (grid[y][x] != want) return false;
            }
        }
        return true;
    }

    @Override
    public boolean matches(CraftingRecipeInput input, World world) {
        return !forge(input).isEmpty();
    }

    @Override
    public ItemStack craft(CraftingRecipeInput input, RegistryWrapper.WrapperLookup lookup) {
        return forge(input);
    }

    @Override
    public boolean fits(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.HOLLOWSTEEL_FORGE;
    }
}

// ===== ModRecipes =====
final class ModRecipes {
    public static final RecipeSerializer<HollowsteelRecipe> HOLLOWSTEEL_FORGE = Registry.register(
            Registries.RECIPE_SERIALIZER, Identifier.of(TheHollow.MOD_ID, "hollowsteel_forge"),
            new SpecialRecipeSerializer<>(HollowsteelRecipe::new));

    private ModRecipes() {}

    /** Touching this class registers the recipe type. */
    public static void register() {}
}
