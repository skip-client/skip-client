package com.skipclient.client.gui;

import com.skipclient.client.mc.GuiGraphics;
import com.skipclient.client.mc.Minecraft;
import com.skipclient.client.module.impl.Visuals;
import net.minecraft.client.MinecraftClient;

import java.util.function.IntUnaryOperator;

/** Caly tekst moda. Gladka czcionka (Rubik) ma osobny komplet liter na kazda skale, dzieki temu jest ostra. */
public final class Fonts {
    private static final int[] LOGO_SIZES = {4, 6, 8, 10, 12, 16};
    private static final SmoothFont[] UI = new SmoothFont[9], LOGO = new SmoothFont[LOGO_SIZES.length];
    private static float zoom = 1;

    private Fonts() {}

    private static boolean smooth() { return Visuals.MenuStyle.smoothFont(); }

    /** Tekst rysowany w powiekszeniu, np. element HUD-u ze skala 1,5. Po rysowaniu trzeba wrocic do 1. */
    public static void zoom(float z) { zoom = z; }

    private static SmoothFont ui() {
        float k = (float) Minecraft.getInstance().getWindow().getGuiScale() * zoom;
        int i = Math.max(1, Math.min(UI.length - 1, Math.round(k)));
        return UI[i] == null ? UI[i] = new SmoothFont("ui", i) : UI[i];
    }

    private static SmoothFont big(float z) {
        float k = (float) Minecraft.getInstance().getWindow().getGuiScale() * z;
        int best = 0;
        for (int i = 1; i < LOGO.length; i++) if (Math.abs(LOGO_SIZES[i] - k) < Math.abs(LOGO_SIZES[best] - k)) best = i;
        return LOGO[best] == null ? LOGO[best] = new SmoothFont("logo", LOGO_SIZES[best]) : LOGO[best];
    }

    private static int pixel(String s) { return MinecraftClient.getInstance().textRenderer.getStringWidth(s); }

    public static int width(String s) { return smooth() ? (int) Math.ceil(ui().width(s)) : pixel(s); }

    public static void draw(GuiGraphics g, String s, int x, int y, int color, boolean shadow) {
        if (color >>> 26 == 0) return;
        if (smooth()) ui().draw(g, s, x, y, i -> color, shadow); else g.drawString(null, s, x, y, color, shadow);
    }

    /** Kazda litera w swoim kolorze (rgb), przezroczystosc wspolna. */
    public static void letters(GuiGraphics g, String s, int x, int y, IntUnaryOperator rgb, float alpha, boolean shadow) {
        if (alpha < 0.02f) return;
        if (smooth()) ui().draw(g, s, x, y, i -> Draw.alpha(rgb.applyAsInt(i), alpha), shadow); else pixels(g, s, x, y, rgb, alpha, shadow);
    }

    /** Duzy, gruby napis na srodku punktu 0,0. z = o ile powiekszony jest rysunek. */
    public static void logo(GuiGraphics g, String s, float z, IntUnaryOperator rgb, float alpha) {
        if (alpha < 0.02f) return;
        if (smooth()) {
            SmoothFont f = big(z);
            f.draw(g, s, -(int) Math.ceil(f.width(s)) / 2, 0, i -> Draw.alpha(rgb.applyAsInt(i), alpha), false);
        } else pixels(g, s, -pixel(s) / 2, 0, rgb, alpha, true);
    }

    private static void pixels(GuiGraphics g, String s, int x, int y, IntUnaryOperator rgb, float alpha, boolean shadow) {
        for (int i = 0; i < s.length(); i++) {
            String c = s.substring(i, i + 1);
            g.drawString(null, c, x, y, Draw.alpha(rgb.applyAsInt(i), alpha), shadow);
            x += pixel(c);
        }
    }
}
