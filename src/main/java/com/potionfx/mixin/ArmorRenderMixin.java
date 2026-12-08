package com.potionfx.mixin;

import com.potionfx.render.AuraRenderer;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidArmorLayer.class)
abstract class ArmorRenderMixin {
    @Inject(method = "renderArmorPiece(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;ILnet/minecraft/client/model/HumanoidModel;FFFFFF)V",
        at = @At(value = "INVOKE", target = "Lnet/neoforged/neoforge/client/extensions/common/IClientItemExtensions;getDefaultDyeColor(Lnet/minecraft/world/item/ItemStack;)I"))
    private void potionfx$renderArmorAura(PoseStack pose, MultiBufferSource buffers, LivingEntity entity, EquipmentSlot slot,
                                          int light, HumanoidModel<?> base, float swing, float swingAmount, float partialTick,
                                          float age, float yaw, float pitch, CallbackInfo callback, @Local Model armorModel) {
        AuraRenderer.render(entity, armorModel, pose, buffers, light, partialTick, 0.047F);
    }
}
