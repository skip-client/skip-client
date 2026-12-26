package com.skipclient.client.module.impl;

import com.skipclient.client.Theme;
import com.skipclient.client.gui.Draw;
import com.skipclient.client.module.Module;
import com.skipclient.client.module.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** Wspolny wyglad wszystkich elementow HUD-u. Wylaczony = domyslny. */
public class HudStyle extends Module {
    private static HudStyle self;

    private final Setting.Mode color = add(new Setting.Mode("Text Color", 2, "White", "Theme", "Gradient", "Rainbow"));
    private final Setting.Bool shadow = add(new Setting.Bool("Text Shadow", true));
    private final Setting.Slider opacity = add(new Setting.Slider("Background", 0, 100, 5, 55, "%"));
    private final Setting.Slider radius = add(new Setting.Slider("Corner Radius", 0, 8, 1, 4, " px"));
    private final Setting.Bool border = add(new Setting.Bool("Border", false));
    private final Setting.Bool line = add(new Setting.Bool("Accent Line", false));

    public HudStyle() {
        super("HUD Style", Category.HUD, "Kolor tekstu, tło, rogi i ramki");
        listed = false;
        self = this;
    }

    private static boolean on() { return self != null && self.isEnabled(); }

    public static void box(GuiGraphics g, int w, int h) {
        if (!on()) {
            Draw.round(g, 0, 0, w, h, 4, 0x8C0B0B12);
            return;
        }
        int r = self.radius.geti(), bg = Draw.alpha(0x0B0B12, self.opacity.getf() / 100);
        if (self.border.value) Draw.round(g, -1, -1, w + 2, h + 2, r + 1, Draw.alpha(Theme.a(), 0.8f));
        Draw.round(g, 0, 0, w, h, r, self.border.value ? bg | 0xD0000000 : bg);
        if (self.line.value) for (int i = 0; i < h - 4; i++) g.fill(0, 2 + i, 2, 3 + i, 0xFF000000 | Theme.mix(i / (float) h));
    }

    public static void text(GuiGraphics g, String s, int x, int y) {
        var font = Minecraft.getInstance().font;
        String mode = on() ? self.color.get() : "White";
        boolean sh = !on() || self.shadow.value;
        if (mode.equals("White") || mode.equals("Theme")) {
            g.drawString(font, s, x, y, 0xFF000000 | (mode.equals("White") ? 0xFFFFFF : Theme.a()), sh);
            return;
        }
        float t = (System.currentTimeMillis() % 100000L) / 1000f;
        for (int i = 0; i < s.length(); i++) {
            String c = s.substring(i, i + 1);
            int col = mode.equals("Rainbow") ? Theme.hsv(t * 0.15f - i * 0.03f, 0.55f, 1) : Theme.mix((float) (0.5 + 0.5 * Math.sin(t * 2 - i * 0.35)));
            g.drawString(font, c, x, y, 0xFF000000 | col, sh);
            x += font.width(c);
        }
    }
}
