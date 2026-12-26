package com.skipclient.client.gui;

import com.skipclient.client.Config;
import com.skipclient.client.SkipClientClient;
import com.skipclient.client.Theme;
import com.skipclient.client.module.HudWidget;
import com.skipclient.client.module.Module;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Przeciaganie elementow HUD-u. Kolko myszy zmienia rozmiar, elementy przyklejaja sie do srodka i krawedzi. */
public class HudEditScreen extends Screen {
    private static final int SNAP = 5;
    private HudWidget drag;
    private double offX, offY;
    private boolean guideX, guideY;

    public HudEditScreen() { super(Component.literal("Edit HUD")); }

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

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float delta) { g.fill(0, 0, width, height, 0x50000000); }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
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
        int w = this.font.width(help) + 20, x = (width - w) / 2, y = height / 2 - 34;
        Draw.card(g, x, y, w, 20, 8, a, 0xF012121C);
        g.drawString(this.font, help, x + 10, y + 6, 0xFFFFFFFF, false);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
        drag = e.button() == 0 ? at(e.x(), e.y()) : null;
        if (drag == null) return super.mouseClicked(e, twice);
        offX = e.x() - drag.boxX();
        offY = e.y() - drag.boxY();
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (drag == null) return super.mouseDragged(e, dx, dy);
        double x = e.x() - offX, y = e.y() - offY, cx = (width - drag.boxW()) / 2.0, cy = (height - drag.boxH()) / 2.0;
        guideX = Math.abs(x - cx) < SNAP;
        guideY = Math.abs(y - cy) < SNAP;
        drag.moveTo(guideX ? cx : snap(x, width - drag.boxW()), guideY ? cy : snap(y, height - drag.boxH()));
        return true;
    }

    private static double snap(double v, int max) { return v < SNAP ? 0 : v > max - SNAP ? max : v; }

    @Override
    public boolean mouseReleased(MouseButtonEvent e) {
        drag = null;
        return super.mouseReleased(e);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        HudWidget w = at(mx, my);
        if (w != null) w.scale.set(w.scale.value + sy * 0.05);
        return true;
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void removed() { Config.save(); }
}
