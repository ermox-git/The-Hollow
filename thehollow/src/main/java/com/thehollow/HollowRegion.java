package com.thehollow;

import com.mojang.datafixers.util.Pair;
import java.util.function.Consumer;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.world.biome.source.util.MultiNoiseUtil;
import terrablender.api.Region;
import terrablender.api.RegionType;

/**
 * A slice of the overworld where ordinary forests are replaced by the Hollowwood:
 * soul sand ground with bare soul sand trees. The Hollow Shrine only generates inside it.
 */
public class HollowRegion extends Region {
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
