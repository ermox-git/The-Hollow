package com.cart3r.slendymc;

import com.cart3r.slendymc.entity.GloomlingEntity;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public final class ModEntities {
    public static final EntityType<GloomlingEntity> GLOOMLING = Registry.register(
            Registries.ENTITY_TYPE,
            Identifier.of(SlendyMC.MOD_ID, "gloomling"),
            EntityType.Builder.create(GloomlingEntity::new, SpawnGroup.MONSTER)
                    .dimensions(0.8f, 2.8f)
                    .maxTrackingRange(10)
                    .build("gloomling"));

    public static void register() {
        FabricDefaultAttributeRegistry.register(GLOOMLING, GloomlingEntity.createAttributes());
    }

    private ModEntities() {}
}
