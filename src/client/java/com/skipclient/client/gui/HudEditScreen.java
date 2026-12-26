package com.skipclient.client.gui;

import com.skipclient.client.SkipClientClient;
import com.skipclient.client.Theme;
import com.skipclient.client.mc.SkipScreen;
import com.skipclient.client.module.HudWidget;
import com.skipclient.client.module.Module;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;

/** Przeciaganie elementow HUD-u. Kolko myszy zmienia rozmiar, elementy przyklejaja sie do srodka i krawedzi. */
public class HudEditScreen extends SkipScreen {
    private static final int SNAP = 5;
    private HudWidget drag;
    private double offX, offY;
    private boolean guideX, guideY;

    public HudEditScreen() { super("Edit HUD"); }

    private List<HudWidget> widgets() {
        List<HudWidget> l = new ArrayList<>();
        for (Module m : SkipClientClient.MODULES.getModules()) if (m.isEnabled() && m instanceof HudWidget w) l.add(w);
        return l;
    }

    private HudWidget at(double x, double y) {
        List<HudWidget> l = widgets();
        for (int i = l.size() - 1; i >= 0; i--) {
            HudWidget w = l.get(i);
            if (Draw.in(x, y, w.boxX(), w.boxY(), w.boxW(), w.boxH())) return w;
        }
        return null;
    }

    @Override
    protected boolean backdrop(GuiGraphics g) {
        g.fill(0, 0, width, height, 0x50000000);
        return true;
    }

    @Override
    protected void draw(GuiGraphics g, int mx, int my) {
        int a = 0xFF000000 | Theme.a();
        if (drag != null && guideX) g.fill(width / 2, 0, width / 2 + 1, height, a);
        if (drag != null && guideY) g.fill(0, height / 2, width, height / 2 + 1, a);
        HudWidget hot = drag != null ? drag : at(mx, my);
        for (HudWidget w : widgets()) {
            int x = w.boxX(), y = w.boxY(), bw = w.boxW(), bh = w.boxH(), c = w == hot ? a : 0x60FFFFFF;
            if (w == hot) g.fill(x, y, x + bw, y + bh, Draw.alpha(Theme.a(), 0.18f));
            g.fill(x, y, x + bw, y + 1, c);
            g.fill(x, y + bh - 1, x + bw, y + bh, c);
            g.fill(x, y, x + 1, y + bh, c);
            g.fill(x + bw - 1, y, x + bw, y + bh, c);
        }
        String help = hot == null ? "Drag = move   Scroll = size   Esc = save" : hot.name + "  " + hot.scale.display();
        int w = Fonts.width(help) + 20, x = (width - w) / 2, y = height / 2 - 34;
        Draw.card(g, x, y, w, 20, 8, a, 0xF012121C);
        Fonts.draw(g, help, x + 10, y + 6, 0xFFFFFFFF, false);
    }

    @Override
    protected boolean press(double mx, double my, int button) {
        drag = button == 0 ? at(mx, my) : null;
        if (drag == null) return false;
        offX = mx - drag.boxX();
        offY = my - drag.boxY();
        return true;
    }

    @Override
    protected boolean drag(double mx, double my) {
        if (drag == null) return false;
        double x = mx - offX, y = my - offY, cx = (width - drag.boxW()) / 2.0, cy = (height - drag.boxH()) / 2.0;
        guideX = Math.abs(x - cx) < SNAP;
        guideY = Math.abs(y - cy) < SNAP;
        drag.moveTo(guideX ? cx : snap(x, width - drag.boxW()), guideY ? cy : snap(y, height - drag.boxH()));
        return true;
    }

    private static double snap(double v, int max) { return v < SNAP ? 0 : v > max - SNAP ? max : v; }

    @Override
    protected boolean release() {
        drag = null;
        return false;
    }

    @Override
    protected boolean wheel(double mx, double my, double by) {
        HudWidget w = at(mx, my);
        if (w != null) w.scale.set(w.scale.value + by * 0.05);
        return true;
    }
}
