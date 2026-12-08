package com.potionfx.render;

import com.potionfx.PotionFx;
import com.potionfx.client.EffectPalette;
import com.potionfx.client.WorldEffects;
import com.potionfx.config.ClientConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

public final class AuraRenderer {
    private static final ResourceLocation TEXTURE = PotionFx.id("textures/entity/aura.png");
    private static final RenderType GLOWING = RenderType.entityTranslucentEmissive(TEXTURE, false);
    private static final RenderType LIT = RenderType.entityTranslucent(TEXTURE, false);

    private AuraRenderer() {
    }

    public static void render(LivingEntity entity, Model model, PoseStack pose, MultiBufferSource buffers,
                              int packedLight, float partialTick, float expansion) {
        if (!ClientConfig.AURA.get() || !ClientConfig.targetEnabled(entity)) {
            return;
        }
        EffectPalette palette = WorldEffects.palette(entity);
        if (palette.isEmpty()) {
            return;
        }
        float time = entity.tickCount + partialTick;
        float glow = ClientConfig.glow();
        int blockLight = Mth.lerpInt(glow, LightTexture.block(packedLight), 15);
        int skyLight = Mth.lerpInt(glow, LightTexture.sky(packedLight), 15);
        int rgb = EffectPalette.mix(palette.color((time + entity.getId() * 2.0F) / 26.0F), 0xFFFFFF, 0.26F);
        int opacity = (int) (126 + Mth.sin(time * 0.14F) * 18);
        VertexConsumer consumer = buffers.getBuffer(glow >= 0.98F ? GLOWING : LIT);
        float offset = (time % 180.0F) / 180.0F;
        model.renderToBuffer(pose, new ShellVertices(consumer, offset, expansion),
            LightTexture.pack(blockLight, skyLight), OverlayTexture.NO_OVERLAY, opacity << 24 | rgb);
    }

    private record ShellVertices(VertexConsumer target, float offset, float expansion) implements VertexConsumer {
        @Override
        public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light,
                              float nx, float ny, float nz) {
            target.addVertex(x + nx * expansion, y + ny * expansion, z + nz * expansion,
                color, u * 1.65F + offset, v * 1.65F - offset, overlay, light, nx, ny, nz);
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            target.addVertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            target.setColor(red, green, blue, alpha);
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            target.setUv(u * 1.65F + offset, v * 1.65F - offset);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            target.setUv1(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            target.setUv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            target.setNormal(x, y, z);
            return this;
        }
    }
}
