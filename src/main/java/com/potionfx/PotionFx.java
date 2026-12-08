package com.potionfx;

import com.potionfx.client.WorldEffects;
import com.potionfx.config.ClientConfig;
import com.potionfx.render.EffectHud;
import com.potionfx.render.WorldGeometry;
import com.potionfx.sound.FxSounds;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = PotionFx.ID, dist = Dist.CLIENT)
public final class PotionFx {
    public static final String ID = "potionfx";

    public PotionFx(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
        FxSounds.register(modBus);
        NeoForge.EVENT_BUS.addListener(WorldEffects::onClientTick);
        NeoForge.EVENT_BUS.addListener(EffectHud::render);
        NeoForge.EVENT_BUS.addListener(WorldGeometry::render);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }
}
