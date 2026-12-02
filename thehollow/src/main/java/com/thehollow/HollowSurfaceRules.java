package com.thehollow;

import net.minecraft.block.Blocks;
import net.minecraft.world.gen.surfacebuilder.MaterialRules;

/** Soul sand on top, soul soil just below, only inside the Hollowwood. */
public final class HollowSurfaceRules {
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
