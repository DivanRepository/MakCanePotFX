package com.potionfx.mixin;

import com.potionfx.client.WorldEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AreaEffectCloud.class)
abstract class CloudMixin {
    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/AreaEffectCloud;getParticle()Lnet/minecraft/core/particles/ParticleOptions;"),
        cancellable = true)
    private void potionfx$replaceCloudParticles(CallbackInfo callback) {
        if (WorldEffects.replaceVanillaCloud((AreaEffectCloud) (Object) this)) {
            callback.cancel();
        }
    }
}
