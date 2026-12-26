package com.skipclient.client.util;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Obrazki z dysku jako tekstury gry (PNG i JPG), z wygladzaniem. */
public class Tex {
    public static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "skip-io");
        t.setDaemon(true);
        return t;
    });

    /** Pixel art: bez rozmywania. */
    public static void uploadPixels(Identifier id, BufferedImage src, Runnable onReady) { upload(id, src, onReady, false); }
    /** Wolac poza watkiem renderu. Gotowa tekstura trafia do gry na watku renderu, potem leci onReady. */
    public static void upload(Identifier id, BufferedImage src, Runnable onReady) { upload(id, src, onReady, true); }

    private static class Smooth extends DynamicTexture {
        Smooth(String label, NativeImage img) {
            super(() -> label, img);
            this.sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        }
    }

    public static Identifier id(String path) { return Identifier.fromNamespaceAndPath("skip-client", path); }

    private static void upload(Identifier id, BufferedImage src, Runnable onReady, boolean smooth) {
        int w = src.getWidth(), h = src.getHeight();
        int[] px = src.getRGB(0, 0, w, h, null, 0, w);
        NativeImage img = new NativeImage(w, h, false);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) img.setPixel(x, y, px[y * w + x]);
        Minecraft.getInstance().execute(() -> {
            Minecraft.getInstance().getTextureManager().register(id, smooth ? new Smooth(id.toString(), img) : new DynamicTexture(id::toString, img));
            onReady.run();
        });
    }

    public static BufferedImage scale(BufferedImage src, int w, int h, boolean circle) {
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        if (circle) g.setClip(new Ellipse2D.Float(0, 0, w, h));
        // przyciecie do proporcji celu, zeby nic nie bylo rozciagniete
        double s = Math.max((double) w / src.getWidth(), (double) h / src.getHeight());
        int dw = (int) Math.ceil(src.getWidth() * s), dh = (int) Math.ceil(src.getHeight() * s);
        g.drawImage(src, (w - dw) / 2, (h - dh) / 2, dw, dh, null);
        g.dispose();
        return out;
    }
}
