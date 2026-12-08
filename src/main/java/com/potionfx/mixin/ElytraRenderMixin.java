package com.potionfx.mixin;

import com.potionfx.render.AuraRenderer;
import com.potionfx.render.PlayerEchoes;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.ElytraModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ElytraLayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ElytraLayer.class)
abstract class ElytraRenderMixin {
    @Final
    @Shadow
    private ElytraModel<?> elytraModel;

    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
        at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V"))
    private void potionfx$renderElytraAura(PoseStack pose, MultiBufferSource buffers, int light, LivingEntity entity,
                                           float swing, float swingAmount, float partialTick, float age, float yaw,
                                           float pitch, CallbackInfo callback) {
        AuraRenderer.render(entity, elytraModel, pose, buffers, light, partialTick, 0.036F);
        PlayerEchoes.captureLayer(entity, elytraModel, pose);
    }
}
