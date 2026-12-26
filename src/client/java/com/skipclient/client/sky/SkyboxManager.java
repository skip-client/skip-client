package com.skipclient.client.sky;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.skipclient.client.util.Files2;
import com.skipclient.client.util.Tex;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Wlasne niebo. Trzy gotowe plus wszystko, co lezy w .minecraft/skip-client/skybox (PNG albo JPG).
 * Obrazek 3:2 jest czytany jak skybox z OptiFine (6 scian), kazdy inny jako panorama 360 stopni.
 */
public class SkyboxManager {
    public static class Sky {
        public final String name;
        public final File file; // null = wbudowany
        final Identifier full, thumb;
        volatile boolean cube, fullReady, thumbReady, failed;
        private boolean fullAsked, thumbAsked;
        private RenderType type;

        Sky(String name, File file, int nr) {
            this.name = name;
            this.file = file;
            this.full = Tex.id("dynamic/sky_" + nr);
            this.thumb = Tex.id("dynamic/sky_thumb_" + nr);
        }

        private BufferedImage read() throws Exception {
            BufferedImage img;
            if (file != null) {
                img = ImageIO.read(file);
            } else {
                try (InputStream in = SkyboxManager.class.getResourceAsStream(
                        "/assets/skip-client/textures/sky/" + name.toLowerCase(Locale.ROOT) + ".jpg")) {
                    img = ImageIO.read(in);
                }
            }
            if (img == null) throw new IllegalArgumentException("to nie jest PNG ani JPG");
            return img;
        }

        public Identifier thumb() {
            if (!thumbAsked) {
                thumbAsked = true;
                Tex.IO.execute(() -> {
                    try {
                        Tex.upload(thumb, Tex.scale(read(), 256, 128, false), () -> thumbReady = true);
                    } catch (Exception e) {
                        failed = true;
                    }
                });
            }
            return thumbReady ? thumb : null;
        }

        public boolean failed() { return failed; }

        private boolean ready() {
            if (!fullAsked) {
                fullAsked = true;
                Tex.IO.execute(() -> {
                    try {
                        BufferedImage img = read();
                        double ratio = (double) img.getWidth() / img.getHeight();
                        cube = Math.abs(ratio - 1.5) < 0.02;
                        // karty graficzne maja limit rozmiaru tekstury
                        if (img.getWidth() > 8192) img = Tex.scale(img, 8192, (int) Math.round(8192 / ratio), false);
                        Tex.upload(full, img, () -> fullReady = true);
                    } catch (Exception e) {
                        failed = true;
                        System.out.println("[Skip Client] Skybox " + name + ": " + e);
                    }
                });
            }
            return fullReady;
        }

        private RenderType type() {
            if (type == null) {
                type = RenderType.create("skip_client_sky", RenderSetup.builder(RenderPipelines.END_SKY)
                        .withTexture("Sampler0", full, () -> RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR))
                        .createRenderSetup());
            }
            return type;
        }
    }

    public static String selected = "Galaxy";
    public static boolean enabled = false;
    public static float brightness = 1f, speed = 0.5f;
    public static final List<Sky> SKIES = new ArrayList<>();
    private static int counter = 0;
    private static float angle = 0;
    private static long last = 0;

    static {
        for (String s : new String[]{"Galaxy", "Aurora", "Sunset"}) SKIES.add(new Sky(s, null, counter++));
    }

    public static File dir() { return Files2.dir("skybox"); }

    public static void rescan() {
        File[] files = dir().listFiles((d, n) -> n.toLowerCase(Locale.ROOT).matches(".*\\.(png|jpe?g)"));
        List<File> now = files == null ? List.of() : Arrays.asList(files);
        SKIES.removeIf(s -> s.file != null && !now.contains(s.file));
        for (File f : now) {
            if (SKIES.stream().noneMatch(s -> f.equals(s.file))) SKIES.add(new Sky(f.getName(), f, counter++));
        }
    }

    /** Wybrane niebo jako obrazek 2:1 na ekran startowy. Dla skyboxow 6-sciennych wbudowana zorza. null, dopoki sie wczytuje. */
    public static Identifier panorama() {
        for (Sky s : SKIES) if (s.name.equals(selected) && s.ready() && !s.cube) return s.full;
        for (Sky s : SKIES) if (s.name.equals(selected) && (s.cube || s.failed)) return SKIES.get(1).ready() ? SKIES.get(1).full : null;
        return null;
    }

    private static Sky current() {
        for (Sky s : SKIES) if (s.name.equals(selected)) return s;
        return null;
    }

    /** Czy zastepujemy teraz niebo z gry. Dopoki tekstura sie laduje, zostaje zwykle. */
    public static boolean active() {
        if (!enabled) return false;
        Sky s = current();
        return s != null && s.ready();
    }

    public static void render() {
        Sky s = current();
        if (s == null) return;
        long now = System.nanoTime();
        if (last != 0) angle = (angle + (now - last) / 1e9f * speed) % 360f;
        last = now;
        int c = Math.round(255 * brightness);
        int color = 0xFF000000 | c << 16 | c << 8 | c;
        Matrix4f m = new Matrix4f().rotateY((float) Math.toRadians(angle));
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        if (s.cube) cube(b, m, color); else sphere(b, m, color);
        s.type().draw(b.buildOrThrow());
    }

    static void sphere(VertexConsumer b, Matrix4f m, int color) {
        int cols = 48, rows = 24;
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                float u0 = c / (float) cols, u1 = (c + 1) / (float) cols, v0 = r / (float) rows, v1 = (r + 1) / (float) rows;
                point(b, m, u0, v0, color);
                point(b, m, u0, v1, color);
                point(b, m, u1, v1, color);
                point(b, m, u1, v0, color);
            }
        }
    }

    private static void point(VertexConsumer b, Matrix4f m, float u, float v, int color) {
        double phi = u * 2 * Math.PI, theta = v * Math.PI;
        float x = (float) (Math.sin(theta) * Math.sin(phi)), y = (float) Math.cos(theta), z = (float) (-Math.sin(theta) * Math.cos(phi));
        b.addVertex(m, x * 100, y * 100, z * 100).setUv(u, v).setColor(color);
    }

    /** Uklad 3x2 jak w paczkach zasobow do OptiFine. */
    static void cube(VertexConsumer b, Matrix4f base, int color) {
        float q = (float) (Math.PI / 2);
        Matrix4f m = new Matrix4f(base).rotateX(q).rotateZ(-q);
        face(b, m, 4, color);
        face(b, new Matrix4f(m).rotateX(q), 1, color);
        face(b, new Matrix4f(m).rotateX(-q), 0, color);
        m.rotateZ(q);
        face(b, m, 5, color);
        m.rotateZ(q);
        face(b, m, 2, color);
        m.rotateZ(q);
        face(b, m, 3, color);
    }

    private static void face(VertexConsumer b, Matrix4f m, int tile, int color) {
        float e = 0.0006f; // zeby na krawedziach nie bylo widac sasiedniej sciany
        float u0 = tile % 3 / 3f + e, v0 = tile / 3 / 2f + e, u1 = u0 + 1 / 3f - 2 * e, v1 = v0 + 0.5f - 2 * e;
        b.addVertex(m, -100, -100, -100).setUv(u0, v0).setColor(color);
        b.addVertex(m, -100, -100, 100).setUv(u0, v1).setColor(color);
        b.addVertex(m, 100, -100, 100).setUv(u1, v1).setColor(color);
        b.addVertex(m, 100, -100, -100).setUv(u1, v0).setColor(color);
    }
}
