package com.potionfx.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.potionfx.client.EffectPalette;
import com.potionfx.client.WorldEffects;
import com.potionfx.config.ClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

public final class WorldGeometry {
    private static final RenderType QUADS = RenderType.debugQuads();
    private static final int SEGMENTS = 32;

    private WorldGeometry() {
    }

    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES
            || (!WorldEffects.hasWorldGeometry() && !PlayerEchoes.hasEchoes())) {
            return;
        }
        Vec3 camera = event.getCamera().getPosition();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float time = WorldEffects.time(partialTick);
        var buffer = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer vertices = buffer.getBuffer(QUADS);
        PlayerEchoes.draw(vertices, camera, time);
        for (WorldEffects.Blast blast : WorldEffects.blasts()) {
            drawBlast(vertices, blast, camera, time);
        }
        for (AreaEffectCloud cloud : WorldEffects.clouds()) {
            if (!cloud.isRemoved() && !cloud.isWaiting()) {
                drawCloud(vertices, cloud, camera, time);
            }
        }
        buffer.endBatch(QUADS);
    }

    private static void drawBlast(VertexConsumer vertices, WorldEffects.Blast blast, Vec3 camera, float time) {
        float age = Math.max(0, time - blast.start());
        if (!ClientConfig.SPLASH.get() || age >= 13) {
            return;
        }
        int tint = blast.color();
        float light = illumination(blast.center());
        Vec3 floor = blast.floor().subtract(camera);
        float t = age / 13.0F;
        float radius = 0.22F + 4.65F * easeOut(t);
        float thickness = 0.30F + 0.52F * (1 - t);
        float flashFalloff = 1 - t * t;
        int outer = argb(shade(EffectPalette.mix(tint, 0xFFFFFF, 0.32F), light), flashFalloff * 0.93F);
        int inner = argb(shade(EffectPalette.mix(tint, 0xFFFFFF, 0.90F), light), flashFalloff * 0.99F);
        for (int i = 0; i < SEGMENTS; ++i) {
            float a = angle(i);
            float b = angle(i + 1);
            float step = (i % 3 == 0 ? 0.08F : -0.07F) * radius;
            band(vertices, floor, a, b, Math.max(0, radius + step - thickness), radius + step, 0.036F, outer);
            band(vertices, floor, a, b, Math.max(0, radius + step - thickness * 0.72F),
                Math.max(0, radius + step - thickness * 0.40F), 0.045F, inner);
        }
    }

    private static void drawCloud(VertexConsumer vertices, AreaEffectCloud cloud, Vec3 camera, float time) {
        float radius = cloud.getRadius();
        if (!ClientConfig.CLOUD_BOUNDARY.get() || radius < 0.20F) {
            return;
        }
        int tint = EffectPalette.colorOf(cloud.getParticle());
        float light = illumination(cloud.position());
        Vec3 center = cloud.position().subtract(camera);
        runes(vertices, center, radius, tint, light, time, cloud.getId());
    }

    private static void runes(VertexConsumer vertices, Vec3 center, float radius, int tint, float light, float time, int id) {
        float halfWidth = Mth.clamp(radius * 0.032F, 0.022F, 0.12F);
        int ring = argb(shade(EffectPalette.mix(tint, 0xFFFFFF, 0.51F), light), 0.64F);
        int glyph = argb(shade(EffectPalette.mix(tint, 0xFFFFFF, 0.75F), light), 0.75F + 0.19F * Mth.sin(time * 0.17F + id));
        for (int i = 0; i < SEGMENTS; ++i) {
            float a = angle(i);
            float b = angle(i + 1);
            band(vertices, center, a, b, radius - halfWidth, radius + halfWidth, 0.064F, ring);
            if (i % 4 == 0) {
                float mid = (a + b) * 0.5F;
                float line = Math.min(0.081F, 0.055F / radius);
                band(vertices, center, mid - line, mid + line, radius - halfWidth * 2.6F,
                    radius + halfWidth * 3.2F, 0.073F, glyph);
                band(vertices, center, mid - line * 2.9F, mid + line * 2.9F, radius + halfWidth * 1.8F,
                    radius + halfWidth * 2.6F, 0.075F, glyph);
            }
        }
    }

    private static void band(VertexConsumer vertices, Vec3 center, float a, float b, float inner, float outer, float height, int color) {
        point(vertices, center, a, inner, height, color);
        point(vertices, center, b, inner, height, color);
        point(vertices, center, b, outer, height, color);
        point(vertices, center, a, outer, height, color);
    }

    private static void point(VertexConsumer vertices, Vec3 center, float angle, float radius, float height, int color) {
        vertices.addVertex((float) center.x + Mth.cos(angle) * radius, (float) center.y + height,
            (float) center.z + Mth.sin(angle) * radius).setColor(color);
    }

    private static float angle(int segment) {
        return segment * Mth.TWO_PI / SEGMENTS;
    }

    private static float easeOut(float t) {
        return 1 - (1 - t) * (1 - t);
    }

    static int shade(int tint, float light) {
        return EffectPalette.mix(0, tint, light);
    }

    static float illumination(Vec3 pos) {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return 1;
        }
        float ambient = level.getMaxLocalRawBrightness(BlockPos.containing(pos)) / 15.0F;
        return Mth.lerp(ClientConfig.glow(), 0.28F + 0.72F * ambient, 1);
    }

    private static int argb(int rgb, float alpha) {
        return Mth.clamp(Math.round(alpha * 255), 0, 255) << 24 | rgb;
    }
}
