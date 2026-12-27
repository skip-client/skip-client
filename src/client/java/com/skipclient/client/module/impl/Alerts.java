package com.skipclient.client.module.impl;

import com.skipclient.client.Lang;
import com.skipclient.client.gui.Draw;
import com.skipclient.client.gui.Fonts;
import net.minecraft.client.gui.GuiGraphics;

/** Duzy napis nad celownikiem na dwie sekundy. */
public class Alerts {
    private static String text = "";
    private static int color = 0xFFFFFF;
    private static long born = 0;

    public static void show(String s, int rgb) {
        text = Lang.t(s);
        color = rgb;
        born = com.skipclient.client.util.Zegar.ms();
    }

    public static void render(GuiGraphics g) {
        long age = com.skipclient.client.util.Zegar.ms() - born;
        if (age > 2000 || text.isEmpty()) return;
        float in = Math.min(1, age / 200f), a = Math.min(in, (2000 - age) / 400f), s = 1.6f + 0.5f * (1 - in);
        g.pose().pushMatrix();
        g.pose().translate(g.guiWidth() / 2f, g.guiHeight() * 0.36f);
        g.pose().scale(s, s);
        Fonts.zoom(1.6f);
        Fonts.draw(g, text, -Fonts.width(text) / 2, -4, Draw.alpha(color, Math.max(0.05f, a)), true);
        Fonts.zoom(1);
        g.pose().popMatrix();
    }
}
