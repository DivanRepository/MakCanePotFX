package com.potionfx.client;

import com.potionfx.config.ClientConfig;
import com.potionfx.particles.FxParticle;
import com.potionfx.particles.FxParticle.Style;
import com.potionfx.render.EffectHud;
import com.potionfx.render.PlayerEchoes;
import com.potionfx.sound.FxSounds;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class WorldEffects {
    private static final int SPLASH_FOG_DELAY = 5;
    private static final WorldEffects INSTANCE = new WorldEffects();
    private static final int WHITE = 0xFFFFFF;
    private final RandomSource random = RandomSource.create();
    private final List<FxParticle> particles = new ArrayList<>();
    private final List<AreaEffectCloud> clouds = new ArrayList<>();
    private final List<Blast> blasts = new ArrayList<>();
    private final List<LivingEntity> candidates = new ArrayList<>();
    private final Map<LivingEntity, Target> targets = new HashMap<>();
    private final Map<ThrownPotion, Bottle> bottles = new HashMap<>();
    private ClientLevel level;
    private long tick;
    private long lastCloudSound = -8;
    private long lastEffectSound = -4;
    private int fogBudget;

    private WorldEffects() {
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        INSTANCE.tick(Minecraft.getInstance());
    }

    public static float time(float partialTick) {
        return INSTANCE.tick + partialTick;
    }

    public static Iterable<AreaEffectCloud> clouds() {
        return INSTANCE.clouds;
    }

    public static Iterable<Blast> blasts() {
        return INSTANCE.blasts;
    }

    public static boolean hasWorldGeometry() {
        return !INSTANCE.blasts.isEmpty() || !INSTANCE.clouds.isEmpty();
    }

    public static EffectPalette palette(LivingEntity entity) {
        Target state = INSTANCE.targets.get(entity);
        return state == null || !EffectPalette.canShow(entity) ? EffectPalette.EMPTY : state.palette;
    }

    public static boolean isSplashEvent(int eventId) {
        return eventId == LevelEvent.PARTICLES_SPELL_POTION_SPLASH || eventId == LevelEvent.PARTICLES_INSTANT_POTION_SPLASH;
    }

    public static boolean replaceVanillaCloud(AreaEffectCloud cloud) {
        return ClientConfig.REPLACE_VANILLA_PARTICLES.get() && supportedCloud(cloud) && INSTANCE.clouds.contains(cloud);
    }

    public static boolean replaceStatusParticle(LivingEntity entity, ParticleOptions original, double x, double y, double z) {
        if (!ClientConfig.REPLACE_VANILLA_PARTICLES.get()) {
            return false;
        }
        if (!EffectPalette.canShow(entity)) {
            return true;
        }
        Minecraft game = Minecraft.getInstance();
        if (game.level != INSTANCE.level || game.getCameraEntity() == null || !ClientConfig.targetEnabled(entity)
            || game.getCameraEntity().distanceToSqr(entity) > Mth.square(ClientConfig.DISTANCE.get())) {
            return false;
        }
        if (entity == game.player && game.getCameraEntity() == entity && game.options.getCameraType().isFirstPerson()) {
            return true;
        }
        Vec3 position = new Vec3(x, y, z);
        int tint = EffectPalette.mix(EffectPalette.colorOf(original), WHITE, 0.36F);
        return INSTANCE.emit(game, Style.STATUS_SPARK, position, new Vec3(0, 0.022, 0),
            tint, 0.11F + INSTANCE.random.nextFloat() * 0.06F, 13 + INSTANCE.random.nextInt(10), entity) != null;
    }

    public static boolean onSplash(BlockPos block, int color) {
        Minecraft game = Minecraft.getInstance();
        if (game.level != null && game.player != null) {
            INSTANCE.useLevel(game.level);
            return INSTANCE.splash(game, block, color);
        }
        return false;
    }

    private void useLevel(@Nullable ClientLevel world) {
        if (level != world) {
            level = world;
            particles.clear();
            clouds.clear();
            blasts.clear();
            candidates.clear();
            targets.clear();
            bottles.clear();
            tick = 0;
            EffectHud.reset();
            PlayerEchoes.reset();
            lastCloudSound = -8;
            lastEffectSound = -4;
        }
    }

    private void tick(Minecraft game) {
        useLevel(game.level);
        if (level == null || game.player == null || game.isPaused() || !level.tickRateManager().runsNormally()) {
            return;
        }
        ++tick;
        particles.removeIf(particle -> !particle.isAlive());
        PlayerEchoes.tick(tick);
        blasts.removeIf(blast -> tick - blast.start >= 36 || !ClientConfig.SPLASH.get());
        for (Blast blast : blasts) {
            if (tick - blast.start == SPLASH_FOG_DELAY && ClientConfig.fogOpacity() > 0) {
                splashFog(game, blast);
            }
        }
        bottles.entrySet().removeIf(entry -> tick - entry.getValue().tick > 3);
        clouds.clear();
        candidates.clear();
        Entity camera = game.getCameraEntity() == null ? game.player : game.getCameraEntity();
        Vec3 viewer = camera.position();
        double range = ClientConfig.DISTANCE.get();
        double maxDistance = range * range;
        for (Entity entity : level.entitiesForRendering()) {
            if (entity.isRemoved() || entity.distanceToSqr(viewer) > maxDistance) {
                continue;
            }
            if (entity instanceof ThrownPotion potion) {
                bottle(game, potion);
            } else if (entity instanceof AreaEffectCloud cloud && supportedCloud(cloud)) {
                clouds.add(cloud);
            } else if (entity instanceof LivingEntity living && living != game.player && ClientConfig.targetEnabled(living)) {
                candidates.add(living);
            }
        }
        candidates.sort(Comparator.comparingDouble(entity -> entity.distanceToSqr(viewer)));
        int remaining = ClientConfig.MAX_TARGETS.get();
        if (ClientConfig.SELF.get()) {
            updateTarget(game, game.player);
            --remaining;
        }
        for (int i = 0; i < Math.min(candidates.size(), remaining); ++i) {
            updateTarget(game, candidates.get(i));
        }
        targets.values().removeIf(state -> state.tick != tick);
        clouds.sort(Comparator.comparingDouble(entity -> entity.distanceToSqr(viewer)));
        if (clouds.size() > 24) {
            clouds.subList(24, clouds.size()).clear();
        }
        fogBudget = Math.max(0, ClientConfig.MAX_PARTICLES.get() - particles.size() - 70);
        int activeClouds = 0;
        for (AreaEffectCloud cloud : clouds) {
            if (!cloud.isWaiting()) {
                ++activeClouds;
            }
        }
        for (AreaEffectCloud cloud : clouds) {
            cloud(game, cloud, activeClouds);
        }
    }

    private void bottle(Minecraft game, ThrownPotion potion) {
        PotionContents contents = potion.getItem().get(DataComponents.POTION_CONTENTS);
        if (contents == null) {
            return;
        }
        Vec3 current = potion.position();
        int color = contents.getColor();
        Bottle previous = bottles.put(potion, new Bottle(current, color, potion.getItem().is(Items.LINGERING_POTION), tick));
        if (previous == null && potion.tickCount <= 4 && game.player.distanceToSqr(current) <= 144) {
            FxSounds.play(FxSounds.THROW, current, 0.33F, 0.94F + random.nextFloat() * 0.13F);
        }
        if (!ClientConfig.PROJECTILE_TRAIL.get() || previous == null) {
            return;
        }
        Vec3 movement = current.subtract(previous.point);
        double length = movement.length();
        if (length < 0.025 || length > 5.0) {
            return;
        }
        Quaternionf view = new Quaternionf(game.gameRenderer.getMainCamera().rotation()).conjugate();
        float orientation = screenAngle(movement, view);
        int count = Math.min(7, scaled(game, Math.max(1, Mth.ceil(length * 6))));
        for (int i = 0; i < count; ++i) {
            Vec3 point = previous.point.lerp(current, (i + 0.5) / count);
            FxParticle particle = emit(game, Style.BOTTLE_TRAIL, point, movement.scale(-0.02).add(0, 0.008, 0),
                EffectPalette.mix(color, WHITE, 0.24F), 0.13F + random.nextFloat() * 0.05F, 8 + random.nextInt(5), null);
            if (particle != null) {
                particle.orientWith(orientation);
            }
        }
    }

    private boolean splash(Minecraft game, BlockPos block, int color) {
        Vec3 center = Vec3.atBottomCenterOf(block).add(0, 0.16, 0);
        if (game.player.distanceToSqr(center) < 400) {
            FxSounds.play(FxSounds.SPLASH, center, 0.65F, 0.93F + random.nextFloat() * 0.13F);
        }
        if (!ClientConfig.SPLASH.get() || game.getCameraEntity() == null
            || game.getCameraEntity().distanceToSqr(center) > Mth.square(ClientConfig.DISTANCE.get())) {
            return false;
        }
        Bottle impact = null;
        double closest = 6.25;
        for (Bottle bottle : bottles.values()) {
            double distance = bottle.point.distanceToSqr(center);
            if (tick - bottle.tick <= 2 && bottle.color == color && distance < closest) {
                impact = bottle;
                closest = distance;
            }
        }
        if (impact != null && closest < 2.25) {
            center = impact.point;
        }
        var ground = level.clip(new ClipContext(center.add(0, 0.48, 0), center.add(0, -3.2, 0),
            ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, game.player));
        Vec3 floor = ground.getType() == HitResult.Type.BLOCK ? ground.getLocation() : Vec3.atBottomCenterOf(block);
        if (blasts.size() >= 16) {
            blasts.removeFirst();
        }
        blasts.add(new Blast(center, floor, color, tick, impact != null && impact.lingering));
        emit(game, Style.FLASH, center.add(0, 0.27, 0), Vec3.ZERO,
            EffectPalette.mix(color, WHITE, 0.89F), 0.77F, 6, null);
        Quaternionf view = new Quaternionf(game.gameRenderer.getMainCamera().rotation()).conjugate();
        int sparks = scaled(game, 42);
        for (int i = 0; i < sparks; ++i) {
            double angle = random.nextDouble() * Mth.TWO_PI;
            boolean streak = i % 4 == 0;
            double speed = (streak ? 0.34 : 0.12) + random.nextDouble() * 0.28;
            Vec3 velocity = new Vec3(Math.cos(angle) * speed,
                0.06 + random.nextDouble() * (streak ? 0.34 : 0.24), Math.sin(angle) * speed);
            FxParticle spark = emit(game, streak ? Style.SPLASH_STREAK : Style.SPLASH_SPARK, center, velocity,
                EffectPalette.mix(color, WHITE, 0.34F + random.nextFloat() * 0.64F),
                (streak ? 0.25F : 0.13F) + random.nextFloat() * 0.16F, 11 + random.nextInt(15), null);
            if (streak && spark != null) {
                spark.orientWith(screenAngle(velocity, view));
            }
        }
        return ClientConfig.REPLACE_VANILLA_PARTICLES.get();
    }

    private void splashFog(Minecraft game, Blast blast) {
        int puffs = scaled(game, blast.lingering ? 9 : 23);
        for (int i = 0; i < puffs; ++i) {
            double angle = random.nextDouble() * Mth.TWO_PI;
            double speed = 0.025 + random.nextDouble() * 0.095;
            Vec3 direction = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            emit(game, Style.SPLASH_FOG, blast.floor.add(0, 0.28, 0).add(direction.scale(random.nextDouble() * 0.7)),
                direction.scale(speed).add(0, 0.006 + random.nextDouble() * 0.018, 0),
                EffectPalette.mix(blast.color, WHITE, 0.25F), 0.31F + random.nextFloat() * 0.42F,
                (blast.lingering ? 12 : 17) + random.nextInt(12), null);
        }
    }

    private static boolean supportedCloud(AreaEffectCloud cloud) {
        return cloud.getParticle() instanceof ColorParticleOption colored && colored.getType() == ParticleTypes.ENTITY_EFFECT;
    }

    private void cloud(Minecraft game, AreaEffectCloud cloud, int activeClouds) {
        if (cloud.isWaiting()) {
            return;
        }
        float radius = cloud.getRadius();
        if (cloud.distanceToSqr(game.player) < 196 && tick - lastCloudSound >= 8
            && (cloud.tickCount < 15 || (cloud.tickCount + cloud.getId()) % 46 == 0)) {
            FxSounds.play(FxSounds.CLOUD, cloud.position(), 0.35F * Mth.clamp(radius, 0.35F, 1.0F), 0.95F);
            lastCloudSound = tick;
        }
        if (fogBudget == 0 || radius < 0.2F) {
            return;
        }
        int color = EffectPalette.colorOf(cloud.getParticle());
        int amount = !ClientConfig.LINGERING_FOG.get() || ClientConfig.fogOpacity() == 0
            ? 0 : scaled(game, Mth.clamp(Mth.ceil(radius * 1.8F), 1, 11));
        amount = Math.min(amount, Math.max(1, 12 / Math.max(1, activeClouds)));
        for (int i = 0; i < amount && fogBudget > 0; ++i) {
            Vec3 offset = cloudOffset(radius, (tick + i + cloud.getId()) % 5 == 0 ? 1.03 : 0.26);
            Vec3 drift = new Vec3(-offset.z * 0.012, 0.008 + random.nextDouble() * 0.009, offset.x * 0.012);
            float size = Mth.clamp(radius * 0.25F, 0.17F, 0.78F) * (0.77F + random.nextFloat() * 0.55F);
            emit(game, Style.CLOUD, cloud.position().add(offset), drift, EffectPalette.mix(color, WHITE, 0.22F),
                size, 27 + random.nextInt(15), cloud);
            --fogBudget;
        }
        int sparkInterval = activeClouds > 3 ? 5 : 2;
        if (ClientConfig.REPLACE_VANILLA_PARTICLES.get() && (tick + cloud.getId()) % sparkInterval == 0
            && fogBudget > activeClouds * 6 + 20) {
            emit(game, Style.CLOUD_SPARK, cloud.position().add(cloudOffset(radius, 0.94)),
                new Vec3(0, 0.045 + random.nextDouble() * 0.035, 0),
                EffectPalette.mix(color, WHITE, 0.50F), 0.12F, 14 + random.nextInt(11), cloud);
            --fogBudget;
        }
    }

    private Vec3 cloudOffset(float radius, double height) {
        double angle = random.nextDouble() * Mth.TWO_PI;
        double distance = Math.sqrt(random.nextDouble()) * radius * 0.9;
        return new Vec3(Math.cos(angle) * distance, height * (0.3 + random.nextDouble()), Math.sin(angle) * distance);
    }

    private void updateTarget(Minecraft game, LivingEntity entity) {
        Target state = targets.computeIfAbsent(entity, unused -> new Target(entity.position()));
        boolean first = state.tick == 0;
        state.tick = tick;
        if (first || (tick + entity.getId()) % 3 == 0 || !EffectPalette.canShow(entity)) {
            EffectPalette palette = EffectPalette.of(entity);
            if (!first && palette.hasNewEffect(state.palette) && tick - lastEffectSound >= 4
                && game.player.distanceToSqr(entity) <= 144) {
                FxSounds.play(FxSounds.APPLY, entity.getEyePosition(), 0.25F, 1.0F + random.nextFloat() * 0.12F);
                lastEffectSound = tick;
            }
            state.palette = palette;
        }
        Vec3 current = entity.position();
        Vec3 previous = state.position;
        state.position = current;
        if (entity instanceof Player || !ClientConfig.MOTION_TRAIL.get() || state.palette.isEmpty()) {
            state.motion = 0;
            return;
        }
        double travel = current.distanceTo(previous);
        if (travel > 6.0 || travel < 0.032) {
            return;
        }
        state.motion += travel * ClientConfig.MOTION_RATE.get();
        int count = Math.min((int) state.motion, 5);
        state.motion -= (int) state.motion;
        int rgb = state.palette.color((tick + entity.getId() * 2.0F) / 26.0F);
        float width = entity.getBbWidth();
        for (int i = 0; i < count; ++i) {
            Vec3 origin = previous.lerp(current, (i + 0.5) / count).add(
                (random.nextDouble() - 0.5) * width, entity.getBbHeight() * (0.30 + random.nextDouble() * 0.36),
                (random.nextDouble() - 0.5) * width
            );
            emit(game, Style.MOTION, origin, new Vec3(0, 0.013, 0),
                EffectPalette.mix(rgb, WHITE, 0.30F), 0.09F + random.nextFloat() * 0.06F, 10 + random.nextInt(8), entity);
        }
    }

    private int scaled(Minecraft game, int count) {
        float quality = switch (game.options.particles().get()) {
            case ALL -> 1.0F;
            case DECREASED -> 0.70F;
            case MINIMAL -> 0.40F;
        };
        return Math.max(1, Math.round(count * quality * ClientConfig.DENSITY.get().floatValue()));
    }

    private static float screenAngle(Vec3 movement, Quaternionf view) {
        Vector3f screen = movement.toVector3f().rotate(view);
        return (float) Math.atan2(-screen.x, screen.y) - Mth.PI / 4;
    }

    @Nullable
    private FxParticle emit(Minecraft game, Style style, Vec3 point, Vec3 speed,
                            int rgb, float size, int duration, @Nullable Entity origin) {
        if (particles.size() >= ClientConfig.MAX_PARTICLES.get()) {
            return null;
        }
        FxParticle particle = new FxParticle(level, style, point, speed, rgb, size, duration, origin);
        game.particleEngine.add(particle);
        particles.add(particle);
        return particle;
    }

    private record Bottle(Vec3 point, int color, boolean lingering, long tick) {
    }

    public record Blast(Vec3 center, Vec3 floor, int color, long start, boolean lingering) {
    }

    private static final class Target {
        private Vec3 position;
        private EffectPalette palette = EffectPalette.EMPTY;
        private float motion;
        private long tick;

        private Target(Vec3 position) {
            this.position = position;
        }
    }
}
