package com.potionfx.client;

import com.potionfx.mixin.LivingEntityData;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

public final class EffectPalette {
    public static final EffectPalette EMPTY = new EffectPalette(List.of(), List.of());
    private static final int UNTINTED_EFFECT = 0xDCEBFF;
    private final List<Integer> colors;
    private final List<Object> effectKeys;

    private EffectPalette(List<Integer> colors, List<Object> effectKeys) {
        this.colors = colors;
        this.effectKeys = effectKeys;
    }

    public static boolean canShow(LivingEntity entity) {
        return entity.isAlive() && !entity.isInvisible() && !entity.isSpectator() && !entity.hasEffect(MobEffects.INVISIBILITY);
    }

    public static EffectPalette of(LivingEntity entity) {
        if (!canShow(entity)) {
            return EMPTY;
        }
        List<Integer> colors = new ArrayList<>();
        List<Object> keys = new ArrayList<>();
        if (entity instanceof LocalPlayer || !entity.getActiveEffects().isEmpty()) {
            for (MobEffectInstance effect : entity.getActiveEffects()) {
                if (effect.isVisible()) {
                    colors.add(effect.getEffect().value().getColor());
                    keys.add(effect.getEffect());
                }
            }
        } else {
            for (ParticleOptions particle : entity.getEntityData().get(LivingEntityData.potionfx$effectParticles())) {
                int color = colorOf(particle);
                colors.add(color);
                keys.add(color);
            }
        }
        if (colors.isEmpty()) {
            return EMPTY;
        }
        // Stable ordering prevents a server metadata refresh from restarting the color cycle.
        return new EffectPalette(colors.stream().distinct().sorted().toList(), List.copyOf(keys));
    }

    public boolean isEmpty() {
        return colors.isEmpty();
    }

    public boolean hasNewEffect(EffectPalette previous) {
        return !previous.effectKeys.containsAll(effectKeys);
    }

    public int color(float phase) {
        if (colors.size() == 1) {
            return colors.getFirst();
        }
        int step = Mth.floor(phase);
        float progress = phase - step;
        progress = progress * progress * (3.0F - 2.0F * progress);
        int start = colors.get(Math.floorMod(step, colors.size()));
        int end = colors.get(Math.floorMod(step + 1, colors.size()));
        return mix(start, end, progress);
    }

    public static int colorOf(ParticleOptions particle) {
        if (particle instanceof ColorParticleOption colored) {
            return Mth.floor(colored.getRed() * 255 + 0.5F) << 16
                | Mth.floor(colored.getGreen() * 255 + 0.5F) << 8
                | Mth.floor(colored.getBlue() * 255 + 0.5F);
        }
        return UNTINTED_EFFECT;
    }

    public static int mix(int start, int end, float progress) {
        int red = Mth.lerpInt(progress, start >> 16 & 255, end >> 16 & 255);
        int green = Mth.lerpInt(progress, start >> 8 & 255, end >> 8 & 255);
        int blue = Mth.lerpInt(progress, start & 255, end & 255);
        return red << 16 | green << 8 | blue;
    }
}
