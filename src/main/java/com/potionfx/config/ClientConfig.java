package com.potionfx.config;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class ClientConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    static { BUILDER.push("effects"); }
    public static final ModConfigSpec.BooleanValue PROJECTILE_TRAIL = BUILDER.define("projectileTrail", true);
    public static final ModConfigSpec.BooleanValue SPLASH = BUILDER.define("splash", true);
    public static final ModConfigSpec.BooleanValue LINGERING_FOG = BUILDER.define("lingeringFog", true);
    public static final ModConfigSpec.BooleanValue CLOUD_BOUNDARY = BUILDER
        .comment("Show a ring of runes at the active cloud radius, independently of fog.")
        .define("cloudBoundary", true);
    public static final ModConfigSpec.BooleanValue AURA = BUILDER.define("aura", true);
    public static final ModConfigSpec.BooleanValue MOTION_TRAIL = BUILDER.define("motionTrail", true);
    public static final ModConfigSpec.BooleanValue FIRST_PERSON = BUILDER
        .comment("Show a colored vignette while affected in first person.")
        .define("firstPersonVignette", true);
    public static final ModConfigSpec.IntValue FOG_TRANSPARENCY = BUILDER
        .comment("0 = opaque fog sprites with transparent backgrounds. 100 = invisible fog.")
        .defineInRange("fogTransparencyPercent", 22, 0, 100);
    public static final ModConfigSpec.BooleanValue GLOW = BUILDER.define("glow", true);
    public static final ModConfigSpec.DoubleValue GLOW_BRIGHTNESS = BUILDER
        .comment("Strength of the emissive rendering. 0 uses world lighting.")
        .defineInRange("glowBrightness", 0.8, 0.0, 1.0);
    public static final ModConfigSpec.BooleanValue REPLACE_VANILLA_PARTICLES = BUILDER
        .comment("Replace potion splash particles, cloud dots and status swirls with PotionFX effects.")
        .define("replaceVanillaParticles", true);

    static { BUILDER.pop().push("targets"); }
    public static final ModConfigSpec.BooleanValue SELF = BUILDER.define("self", true);
    public static final ModConfigSpec.BooleanValue OTHER_PLAYERS = BUILDER.define("otherPlayers", true);
    public static final ModConfigSpec.BooleanValue MOBS = BUILDER.define("mobs", true);

    static { BUILDER.pop().push("performance"); }
    public static final ModConfigSpec.DoubleValue DENSITY = BUILDER
        .comment("Particle count multiplier. Fog transparency is controlled separately.")
        .defineInRange("particleDensity", 1.0, 0.25, 2.0);
    public static final ModConfigSpec.DoubleValue MOTION_RATE = BUILDER
        .comment("Motion trail density per block traveled by an affected entity.")
        .defineInRange("motionParticlesPerBlock", 2.4, 0.25, 8.0);
    public static final ModConfigSpec.IntValue DISTANCE = BUILDER.defineInRange("distance", 40, 12, 96);
    public static final ModConfigSpec.IntValue MAX_PARTICLES = BUILDER.defineInRange("maxParticles", 900, 120, 3000);
    public static final ModConfigSpec.IntValue MAX_TARGETS = BUILDER.defineInRange("maxTargets", 36, 4, 128);

    static { BUILDER.pop().push("sound"); }
    public static final ModConfigSpec.BooleanValue SOUNDS = BUILDER.define("enabled", true);
    public static final ModConfigSpec.DoubleValue SOUND_VOLUME = BUILDER.defineInRange("volume", 0.75, 0.0, 2.0);
    public static final ModConfigSpec SPEC = BUILDER.pop().build();

    private ClientConfig() {
    }

    public static boolean targetEnabled(LivingEntity entity) {
        if (entity == Minecraft.getInstance().player) {
            return SELF.get();
        }
        return entity instanceof Player ? OTHER_PLAYERS.get() : MOBS.get();
    }

    public static float fogOpacity() {
        return 1.0F - FOG_TRANSPARENCY.get() / 100.0F;
    }

    public static float glow() {
        return GLOW.get() ? GLOW_BRIGHTNESS.get().floatValue() : 0.0F;
    }
}
