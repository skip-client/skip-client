package com.skipclient.client.mc;

import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.Texture;
import net.minecraft.client.texture.TextureUtil;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import java.nio.IntBuffer;

/** Obrazek z pamieci jako tekstura gry. Wolac na watku renderu. */
public final class Textures {
    private Textures() {}

    /** Po przeladowaniu zasobow zostaje bez zmian, bo piksele sa juz w karcie. */
    private static final class Own extends AbstractTexture {
        @Override public void load(ResourceManager resources) {}
    }

    public static NativeImage image(int[] argb, int w, int h) { return new NativeImage(argb, w, h); }

    public static void register(Identifier id, NativeImage img, boolean smooth) {
        var all = MinecraftClient.getInstance().getTextureManager();
        Texture old = all.getTexture(id);
        if (old instanceof Own) TextureUtil.deleteTexture(old.getGlId());
        Own t = new Own();
        upload(t.getGlId(), img, smooth);
        all.loadTexture(id, t);
    }

    /** Cala tekstura od nowa. */
    public static void upload(int gl, NativeImage img, boolean smooth) {
        GlStateManager.bindTexture(gl);
        settings(smooth);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA, img.width(), img.height(), 0, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, pixels(img.argb()));
    }

    /** Podmienia wycinek. */
    public static void part(int gl, int x, int y, NativeImage img) {
        GlStateManager.bindTexture(gl);
        settings(false);
        GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, x, y, img.width(), img.height(), GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, pixels(img.argb()));
    }

    private static IntBuffer pixels(int[] argb) {
        IntBuffer b = BufferUtils.createIntBuffer(argb.length);
        b.put(argb).flip();
        return b;
    }

    private static void settings(boolean smooth) {
        int f = smooth ? GL11.GL_LINEAR : GL11.GL_NEAREST;
        GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, f);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, f);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
    }
}
