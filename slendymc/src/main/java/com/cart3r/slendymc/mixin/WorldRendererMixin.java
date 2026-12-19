package com.cart3r.slendymc.mixin;

import com.cart3r.slendymc.client.ClientFogState;
import net.minecraft.client.render.WorldRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldRenderer.class)
public class WorldRendererMixin {
    @Inject(method = "renderSky", at = @At("HEAD"), cancellable = true)
    private void slendymc$hideSky(CallbackInfo ci) {
        if (ClientFogState.isActive()) ci.cancel();
    }
}
