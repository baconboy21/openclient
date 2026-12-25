package com.openclient.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Game Sky: our sky is drawn instead of Minecraft's, like in the 1.8.9 client. */
@Mixin(SkyRenderer.class)
public abstract class SkyRendererMixin {
    @Inject(method = "prepare", at = @At("HEAD"), require = 0)
    private void oc$ready(SkyRenderState st, CallbackInfo ci) { com.openclient.GameSky.prepare(); }

    @Inject(method = "renderSkyDisc", at = @At("HEAD"), cancellable = true)
    private void oc$sky(com.mojang.renderpearl.api.commands.RenderPass pass, org.joml.Vector3fc color, CallbackInfo ci) {
        if (!com.openclient.FpsMore.sky || com.openclient.GameSky.draw(pass)) ci.cancel();
    }

    @Inject(method = {"renderSun", "renderMoon"}, at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$sunMoon(CallbackInfo ci) { if (!com.openclient.FpsMore.sunMoon) ci.cancel(); }

    @Inject(method = "renderStars", at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$stars(CallbackInfo ci) { if (!com.openclient.FpsMore.stars) ci.cancel(); }

    @Inject(method = "extractRenderState(Lnet/minecraft/client/multiplayer/ClientLevel;FLnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/state/level/SkyRenderState;)V", at = @At("RETURN"))
    private void oc$extras(ClientLevel lv, float pt, Camera cam, SkyRenderState st, CallbackInfo ci) {
        try {
            if (!com.openclient.GameSky.active()) return;
            st.starBrightness = 0f;                           // our own stars instead
            st.hasSkyOccluder = false;                        // our sky goes on below the ground
            st.sunriseAndSunsetColor = new org.joml.Vector4f(0f);     // no orange sunrise over our colors
            if (!com.openclient.Registry.gameSky.getB("sun")) st.rainBrightness = 0f;   // hides the sun and moon
        } catch (Throwable ignored) {}
    }
}
