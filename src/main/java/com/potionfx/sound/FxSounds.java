package com.potionfx.sound;

import com.potionfx.PotionFx;
import com.potionfx.config.ClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class FxSounds {
    private static final DeferredRegister<SoundEvent> EVENTS = DeferredRegister.create(Registries.SOUND_EVENT, PotionFx.ID);
    public static final DeferredHolder<SoundEvent, SoundEvent> THROW = sound("throw");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPLASH = sound("splash");
    public static final DeferredHolder<SoundEvent, SoundEvent> CLOUD = sound("cloud");
    public static final DeferredHolder<SoundEvent, SoundEvent> APPLY = sound("apply");

    private FxSounds() {
    }

    public static void register(IEventBus bus) {
        EVENTS.register(bus);
    }

    public static void play(DeferredHolder<SoundEvent, SoundEvent> sound, Vec3 point, float volume, float pitch) {
        if (!ClientConfig.SOUNDS.get() || ClientConfig.SOUND_VOLUME.get() == 0.0) {
            return;
        }
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(
            sound.getId(), SoundSource.PLAYERS, volume * ClientConfig.SOUND_VOLUME.get().floatValue(), pitch,
            RandomSource.create(), false, 0, SimpleSoundInstance.Attenuation.LINEAR,
            point.x, point.y, point.z, false
        ));
    }

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return EVENTS.register(name, () -> SoundEvent.createVariableRangeEvent(PotionFx.id(name)));
    }
}
