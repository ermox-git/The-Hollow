package com.cart3r.slendymc.mixin;

import com.cart3r.slendymc.client.ClientFogState;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.render.BackgroundRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.CameraSubmersionType;
import net.minecraft.client.render.FogShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BackgroundRenderer.class)
public class BackgroundRendererMixin {

    @Inject(method = "applyFog", at = @At("RETURN"))
    private static void slendymc$forceFog(Camera camera, BackgroundRenderer.FogType fogType,
                                          float viewDistance, boolean thickFog, float tickDelta, CallbackInfo ci) {
        if (!ClientFogState.isActive() || camera.getSubmersionType() != CameraSubmersionType.NONE) return;
        RenderSystem.setShaderFogColor(0.10F, 0.11F, 0.12F);
        if (fogType == BackgroundRenderer.FogType.FOG_TERRAIN) {
            RenderSystem.setShaderFogStart(2.0F);
            RenderSystem.setShaderFogEnd(24.0F);
            RenderSystem.setShaderFogShape(FogShape.SPHERE);
        }
    }

    @Inject(method = "render", at = @At("TAIL"))
    private static void slendymc$clearColor(CallbackInfo ci) {
        if (ClientFogState.isActive()) RenderSystem.clearColor(0.10F, 0.11F, 0.12F, 0.0F);
    }
}
