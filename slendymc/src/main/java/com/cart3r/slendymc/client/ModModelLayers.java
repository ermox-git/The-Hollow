package com.cart3r.slendymc.client;

import com.cart3r.slendymc.SlendyMC;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.util.Identifier;

public final class ModModelLayers {
    public static final EntityModelLayer GLOOMLING =
            new EntityModelLayer(Identifier.of(SlendyMC.MOD_ID, "gloomling"), "main");
    private ModModelLayers() {}
}
