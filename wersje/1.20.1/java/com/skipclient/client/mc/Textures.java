package com.skipclient.client.mc;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

/** Obrazek z pamieci jako tekstura gry. Wolac na watku renderu. */
public final class Textures {
    private Textures() {}

    /** Kopia pikseli ARGB w pamieci karty. Mozna wolac z kazdego watku. */
    public static NativeImage image(int[] argb, int w, int h) {
        NativeImage img = new NativeImage(w, h, false);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int c = argb[y * w + x];
            img.setPixelRGBA(x, y, c & 0xFF00FF00 | c >> 16 & 255 | (c & 255) << 16); // tu kolejnosc jest ABGR
        }
        return img;
    }

    public static void register(ResourceLocation id, NativeImage img, boolean smooth) {
        DynamicTexture t = new DynamicTexture(img);
        t.setFilter(smooth, false);
        t.bind();
        RenderSystem.texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        RenderSystem.texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        Minecraft.getInstance().getTextureManager().register(id, t);
    }
}
