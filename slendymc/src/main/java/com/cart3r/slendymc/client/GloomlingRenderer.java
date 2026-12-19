package com.cart3r.slendymc.client;

import com.cart3r.slendymc.SlendyMC;
import com.cart3r.slendymc.entity.GloomlingEntity;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.util.Identifier;

public class GloomlingRenderer extends MobEntityRenderer<GloomlingEntity, GloomlingModel> {
    private static final Identifier TEXTURE = Identifier.of(SlendyMC.MOD_ID, "textures/entity/gloomling.png");

    public GloomlingRenderer(EntityRendererFactory.Context ctx) {
        super(ctx, new GloomlingModel(ctx.getPart(ModModelLayers.GLOOMLING)), 0.6f);
    }

    @Override
    public Identifier getTexture(GloomlingEntity entity) { return TEXTURE; }
}
