package com.openclient.mixin;

import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** FPS Boost: huge piles of particles (explosions, bed breaks) are trimmed. */
@Mixin(ParticleEngine.class)
public abstract class ParticleEngineMixin {
    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$kinds(net.minecraft.core.particles.ParticleOptions o, double x, double y, double z, double dx, double dy, double dz,
                          org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Particle> cir) {
        if (com.openclient.FpsMore.noParticle(o)) cir.setReturnValue(null);
    }

    @Inject(method = "add(Lnet/minecraft/client/particle/Particle;)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$cap(Particle p, CallbackInfo ci) {
        try { if (!com.openclient.FpsBoost.allowParticle()) ci.cancel(); } catch (Throwable ignored) {}
    }

    /** Hit Particles: sharpness sparks turn white, or all hit sparks are removed. */
    @Inject(method = "createTrackingEmitter(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/particles/ParticleOptions;)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$hit(net.minecraft.world.entity.Entity e, net.minecraft.core.particles.ParticleOptions o, CallbackInfo ci) {
        int st = com.openclient.HandLooks.hitStyle();
        if (st == 0) return;
        boolean crit = o == net.minecraft.core.particles.ParticleTypes.CRIT, sharp = o == net.minecraft.core.particles.ParticleTypes.ENCHANTED_HIT;
        if (!crit && !sharp) return;
        if (st == 2) { ci.cancel(); return; }
        if (sharp) {
            ci.cancel();
            ((ParticleEngine) (Object) this).createTrackingEmitter(e, net.minecraft.core.particles.ParticleTypes.CRIT);
        }
    }
}
