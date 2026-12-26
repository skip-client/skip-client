package com.skipclient.client.mc;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** Obrazek z pamieci jako tekstura gry. Wolac na watku renderu. */
public final class Textures {
    private Textures() {}

    private static class Smooth extends DynamicTexture {
        Smooth(String label, NativeImage img) {
            super(() -> label, img);
            this.sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        }
    }

    /** Kopia pikseli ARGB w pamieci karty. Mozna wolac z kazdego watku. */
    public static NativeImage image(int[] argb, int w, int h) {
        NativeImage img = new NativeImage(w, h, false);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) img.setPixel(x, y, argb[y * w + x]);
        return img;
    }

    public static void register(Identifier id, NativeImage img, boolean smooth) {
        Minecraft.getInstance().getTextureManager().register(id, smooth ? new Smooth(id.toString(), img) : new DynamicTexture(id::toString, img));
    }
}
