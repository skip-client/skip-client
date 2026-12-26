package com.skipclient.client.music;

import com.skipclient.client.util.Tex;
import net.minecraft.resources.Identifier;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;

/** Okladka tego, co gra: okragla na plyte, kwadratowa z rogami na karte, i jej najmocniejszy kolor. */
public class Cover {
    private static final Identifier ROUND = Tex.id("dynamic/cover"), SQUARE = Tex.id("dynamic/cover_square");
    private static Object asked = "";
    private static volatile Object ready = null;
    private static volatile int color = 0;

    private static void ask() {
        boolean sp = Media.isSpotify();
        Track t = sp ? null : MusicPlayer.INSTANCE.current();
        Object key = sp ? (Object) ("spotify" + Spotify.INSTANCE.coverVersion) : t;
        if (key == asked || key != null && key.equals(asked)) return;
        asked = key;
        byte[] now = sp ? Spotify.INSTANCE.cover : null;
        if (key == null || sp && now == null) return;
        Tex.IO.execute(() -> {
            try {
                byte[] data = sp ? now : t.cover();
                BufferedImage img = data == null ? null : ImageIO.read(new ByteArrayInputStream(data));
                if (img == null) return;
                int c = vivid(img);
                Tex.upload(SQUARE, square(img), () -> { });
                Tex.upload(ROUND, Tex.scale(img, 256, 256, true), () -> {
                    color = c;
                    ready = key;
                });
            } catch (Exception ignored) {
            }
        });
    }

    public static Identifier get() {
        ask();
        return ready != null && ready.equals(asked) ? ROUND : null;
    }

    public static Identifier getSquare() { return get() == null ? null : SQUARE; }

    /** Kolor z okladki albo podany zapasowy. */
    public static int color(int fallback) { return get() == null ? fallback : color; }

    private static BufferedImage square(BufferedImage src) {
        BufferedImage in = Tex.scale(src, 256, 256, false), out = new BufferedImage(256, 256, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setPaint(new java.awt.TexturePaint(in, new java.awt.Rectangle(0, 0, 256, 256)));
        g.fill(new RoundRectangle2D.Float(0, 0, 256, 256, 56, 56));
        g.dispose();
        return out;
    }

    /** Srednia pikseli wazona nasyceniem, potem rozjasniona, zeby byla czytelna na ciemnym tle. */
    static int vivid(BufferedImage img) {
        double r = 0, g = 0, b = 0, sum = 1e-6;
        float[] hsb = new float[3];
        for (int y = 0; y < 24; y++) for (int x = 0; x < 24; x++) {
            int p = img.getRGB(x * img.getWidth() / 24, y * img.getHeight() / 24);
            Color.RGBtoHSB(p >> 16 & 255, p >> 8 & 255, p & 255, hsb);
            double w = hsb[1] * hsb[1] * hsb[2] + 0.001;
            r += (p >> 16 & 255) * w;
            g += (p >> 8 & 255) * w;
            b += (p & 255) * w;
            sum += w;
        }
        Color.RGBtoHSB((int) (r / sum), (int) (g / sum), (int) (b / sum), hsb);
        return Color.HSBtoRGB(hsb[0], Math.min(0.75f, hsb[1] * 1.15f), Math.max(0.9f, hsb[2])) & 0xFFFFFF;
    }
}
