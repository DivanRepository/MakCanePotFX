package com.potionfx.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.potionfx.client.WorldEffects;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntity.class)
abstract class StatusParticleMixin {
    @WrapOperation(method = "tickEffects", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/Level;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V"))
    private void potionfx$replaceSwirls(Level level, ParticleOptions particle, double x, double y, double z,
                                       double dx, double dy, double dz, Operation<Void> original) {
        if (!(level instanceof ClientLevel)
            || !WorldEffects.replaceStatusParticle((LivingEntity) (Object) this, particle, x, y, z)) {
            original.call(level, particle, x, y, z, dx, dy, dz);
        }
    }
}
