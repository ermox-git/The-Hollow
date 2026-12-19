package com.cart3r.slendymc.client;

import com.cart3r.slendymc.ModEntities;
import com.cart3r.slendymc.net.FogPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

public class SlendyMCClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityModelLayerRegistry.registerModelLayer(ModModelLayers.GLOOMLING, GloomlingModel::getTexturedModelData);
        EntityRendererRegistry.register(ModEntities.GLOOMLING, GloomlingRenderer::new);

        ClientPlayNetworking.registerGlobalReceiver(FogPayload.ID,
                (payload, ctx) -> ctx.client().execute(() -> ClientFogState.setActive(payload.active())));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientFogState.setActive(false));
    }
}
