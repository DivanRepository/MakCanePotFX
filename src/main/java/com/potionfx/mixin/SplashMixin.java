package com.potionfx.mixin;

import com.potionfx.client.WorldEffects;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
abstract class SplashMixin {
    @Inject(method = "levelEvent", at = @At("HEAD"))
    private void potionfx$splash(int eventId, BlockPos block, int data, CallbackInfo callback,
                                 @Share("replaced") LocalBooleanRef replaced) {
        if (WorldEffects.isSplashEvent(eventId)) {
            replaced.set(WorldEffects.onSplash(block, data));
        }
    }

    @WrapOperation(method = "levelEvent", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/LevelRenderer;addParticleInternal(Lnet/minecraft/core/particles/ParticleOptions;ZDDDDDD)Lnet/minecraft/client/particle/Particle;"))
    private Particle potionfx$vanillaSplashParticles(LevelRenderer renderer, ParticleOptions particle, boolean force,
                                                     double x, double y, double z, double dx, double dy, double dz,
                                                     Operation<Particle> original, @Share("replaced") LocalBooleanRef replaced) {
        if ((particle == ParticleTypes.EFFECT || particle == ParticleTypes.INSTANT_EFFECT)
            && replaced.get()) {
            return null;
        }
        return original.call(renderer, particle, force, x, y, z, dx, dy, dz);
    }
}
