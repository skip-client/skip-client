package com.skipclient.client.gui;

import com.skipclient.client.module.impl.Visuals;
import com.skipclient.client.util.Tex;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;

import java.util.function.IntUnaryOperator;

/** Caly tekst moda. Gladka czcionka (Rubik) ma osobny plik na kazda skale, dzieki temu jest ostra. */
public final class Fonts {
    private static final int[] LOGO_SIZES = {4, 6, 8, 10, 12, 16};
    private static final FontDescription[] UI = new FontDescription[9], LOGO = new FontDescription[LOGO_SIZES.length];
    private static float zoom = 1;

    static {
        for (int i = 1; i < UI.length; i++) UI[i] = new FontDescription.Resource(Tex.id("ui_" + i));
        for (int i = 0; i < LOGO.length; i++) LOGO[i] = new FontDescription.Resource(Tex.id("logo_" + LOGO_SIZES[i]));
    }

    private Fonts() {}

    private static boolean smooth() { return Visuals.MenuStyle.smoothFont(); }

    /** Tekst rysowany w powiekszeniu, np. element HUD-u ze skala 1,5. Po rysowaniu trzeba wrocic do 1. */
    public static void zoom(float z) { zoom = z; }

    private static FontDescription ui() {
        float k = (float) Minecraft.getInstance().getWindow().getGuiScale() * zoom;
        return UI[Math.max(1, Math.min(UI.length - 1, Math.round(k)))];
    }

    private static FontDescription big(float z) {
        float k = (float) Minecraft.getInstance().getWindow().getGuiScale() * z;
        int best = 0;
        for (int i = 1; i < LOGO.length; i++) if (Math.abs(LOGO_SIZES[i] - k) < Math.abs(LOGO_SIZES[best] - k)) best = i;
        return LOGO[best];
    }

    private static Component of(String s) {
        FontDescription f = ui();
        return Component.literal(s).withStyle(st -> st.withFont(f));
    }

    public static int width(String s) {
        var font = Minecraft.getInstance().font;
        return smooth() ? font.width(of(s)) : font.width(s);
    }

    public static void draw(GuiGraphics g, String s, int x, int y, int color, boolean shadow) {
        var font = Minecraft.getInstance().font;
        if (smooth()) g.drawString(font, of(s), x, y, color, shadow); else g.drawString(font, s, x, y, color, shadow);
    }

    /** Kazda litera w swoim kolorze (rgb), przezroczystosc wspolna. */
    public static void letters(GuiGraphics g, String s, int x, int y, IntUnaryOperator rgb, float alpha, boolean shadow) {
        g.drawString(Minecraft.getInstance().font, colored(s, smooth() ? ui() : null, rgb), x, y, Draw.alpha(0xFFFFFF, alpha), shadow);
    }

    /** Duzy, gruby napis na srodku punktu 0,0. z = o ile powiekszony jest rysunek. */
    public static void logo(GuiGraphics g, String s, float z, IntUnaryOperator rgb, float alpha) {
        var font = Minecraft.getInstance().font;
        Component c = colored(s, smooth() ? big(z) : null, rgb);
        g.drawString(font, c, -font.width(c) / 2, 0, Draw.alpha(0xFFFFFF, alpha), !smooth());
    }

    private static Component colored(String s, FontDescription f, IntUnaryOperator rgb) {
        MutableComponent all = Component.empty();
        for (int i = 0; i < s.length(); i++) {
            int c = rgb.applyAsInt(i) & 0xFFFFFF;
            all.append(Component.literal(s.substring(i, i + 1)).withStyle(st -> (f == null ? st : st.withFont(f)).withColor(c)));
        }
        return all;
    }
}
