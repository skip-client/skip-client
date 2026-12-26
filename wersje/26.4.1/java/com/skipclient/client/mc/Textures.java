package com.skipclient.client.mc;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;

/** Obrazek z pamieci jako tekstura gry. Wolac na watku renderu. */
public final class Textures {
    private static final Map<Identifier, TextureResources> MINE = new HashMap<>();

    private Textures() {}

    /** Kopia pikseli ARGB w pamieci karty. Mozna wolac z kazdego watku. */
    public static NativeImage image(int[] argb, int w, int h) {
        NativeImage img = new NativeImage(w, h, false);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) img.setPixel(x, y, argb[y * w + x]);
        return img;
    }

    public static void register(Identifier id, NativeImage img, boolean smooth) {
        var sampler = RenderSystem.getSamplerCache().getClampToEdge(smooth ? FilterMode.LINEAR : FilterMode.NEAREST);
        TextureResources now = TextureResources.from2dImage(id::toString, img, sampler), old = MINE.put(id, now);
        img.close();
        Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(now));
        if (old != null) old.close();
    }
}
