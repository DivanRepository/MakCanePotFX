package com.potionfx.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.potionfx.client.EffectPalette;
import com.potionfx.client.WorldEffects;
import com.potionfx.config.ClientConfig;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class PlayerEchoes {
    private static final int LIFE = 17;
    private static final int MAX_PER_PLAYER = 7;
    private static final int MAX_PLAYERS = 24;
    private static final Map<Player, Deque<Echo>> TRACKS = new HashMap<>();
    private static Entity rendering;
    private static Vec3 cameraOffset = Vec3.ZERO;
    private static Echo capturing;

    private PlayerEchoes() {
    }

    public static void reset() {
        TRACKS.clear();
        end();
    }

    public static void begin(Entity entity, double x, double y, double z) {
        if (entity instanceof Player player && ClientConfig.MOTION_TRAIL.get() && fast(player)) {
            rendering = player;
            cameraOffset = new Vec3(x, y, z);
        }
    }

    public static void end() {
        rendering = null;
        capturing = null;
    }

    public static void capture(LivingEntity entity, Model model, PoseStack pose, float partialTick) {
        if (!(entity instanceof Player player) || rendering != entity || !visible(player)) {
            return;
        }
        EffectPalette palette = WorldEffects.palette(player);
        if (palette.isEmpty()) {
            return;
        }
        Deque<Echo> echoes = TRACKS.get(player);
        if (echoes == null) {
            if (TRACKS.size() >= MAX_PLAYERS) {
                return;
            }
            echoes = new ArrayDeque<>();
            TRACKS.put(player, echoes);
        }
        Vec3 position = player.getPosition(partialTick);
        float time = WorldEffects.time(partialTick);
        Echo last = echoes.peekLast();
        double spacing = Mth.clamp(1.35 / ClientConfig.MOTION_RATE.get(), 0.38, 1.35);
        if (last != null && (time - last.start < 1.5F || position.distanceToSqr(last.position) < spacing * spacing)) {
            return;
        }
        if (last != null && position.distanceToSqr(last.position) > 36) {
            echoes.clear();
        }
        if (echoes.size() >= MAX_PER_PLAYER) {
            echoes.removeFirst();
        }
        int color = palette.color((time + player.getId() * 2.0F) / 26.0F);
        int tint = WorldGeometry.shade(EffectPalette.mix(color, 0xDBF1FF, 0.43F), WorldGeometry.illumination(position));
        capturing = new Echo(position, cameraOffset.subtract(position), time, tint);
        captureLayer(entity, model, pose);
        echoes.addLast(capturing);
    }

    public static void captureLayer(LivingEntity entity, Model model, PoseStack pose) {
        if (rendering == entity && capturing != null) {
            model.renderToBuffer(pose, capturing.geometry, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        }
    }

    public static void tick(float time) {
        TRACKS.entrySet().removeIf(entry -> {
            if (!visible(entry.getKey())) {
                return true;
            }
            entry.getValue().removeIf(echo -> time - echo.start >= LIFE);
            return entry.getValue().isEmpty();
        });
    }

    static boolean hasEchoes() {
        return !TRACKS.isEmpty();
    }

    static void draw(VertexConsumer output, Vec3 camera, float time) {
        TRACKS.forEach((player, echoes) -> {
            if (!visible(player)) {
                return;
            }
            for (Echo echo : echoes) {
                drawEcho(output, echo, camera, time);
            }
        });
    }

    private static boolean visible(Player player) {
        Minecraft game = Minecraft.getInstance();
        return !player.isRemoved() && ClientConfig.MOTION_TRAIL.get() && ClientConfig.targetEnabled(player)
            && EffectPalette.canShow(player) && (game.getCameraEntity() != player || !game.options.getCameraType().isFirstPerson())
            && player.distanceToSqr(game.gameRenderer.getMainCamera().getPosition()) <= Mth.square(ClientConfig.DISTANCE.get());
    }

    private static boolean fast(Player player) {
        double dx = player.getX() - player.xOld;
        double dy = player.getY() - player.yOld;
        double dz = player.getZ() - player.zOld;
        double horizontal = dx * dx + dz * dz;
        double distance = horizontal + dy * dy;
        return distance < 36 && (horizontal > 0.027 && player.isSprinting()
            || distance > 0.045 && player.isFallFlying() || horizontal > 0.115);
    }

    private static void drawEcho(VertexConsumer output, Echo echo, Vec3 camera, float time) {
        float progress = Mth.clamp((time - echo.start) / LIFE, 0, 1);
        if (progress >= 1) {
            return;
        }
        Vec3 offset = echo.position.subtract(camera);
        float[] data = echo.geometry.data;
        for (int i = 0; i + 11 < echo.geometry.length; i += 12) {
            int pattern = ((i / 12) * 109 + (int) echo.start * 23) & 31;
            if (progress > 0.49F + pattern * 0.016F) {
                continue;
            }
            float opacity = (0.48F + (pattern & 7) * 0.020F) * Mth.square(1 - progress);
            int color = Math.round(opacity * 255) << 24 | echo.tint;
            float drift = progress * progress * (pattern - 15) * 0.008F;
            for (int j = i; j < i + 12; j += 3) {
                output.addVertex((float) offset.x + data[j] + drift, (float) offset.y + data[j + 1] + progress * 0.16F,
                    (float) offset.z + data[j + 2] - drift).setColor(color);
            }
        }
    }

    private static final class Echo {
        private final Vec3 position;
        private final float start;
        private final int tint;
        private final ModelVertices geometry;

        private Echo(Vec3 position, Vec3 offset, float start, int tint) {
            this.position = position;
            this.start = start;
            this.tint = tint;
            this.geometry = new ModelVertices(offset);
        }
    }

    private static final class ModelVertices implements VertexConsumer {
        private static final int MAX_FLOATS = 4608;
        private final Vec3 offset;
        private float[] data = new float[864];
        private int length;

        private ModelVertices(Vec3 offset) {
            this.offset = offset;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            if (length < MAX_FLOATS) {
                if (length == data.length) {
                    data = Arrays.copyOf(data, Math.min(MAX_FLOATS, data.length * 2));
                }
                data[length++] = x + (float) offset.x;
                data[length++] = y + (float) offset.y;
                data[length++] = z + (float) offset.z;
            }
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) { return this; }

        @Override
        public VertexConsumer setUv(float u, float v) { return this; }

        @Override
        public VertexConsumer setUv1(int u, int v) { return this; }

        @Override
        public VertexConsumer setUv2(int u, int v) { return this; }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) { return this; }
    }
}
