package com.thehollow;

import net.minecraft.util.Identifier;
import terrablender.api.Regions;
import terrablender.api.SurfaceRuleManager;
import terrablender.api.TerraBlenderApi;

/** Called by TerraBlender (entrypoint "terrablender" in fabric.mod.json). */
public class HollowTerraBlender implements TerraBlenderApi {
    /** Higher = the Hollowwood covers more of the world. Vanilla's own region has weight 10. */
    private static final int WEIGHT = 3;

    @Override
    public void onTerraBlenderInitialized() {
        Regions.register(new HollowRegion(Identifier.of(TheHollow.MOD_ID, "overworld"), WEIGHT));
        SurfaceRuleManager.addSurfaceRules(SurfaceRuleManager.RuleCategory.OVERWORLD,
                TheHollow.MOD_ID, HollowSurfaceRules.make());
    }
}
