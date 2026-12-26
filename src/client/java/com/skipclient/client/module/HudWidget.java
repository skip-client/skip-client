package com.skipclient.client.module;

import com.skipclient.client.SkipClientClient;
import com.skipclient.client.gui.Fonts;
import com.skipclient.client.gui.HudEditScreen;
import net.minecraft.client.Minecraft;
import com.skipclient.client.mc.Game;
import com.skipclient.client.module.impl.HudStyle;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;

/** Element HUD-u, ktory da sie przeciagac. Pozycja w procentach, wiec przezywa zmiane skali GUI i okna. */
public abstract class HudWidget extends Module {
    protected static final Minecraft MC = Minecraft.getInstance();
    public final Setting.Slider posX, posY;
    public final Setting.Slider scale = add(new Setting.Slider("Scale", 0.5, 2.0, 0.05, 1.0, "x"));
    protected final Setting.Bool background = add(new Setting.Bool("Background", true));

    private final double homeX, homeY;

    protected HudWidget(String name, String description, double x, double y) {
        super(name, Category.HUD, description);
        listed = false;
        homeX = x;
        homeY = y;
        posX = add(new Setting.Slider("Position X", 0, 100, 0.01, x, "%"));
        posY = add(new Setting.Slider("Position Y", 0, 100, 0.01, y, "%"));
    }

    public abstract int width();
    public abstract int height();
    protected abstract void draw(GuiGraphics g);

    /** Przy szukaniu miejsca schowane elementy podaja taki rozmiar, jaki beda miec po pokazaniu. */
    private static boolean measuring = false;

    protected boolean editing() { return measuring || Game.screen() instanceof HudEditScreen; }

    public int boxW() { return Math.round((width() + 8) * scale.getf()); }
    public int boxH() { return Math.round((height() + 6) * scale.getf()); }
    public int boxX() { return (int) Math.round(posX.value / 100 * Math.max(0, MC.getWindow().getGuiScaledWidth() - boxW())); }
    public int boxY() { return (int) Math.round(posY.value / 100 * Math.max(0, MC.getWindow().getGuiScaledHeight() - boxH())); }

    public void moveTo(double x, double y) {
        posX.set(100.0 * x / Math.max(1, MC.getWindow().getGuiScaledWidth() - boxW()));
        posY.set(100.0 * y / Math.max(1, MC.getWindow().getGuiScaledHeight() - boxH()));
    }

    /** Prostokat na ekranie. */
    private int[] rect() { return new int[]{boxX(), boxY(), width() <= 0 ? 70 : boxW(), width() <= 0 ? 14 : boxH()}; }

    private static boolean free(int x, int y, int w, int h, List<int[]> taken) {
        for (int[] t : taken) if (x < t[0] + t[2] && t[0] < x + w && y < t[1] + t[3] && t[1] < y + h) return false;
        return true;
    }

    /** Swiezo wlaczony element, ktory wchodzi na inny, sam znajduje najblizsze wolne miejsce. Przesunietych recznie nie rusza. */
    public void settle() {
        if (MC.player == null || Math.abs(posX.value - homeX) > 0.02 || Math.abs(posY.value - homeY) > 0.02) return;
        measuring = true;
        try {
            place();
        } finally {
            measuring = false;
        }
    }

    private void place() {
        int sw = MC.getWindow().getGuiScaledWidth(), sh = MC.getWindow().getGuiScaledHeight();
        List<int[]> taken = new ArrayList<>();
        taken.add(new int[]{sw / 2 - 14, sh / 2 - 14, 28, 28}); // celownik
        taken.add(new int[]{sw / 2 - 94, sh - 50, 188, 50}); // pasek przedmiotow, serca i glod
        for (Module m : SkipClientClient.MODULES.getModules()) if (m != this && m.isEnabled() && m instanceof HudWidget o) taken.add(o.rect());
        int[] me = rect(), best = null;
        if (free(me[0], me[1], me[2], me[3], taken)) return;
        long near = Long.MAX_VALUE;
        for (int y = 2; y + me[3] <= sh - 2; y += 3) for (int x = 2; x + me[2] <= sw - 2; x += 3) {
            long dx = x - me[0], dy = y - me[1], d = dx * dx + dy * dy;
            if (d >= near || !free(x - 1, y - 1, me[2] + 2, me[3] + 2, taken)) continue;
            near = d;
            best = new int[]{x, y};
        }
        if (best != null) moveTo(best[0], best[1]);
    }

    @Override
    public void onRender(GuiGraphics g) {
        if (MC.player == null || Game.hudHidden()) return;
        int w = width(), h = height();
        if (w <= 0 || h <= 0) return;
        g.pose().pushMatrix();
        g.pose().translate(boxX(), boxY());
        g.pose().scale(scale.getf(), scale.getf());
        Fonts.zoom(scale.getf());
        if (background.value) HudStyle.box(g, w + 8, h + 6);
        g.pose().translate(4, 3);
        try {
            draw(g);
        } finally {
            Fonts.zoom(1);
        }
        g.pose().popMatrix();
    }
}
