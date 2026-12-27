package com.skipclient.client.mc;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/** Obrazek z pamieci jako tekstura gry. Wolac na watku renderu. */
public final class Textures {
    private Textures() {}

    private static class Picture extends DynamicTexture {
        Picture(NativeImage img, boolean smooth) {
            super(img);
            defaultBlur = smooth; // gra przed kazdym rysowaniem ustawia filtr od nowa, wlasnie z tego pola
            setFilter(smooth, false);
            setClamp(true);
        }
    }

    /** Kopia pikseli ARGB w pamieci karty. Mozna wolac z kazdego watku. */
    public static NativeImage image(int[] argb, int w, int h) {
        NativeImage img = new NativeImage(w, h, false);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) img.setPixel(x, y, argb[y * w + x]);
        return img;
    }

    public static void register(ResourceLocation id, NativeImage img, boolean smooth) { Minecraft.getInstance().getTextureManager().register(id, new Picture(img, smooth)); }
}
