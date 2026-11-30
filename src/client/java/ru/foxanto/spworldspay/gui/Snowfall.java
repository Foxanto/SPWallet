package ru.foxanto.spworldspay.gui;

import net.minecraft.client.gui.GuiGraphics;
import ru.foxanto.spworldspay.config.SPWorldsPayConfig;

/**
 * Light pixel snow behind the mod's screens. It is deliberately tiny — a few dozen 1–2 px flakes —
 * and is drawn as part of the screen veil, so every panel and text stays above it.
 */
public final class Snowfall {
    private static final int FLAKES = 44;

    private Snowfall() {}

    public static void render(GuiGraphics graphics, int x, int y, int width, int height) {
        if (!SPWorldsPayConfig.get().snowfall || width <= 0 || height <= 0) {
            return;
        }

        long time = System.currentTimeMillis();
        int area = Math.max(1, height + 12);

        for (int i = 0; i < FLAKES; i++) {
            float speed = 7F + hash(i, 11) * 15F;
            float baseX = hash(i, 23) * width;
            float drift = (float) Math.sin(time / 2600.0 + i * 1.7F) * (2F + hash(i, 37) * 5F);
            float top = (hash(i, 41) * area + time * speed / 1000F) % area;
            int flakeX = x + Math.round(baseX + drift);
            int flakeY = y + Math.round(top) - 6;
            int size = i % 7 == 0 ? 2 : 1;
            int alpha = 0x35 + Math.round(hash(i, 53) * 0x40);

            graphics.fill(flakeX, flakeY, flakeX + size, flakeY + size,
                    (alpha << 24) | 0x00F4F7FF);
        }
    }

    /** Stable pseudo-random value in [0, 1), so flakes keep their lane and speed. */
    private static float hash(int index, int salt) {
        int value = index * 0x9E3779B9 ^ salt * 0x85EBCA6B;
        value ^= value >>> 16;
        value *= 0x7FEB352D;
        value ^= value >>> 15;
        return (value & 0xFFFF) / 65536F;
    }
}
