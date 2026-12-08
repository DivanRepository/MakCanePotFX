package com.potionfx.render;

import com.potionfx.client.EffectPalette;
import com.potionfx.client.WorldEffects;
import com.potionfx.config.ClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

public final class EffectHud {
    private static final int COLUMNS = 48;
    private static final int ROWS = 28;
    private static final float[][] MASK = createMask();
    private static float strength;
    private static float lastTime;
    private static int tint;

    private EffectHud() {
    }

    public static void render(RenderGuiEvent.Pre event) {
        Minecraft game = Minecraft.getInstance();
        if (game.player == null || game.level == null) {
            strength = 0;
            return;
        }
        float time = WorldEffects.time(event.getPartialTick().getGameTimeDeltaPartialTick(false));
        GuiGraphics gui = event.getGuiGraphics();
        boolean eligible = game.getCameraEntity() == game.player && game.options.getCameraType().isFirstPerson()
            && !game.options.hideGui && ClientConfig.FIRST_PERSON.get()
            && EffectPalette.canShow(game.player);
        if (!eligible) {
            strength = 0;
            lastTime = time;
            return;
        }
        EffectPalette palette = WorldEffects.palette(game.player);
        float delta = Mth.clamp(time - lastTime, 0, 2);
        lastTime = time;
        if (palette.isEmpty()) {
            strength = Math.max(0, strength - delta / 12);
        } else {
            strength = Math.min(1, strength + delta / 7);
            tint = EffectPalette.mix(palette.color(time / 26.0F), 0xDCEBFF, 0.36F);
        }
        if (strength > 0) {
            drawVignette(gui, strength * (0.79F + 0.11F * Mth.sin(time * 0.15F)), tint);
        }
    }

    public static void reset() {
        strength = 0;
        lastTime = 0;
    }

    @SuppressWarnings("deprecation") // Batch the pixel rectangles into a single GUI draw.
    private static void drawVignette(GuiGraphics gui, float strength, int tint) {
        int width = gui.guiWidth();
        int height = gui.guiHeight();
        gui.drawManaged(() -> {
            for (int y = 0; y < ROWS; ++y) {
                for (int x = 0; x < COLUMNS; ++x) {
                    float cell = MASK[y][x];
                    if (cell <= 0) {
                        continue;
                    }
                    int alpha = Math.round(255 * cell * strength);
                    int rgb = cell > 0.54F ? EffectPalette.mix(tint, 0xFFFFFF, 0.20F) : tint;
                    gui.fill(x * width / COLUMNS, y * height / ROWS,
                        (x + 1) * width / COLUMNS, (y + 1) * height / ROWS, alpha << 24 | rgb);
                }
            }
        });
    }

    private static float[][] createMask() {
        float[][] mask = new float[ROWS][COLUMNS];
        for (int y = 0; y < ROWS; ++y) {
            for (int x = 0; x < COLUMNS; ++x) {
                float nx = Math.abs((x + 0.5F) * 2 / COLUMNS - 1);
                float ny = Math.abs((y + 0.5F) * 2 / ROWS - 1);
                float edge = Math.max(nx, ny) + 0.14F * Math.min(nx, ny);
                int hash = (x * 733 + y * 997 + x * y * 47) ^ (x * 1289 + y * 2311);
                float jagged = (hash & 15) / 160.0F - 0.043F;
                mask[y][x] = Mth.square(Mth.clamp((edge + jagged - 0.76F) / 0.33F, 0, 1));
            }
        }
        return mask;
    }
}
