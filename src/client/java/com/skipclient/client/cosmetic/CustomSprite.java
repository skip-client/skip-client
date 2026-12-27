package com.skipclient.client.cosmetic;

import com.skipclient.client.util.Files2;
import com.skipclient.client.util.Tex;
import net.minecraft.resources.Identifier;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Wlasne obrazki PNG na bron i totemy. Podmieniony plik wczytuje sie sam. */
class CustomSprite {
    private record Entry(long stamp, SpriteModel model, int color) {}

    private static final Map<String, Entry> CACHE = new ConcurrentHashMap<>();
    private static final Map<String, Long> CHECKED = new ConcurrentHashMap<>();
    private static final Map<String, List<String>> LISTS = new ConcurrentHashMap<>();

    static File dir(String kind) { return Files2.dir(kind); }
    static boolean isFile(String name) { return name.toLowerCase(Locale.ROOT).endsWith(".png"); }

    static List<String> files(String kind) {
        long now = com.skipclient.client.util.Zegar.ms();
        if (now - CHECKED.getOrDefault("list " + kind, 0L) > 1500) {
            CHECKED.put("list " + kind, now);
            String[] f = dir(kind).list((d, n) -> isFile(n));
            if (f == null) f = new String[0];
            Arrays.sort(f);
            LISTS.put(kind, List.of(f));
        }
        return LISTS.getOrDefault(kind, List.of());
    }

    /** null, dopoki plik sie wczytuje albo gdy go nie ma. */
    static SpriteModel get(String kind, String name) {
        Entry e = entry(kind, name);
        return e == null ? null : e.model;
    }

    static int color(String kind, String name, int fallback) {
        Entry e = entry(kind, name);
        return e == null ? fallback : e.color;
    }

    private static Entry entry(String kind, String name) {
        String key = kind + "/" + name;
        long now = com.skipclient.client.util.Zegar.ms();
        if (now - CHECKED.getOrDefault(key, 0L) > 1500) {
            CHECKED.put(key, now);
            Tex.IO.execute(() -> load(kind, name, key));
        }
        Entry e = CACHE.get(key);
        return e == null || e.model == null ? null : e;
    }

    private static void load(String kind, String name, String key) {
        File f = new File(dir(kind), new File(name).getName());
        long stamp = f.lastModified();
        Entry old = CACHE.get(key);
        if (old != null && old.stamp == stamp) return;
        if (stamp == 0) {
            CACHE.remove(key);
            return;
        }
        try {
            BufferedImage src = ImageIO.read(f), img = isSkin(src) ? figure(src) : square(src);
            Identifier id = Tex.id("dynamic/" + kind + "_" + Integer.toHexString(name.hashCode()));
            SpriteModel m = new SpriteModel(id, img);
            int c = average(img);
            Tex.uploadPixels(id, img, () -> CACHE.put(key, new Entry(stamp, m, c)));
        } catch (Exception e) {
            CACHE.put(key, new Entry(stamp, null, 0));
            System.out.println("[Skip Client] Obrazek " + name + ": " + e);
        }
    }

    /** Skin gracza: 64x64 albo stary 64x32, twarz i tulow pelne, a miejsce przy glowie puste. */
    static boolean isSkin(BufferedImage s) {
        if (s.getWidth() != 64 || s.getHeight() != 64 && s.getHeight() != 32) return false;
        for (int i = 0; i < 8; i++) {
            if (s.getRGB(8 + i, 8 + i) >>> 24 < 200 || s.getRGB(20 + i, 20 + i) >>> 24 < 200 || s.getRGB(4 + i % 4, 20 + i) >>> 24 < 200) return false;
        }
        return s.getHeight() == 32 || s.getRGB(2, 2) >>> 24 < 50 && s.getRGB(60, 40) >>> 24 < 50 && s.getRGB(28, 2) >>> 24 < 50;
    }

    /** Skin zamieniony w stojaca figurke widziana z przodu. */
    static BufferedImage figure(BufferedImage s) {
        boolean old = s.getHeight() == 32, slim = !old && s.getRGB(54, 24) >>> 24 < 50;
        int arm = slim ? 3 : 4;
        BufferedImage out = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        for (int layer = 0; layer < (old ? 1 : 2); layer++) {
            int y = layer == 0 ? 20 : 36;
            part(g, s, 4, y, 4, 12, 12, 20);
            if (old) mirror(g, s, 4, 20, 4, 12, 16, 20); else part(g, s, layer == 0 ? 20 : 4, 52, 4, 12, 16, 20);
            part(g, s, 20, y, 8, 12, 12, 8);
            part(g, s, 44, y, arm, 12, 12 - arm, 8);
            if (old) mirror(g, s, 44, 20, 4, 12, 20, 8); else part(g, s, layer == 0 ? 36 : 52, 52, arm, 12, 20, 8);
            part(g, s, layer == 0 ? 8 : 40, 8, 8, 8, 12, 0);
        }
        if (old) part(g, s, 40, 8, 8, 8, 12, 0);
        g.dispose();
        return out;
    }

    private static void part(Graphics2D g, BufferedImage s, int u, int v, int w, int h, int x, int y) { g.drawImage(s, x, y, x + w, y + h, u, v, u + w, v + h, null); }
    private static void mirror(Graphics2D g, BufferedImage s, int u, int v, int w, int h, int x, int y) { g.drawImage(s, x + w, y, x, y + h, u, v, u + w, v + h, null); }

    /** Kazdy inny obrazek w kwadracie, najwyzej 64 piksele, zeby model byl lekki. */
    static BufferedImage square(BufferedImage s) {
        int max = Math.max(s.getWidth(), s.getHeight()), n = Math.min(64, Math.max(8, max));
        double k = n / (double) max;
        int w = Math.max(1, (int) Math.round(s.getWidth() * k)), h = Math.max(1, (int) Math.round(s.getHeight() * k));
        BufferedImage small = k == 1 ? s : Tex.scale(s, w, h, false), out = new BufferedImage(n, n, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int p = small.getRGB(x, y);
            out.setRGB((n - w) / 2 + x, (n - h) / 2 + y, p >>> 24 > 127 ? p | 0xFF000000 : 0); // twarde krawedzie, inaczej zostaja biale dziury
        }
        return out;
    }

    private static int average(BufferedImage img) {
        long r = 0, g = 0, b = 0, n = 1;
        for (int y = 0; y < img.getHeight(); y++) for (int x = 0; x < img.getWidth(); x++) {
            int p = img.getRGB(x, y);
            if (p >>> 24 < 128) continue;
            r += p >> 16 & 255;
            g += p >> 8 & 255;
            b += p & 255;
            n++;
        }
        int m = (int) Math.max(1, Math.max(r, Math.max(g, b)) / n);
        return (int) (r / n * 255 / m) << 16 | (int) (g / n * 255 / m) << 8 | (int) (b / n * 255 / m);
    }
}
