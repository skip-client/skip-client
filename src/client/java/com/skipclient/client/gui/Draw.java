package com.skipclient.client.gui;

import com.skipclient.client.Theme;
import com.skipclient.client.util.Tex;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

public class Draw {
    private static final Identifier GLOW = Tex.id("textures/gui/glow.png");
    private static final Identifier DOT = Tex.id("textures/gui/dot.png");
    private static final Identifier RING = Tex.id("textures/gui/ring.png");
    private static final Identifier VINYL = Tex.id("textures/gui/vinyl.png");
    private static long last = 0;
    private static float dt = 0;

    /** Raz na klatke. */
    public static void frame() {
        long now = com.skipclient.client.util.Zegar.ns();
        if (now - last < 100_000) return; // HUD i menu w tej samej klatce
        dt = Math.min(0.1f, (now - last) / 1e9f);
        last = now;
    }

    public static float ease(float v, float target, float speed) { return ease(v, target, speed, dt); }

    /** Tak samo szybkie przy 60 i przy 500 FPS. */
    public static float ease(float v, float target, float speed, float dt) {
        v += (target - v) * (1 - (float) Math.exp(-speed * dt));
        return Math.abs(target - v) < 0.001f ? target : v;
    }

    public static int alpha(int rgb, float a) { return Math.round(255 * Math.max(0, Math.min(1, a))) << 24 | (rgb & 0xFFFFFF); }

    /** Cala tekstura rozciagnieta na prostokat, zabarwiona kolorem ARGB. */
    public static void tex(GuiGraphics g, Identifier id, int x, int y, int w, int h, int argb) {
        g.blit(RenderPipelines.GUI_TEXTURED, id, x, y, 0f, 0f, w, h, 256, 256, 256, 256, argb);
    }

    public static void icon(GuiGraphics g, String name, int cx, int cy, int size, int argb) {
        tex(g, Tex.id("textures/gui/" + name + ".png"), cx - size / 2, cy - size / 2, size, size, argb);
    }

    public static void glow(GuiGraphics g, int cx, int cy, int r, int rgb, float a) {
        tex(g, GLOW, cx - r, cy - r, r * 2, r * 2, alpha(rgb, a));
    }

    /** Zaokraglony prostokat z wygladzonymi rogami. */
    public static void round(GuiGraphics g, int x, int y, int w, int h, int r, int argb) {
        r = Math.min(r, Math.min(w, h) / 2);
        if (w <= 0 || h <= 0 || (argb >>> 24) == 0) return;
        g.fill(x + r, y, x + w - r, y + h, argb);
        if (r <= 0) return;
        g.fill(x, y + r, x + r, y + h - r, argb);
        g.fill(x + w - r, y + r, x + w, y + h - r, argb);
        corners(g, DOT, x, y, w, h, r, argb);
    }

    /** Sama krawedz grubosci 1 px. Tekstura jest zrobiona pod promien 13. */
    public static void ring(GuiGraphics g, int x, int y, int w, int h, int argb) {
        int r = 13;
        g.fill(x + r, y, x + w - r, y + 1, argb);
        g.fill(x + r, y + h - 1, x + w - r, y + h, argb);
        g.fill(x, y + r, x + 1, y + h - r, argb);
        g.fill(x + w - 1, y + r, x + w, y + h - r, argb);
        corners(g, RING, x, y, w, h, r, argb);
    }

    private static void corners(GuiGraphics g, Identifier tex, int x, int y, int w, int h, int r, int argb) {
        corner(g, tex, x, y, r, 0, 0, argb);
        corner(g, tex, x + w - r, y, r, 128, 0, argb);
        corner(g, tex, x, y + h - r, r, 0, 128, argb);
        corner(g, tex, x + w - r, y + h - r, r, 128, 128, argb);
    }

    private static void corner(GuiGraphics g, Identifier tex, int x, int y, int r, int u, int v, int argb) {
        g.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, (float) u, (float) v, r, r, 128, 128, 256, 256, argb);
    }

    /** Ramka: wiekszy prostokat pod spodem robi krawedz. */
    public static void card(GuiGraphics g, int x, int y, int w, int h, int r, int border, int fill) {
        round(g, x, y, w, h, r, border);
        round(g, x + 1, y + 1, w - 2, h - 2, r - 1, fill);
    }

    /** Pasek postepu w gradiencie motywu. */
    public static void bar(GuiGraphics g, int x, int y, int w, int h, float frac) {
        round(g, x, y, w, h, h / 2, 0x40FFFFFF);
        int fw = Math.round(w * Math.max(0, Math.min(1, frac)));
        if (fw < h) return;
        int parts = Math.min(24, fw);
        for (int i = 0; i < parts; i++) {
            int a = x + fw * i / parts, b = x + fw * (i + 1) / parts;
            g.fill(a, y, b, y + h, 0xFF000000 | Theme.mix((a - x) / (float) w));
        }
    }

    public static void toggle(GuiGraphics g, int x, int y, float on) {
        round(g, x, y, 22, 12, 6, 0xFF000000 | Theme.lerp(0x34343F, Theme.a(), on));
        round(g, x + 2 + Math.round(10 * on), y + 2, 8, 8, 4, 0xFFFFFFFF);
    }

    /** Krecaca sie plyta, w srodku okladka (moze byc null). */
    public static void disc(GuiGraphics g, int cx, int cy, int r, float angle, Identifier cover) {
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().rotate(angle);
        tex(g, VINYL, -r, -r, 2 * r, 2 * r, 0xFFFFFFFF);
        int c = Math.round(r * 0.66f);
        if (cover != null) tex(g, cover, -c, -c, 2 * c, 2 * c, 0xFFFFFFFF);
        else tex(g, DOT, -c / 2, -c / 2, c, c, 0xFF000000 | Theme.a());
        int hole = Math.max(1, r / 12);
        tex(g, DOT, -hole, -hole, 2 * hole, 2 * hole, 0xFF0B0B12);
        g.pose().popMatrix();
    }

    public static String fit(String s, int w) {
        if (Fonts.width(s) <= w) return s;
        while (!s.isEmpty() && Fonts.width(s + "...") > w) s = s.substring(0, s.length() - 1);
        return s + "...";
    }

    public static boolean in(double mx, double my, int x, int y, int w, int h) { return mx >= x && mx < x + w && my >= y && my < y + h; }
}
