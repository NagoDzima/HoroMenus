package io.github.holomenus.client;

import com.mojang.blaze3d.systems.RenderSystem;
import io.github.holomenus.HoloMenus;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * Small harvest-themed touches (a nod to a certain wise wolf of the wheat fields): the apple on the pin
 * button and a wheat ear that marks where gathered ingredients came from. Kept tiny on purpose.
 */
final class HarvestArt {
    static final ResourceLocation APPLE = ResourceLocation.fromNamespaceAndPath(HoloMenus.MODID, "textures/gui/apple_pin.png");
    static final ResourceLocation WHEAT = ResourceLocation.fromNamespaceAndPath(HoloMenus.MODID, "textures/gui/wheat_ear.png");
    static final int APPLE_SIZE = 9;
    static final int WHEAT_W = 9;
    static final int WHEAT_H = 11;

    private HarvestArt() {}

    static void apple(GuiGraphics g, int x, int y) {
        RenderSystem.enableBlend();
        g.blit(APPLE, x, y, 0, 0, APPLE_SIZE, APPLE_SIZE, APPLE_SIZE, APPLE_SIZE);
    }

    /** The wheat ear with the given opacity (0..1). */
    static void wheat(GuiGraphics g, int x, int y, float alpha) {
        if (alpha <= 0.01f) {
            return;
        }
        RenderSystem.enableBlend();
        g.setColor(1f, 1f, 1f, Math.min(1f, alpha));
        g.blit(WHEAT, x, y, 0, 0, WHEAT_W, WHEAT_H, WHEAT_W, WHEAT_H);
        g.setColor(1f, 1f, 1f, 1f);
    }
}
