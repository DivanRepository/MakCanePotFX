package com.potionfx.particles;

import com.potionfx.PotionFx;
import com.potionfx.client.EffectPalette;
import com.potionfx.config.ClientConfig;
import com.potionfx.mixin.ParticleAtlas;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public final class FxParticle extends TextureSheetParticle {
    private static final ResourceLocation OPAQUE_FOG = PotionFx.id("fog_opaque");

    public enum Style {
        SPLASH_FOG("fog", 0.46F, 0.99F, 0.65F, 1.05F),
        CLOUD("fog", 0.52F, 0.99F, 0.68F, 0.57F),
        FLASH("spark", 1.00F, 0.74F, 1.25F, 0.94F),
        SPLASH_SPARK("spark", 0.86F, 0.93F, 1.00F, 0.35F),
        SPLASH_STREAK("trail", 0.98F, 0.95F, 1.18F, 0.31F),
        CLOUD_SPARK("spark", 0.61F, 0.96F, 0.90F, 0.35F),
        STATUS_SPARK("spark", 0.83F, 0.94F, 1.00F, 0.12F),
        BOTTLE_TRAIL("trail", 0.84F, 0.91F, 0.95F, 0.36F),
        MOTION("spark", 0.50F, 0.91F, 0.80F, 0.30F);

        private final ResourceLocation sprite;
        private final float opacity;
        private final float drag;
        private final float brightness;
        private final float growth;

        Style(String sprite, float opacity, float drag, float brightness, float growth) {
            this.sprite = PotionFx.id(sprite);
            this.opacity = opacity;
            this.drag = drag;
            this.brightness = brightness;
            this.growth = growth;
        }
    }

    private final Style style;
    @Nullable
    private final Entity origin;
    private final float spin;
    private final boolean fog;
    private final TextureAtlasSprite normalSprite;
    private final TextureAtlasSprite opaqueSprite;
    private boolean opaqueFog;

    public FxParticle(ClientLevel level, Style style, Vec3 point, Vec3 speed, int color, float size,
                      int duration, @Nullable Entity origin) {
        super(level, point.x, point.y, point.z);
        this.style = style;
        this.origin = origin;
        this.setParticleSpeed(speed.x, speed.y, speed.z);
        this.lifetime = duration;
        this.quadSize = size;
        this.friction = style.drag;
        this.hasPhysics = style == Style.SPLASH_SPARK || style == Style.SPLASH_STREAK;
        this.gravity = hasPhysics ? 0.19F : 0.0F;
        this.fog = style == Style.CLOUD || style == Style.SPLASH_FOG;
        var atlas = ((ParticleAtlas) Minecraft.getInstance().particleEngine).potionfx$atlas();
        normalSprite = atlas.getSprite(style.sprite);
        opaqueSprite = fog ? atlas.getSprite(OPAQUE_FOG) : normalSprite;
        setSprite(normalSprite);
        setColor((color >> 16 & 255) / 255.0F, (color >> 8 & 255) / 255.0F, (color & 255) / 255.0F);
        if (fog) {
            roll = (random.nextFloat() - 0.5F) * 0.48F;
            spin = (random.nextFloat() - 0.5F) * 0.022F;
        } else {
            roll = random.nextFloat() * Mth.TWO_PI;
            spin = (random.nextFloat() - 0.5F) * 0.21F;
        }
        oRoll = roll;
    }

    public void orientWith(float angle) {
        roll = angle;
        oRoll = angle;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    public void tick() {
        if (!visible()) {
            remove();
            return;
        }
        super.tick();
        oRoll = roll;
        roll += spin;
        if (origin instanceof AreaEffectCloud cloud) {
            if (cloud.isRemoved()) {
                age = Math.max(age, lifetime - 7);
            } else {
                double dx = x - cloud.getX();
                double dz = z - cloud.getZ();
                double distance = Math.sqrt(dx * dx + dz * dz);
                double radius = cloud.getRadius() * 0.94;
                if (distance > radius && distance > 0) {
                    setPos(cloud.getX() + dx * radius / distance, y, cloud.getZ() + dz * radius / distance);
                }
            }
        }
    }

    @Override
    public void render(VertexConsumer consumer, Camera camera, float partialTick) {
        if (!visible()) {
            return;
        }
        float progress = Mth.clamp((age + partialTick) / lifetime, 0.0F, 1.0F);
        float opacity = fog ? ClientConfig.fogOpacity() : 1.0F;
        if (opacity <= 0.0F) {
            return;
        }
        boolean solid = fog && opacity >= 1.0F;
        if (solid != opaqueFog) {
            setSprite(solid ? opaqueSprite : normalSprite);
            opaqueFog = solid;
        }
        float fadeIn = fog ? Math.min(1.0F, 0.15F + progress * 5.0F) : 1.0F;
        float fade = 1.0F - progress;
        setAlpha(solid ? 1.0F : style.opacity * fadeIn * fade * (fog ? opacity : fade));
        super.render(consumer, camera, partialTick);
    }

    @Override
    public float getQuadSize(float partialTick) {
        float ageFraction = Mth.clamp((age + partialTick) / lifetime, 0.0F, 1.0F);
        float shrink = opaqueFog ? Mth.clamp((1.0F - ageFraction) * 5.0F, 0.0F, 1.0F) : 1.0F;
        return quadSize * (1.0F + style.growth * ageFraction) * shrink;
    }

    @Override
    protected int getLightColor(float partialTick) {
        float glow = Math.min(1.0F, ClientConfig.glow() * style.brightness);
        int light = super.getLightColor(partialTick);
        return LightTexture.pack(
            Mth.lerpInt(glow, LightTexture.block(light), 15),
            Mth.lerpInt(glow, LightTexture.sky(light), 15)
        );
    }

    private boolean visible() {
        return switch (style) {
            case SPLASH_FOG, FLASH, SPLASH_SPARK, SPLASH_STREAK -> ClientConfig.SPLASH.get();
            case CLOUD -> ClientConfig.LINGERING_FOG.get();
            case CLOUD_SPARK -> ClientConfig.REPLACE_VANILLA_PARTICLES.get();
            case STATUS_SPARK -> ClientConfig.REPLACE_VANILLA_PARTICLES.get() && visibleTarget();
            case BOTTLE_TRAIL -> ClientConfig.PROJECTILE_TRAIL.get();
            case MOTION -> ClientConfig.MOTION_TRAIL.get() && visibleTarget();
        };
    }

    private boolean visibleTarget() {
        return origin instanceof LivingEntity living && !living.isRemoved()
            && EffectPalette.canShow(living) && ClientConfig.targetEnabled(living);
    }
}
