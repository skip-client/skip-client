package com.skipclient.client.gui;

import com.skipclient.client.mc.GuiGraphics;
import com.skipclient.client.mc.NativeImage;
import com.skipclient.client.mc.Textures;
import com.skipclient.client.util.Tex;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.function.IntUnaryOperator;

/** Gladka czcionka z pliku TTF, narysowana litera po literze w dokladnie takiej wielkosci, w jakiej trafia na ekran. */
final class SmoothFont {
    /** Wysokosc liter w pikselach interfejsu i miejsce, na ktorym stoja, takie same jak w nowych wersjach. */
    private static final float SIZE = 10, BASE = 7;
    private static final int PAGE = 512;
    private static final FontRenderContext CONTEXT = new FontRenderContext(null, true, true);
    private static final Map<String, Font> FILES = new HashMap<>();
    private static int pages = 0;

    /** Miejsce na stronie, przesuniecie i szerokosc w pikselach ekranu. w = 0: nic do narysowania (spacja). */
    private record Glyph(Identifier page, int u, int v, int w, int h, int dx, int dy, float advance) {}

    private final int scale;
    private final Font font, spare;
    private final Map<Character, Glyph> glyphs = new HashMap<>();
    private Identifier page;
    private int penX = 0, penY = 0, row = 0;

    SmoothFont(String file, int scale) {
        this.scale = scale;
        font = FILES.computeIfAbsent(file, SmoothFont::read).deriveFont(SIZE * scale);
        spare = new Font(Font.SANS_SERIF, Font.PLAIN, 1).deriveFont(SIZE * scale * 0.9f); // znaki, ktorych Rubik nie ma, np. chinskie
    }

    private static Font read(String file) {
        try (InputStream in = SmoothFont.class.getResourceAsStream("/assets/skip-client/font/" + file + ".ttf")) {
            return Font.createFont(Font.TRUETYPE_FONT, in);
        } catch (Exception e) {
            System.out.println("[Skip Client] Czcionka " + file + ": " + e);
            return new Font(Font.SANS_SERIF, Font.PLAIN, 1);
        }
    }

    private Glyph glyph(char c) {
        Glyph g = glyphs.get(c);
        if (g == null) glyphs.put(c, g = make(c));
        return g;
    }

    private Glyph make(char c) {
        GlyphVector v = (font.canDisplay(c) ? font : spare).createGlyphVector(CONTEXT, new char[]{c});
        float advance = v.getGlyphMetrics(0).getAdvanceX();
        Rectangle2D b = v.getVisualBounds();
        if (b.isEmpty()) return new Glyph(null, 0, 0, 0, 0, 0, 0, advance);
        int x0 = (int) Math.floor(b.getMinX()) - 1, y0 = (int) Math.floor(b.getMinY()) - 1, w = (int) Math.ceil(b.getMaxX()) + 1 - x0, h = (int) Math.ceil(b.getMaxY()) + 1 - y0;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setColor(Color.WHITE);
        g.fill(v.getOutline(-x0, -y0));
        g.dispose();
        int[] px = img.getRGB(0, 0, w, h, null, 0, w);
        for (int i = 0; i < px.length; i++) px[i] |= 0xFFFFFF; // sama przezroczystosc, bez ciemnych brzegow
        if (page == null || penX + w > PAGE) {
            penX = 0;
            penY += row;
            row = 0;
        }
        if (page == null || penY + h > PAGE) {
            page = Tex.id("dynamic/font_" + pages++);
            Textures.register(page, Textures.image(new int[PAGE * PAGE], PAGE, PAGE), false);
            penX = penY = row = 0;
        }
        Textures.part(MinecraftClient.getInstance().getTextureManager().getTexture(page).getGlId(), penX, penY, new NativeImage(px, w, h));
        Glyph out = new Glyph(page, penX, penY, w, h, x0, y0, advance);
        penX += w + 1;
        row = Math.max(row, h + 1);
        return out;
    }

    float width(String s) {
        float w = 0;
        for (int i = 0; i < s.length(); i++) w += glyph(s.charAt(i)).advance;
        return w / scale;
    }

    /** argb dostaje numer litery. */
    void draw(GuiGraphics g, String s, float x, float y, IntUnaryOperator argb, boolean shadow) {
        for (int i = 0; i < s.length(); i++) glyph(s.charAt(i)); // najpierw brakujace litery, bo wgrywanie w trakcie rysowania psuje obraz
        if (shadow) pass(g, s, x + 1, y + 1, i -> argb.applyAsInt(i) >> 2 & 0x3F3F3F | argb.applyAsInt(i) & 0xFF000000);
        pass(g, s, x, y, argb);
    }

    private void pass(GuiGraphics g, String s, float x, float y, IntUnaryOperator argb) {
        Identifier now = null;
        float pen = x * scale;
        int base = Math.round((y + BASE) * scale);
        for (int i = 0; i < s.length(); i++) {
            Glyph c = glyph(s.charAt(i));
            if (c.w > 0) {
                if (c.page != now) {
                    if (now != null) g.end();
                    now = c.page;
                    MinecraftClient.getInstance().getTextureManager().bindTexture(now);
                    g.begin();
                }
                float x0 = Math.round(pen) + c.dx, y0 = base + c.dy; // rowno z pikselami ekranu, dzieki temu litery sa ostre
                g.quad(x0 / scale, y0 / scale, (x0 + c.w) / scale, (y0 + c.h) / scale, c.u / (float) PAGE, c.v / (float) PAGE, (c.u + c.w) / (float) PAGE, (c.v + c.h) / (float) PAGE, argb.applyAsInt(i));
            }
            pen += c.advance;
        }
        if (now != null) g.end();
    }
}
