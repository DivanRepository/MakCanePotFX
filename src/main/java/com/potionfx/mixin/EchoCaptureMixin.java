package com.potionfx.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.potionfx.render.PlayerEchoes;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
abstract class EchoCaptureMixin {
    @Inject(method = "renderEntity", at = @At("HEAD"))
    private void potionfx$beginEcho(Entity entity, double x, double y, double z, float partialTick,
                                   PoseStack pose, MultiBufferSource buffers, CallbackInfo callback) {
        PlayerEchoes.begin(entity, x, y, z);
    }

    @Inject(method = "renderEntity", at = @At("RETURN"))
    private void potionfx$endEcho(CallbackInfo callback) {
        PlayerEchoes.end();
    }
}
