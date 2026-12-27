package com.skipclient.client.gui;

import com.skipclient.client.Config;
import com.skipclient.client.Lang;
import com.skipclient.client.SkipClientClient;
import com.skipclient.client.Theme;
import com.skipclient.client.Via;
import com.skipclient.client.account.Accounts;
import com.skipclient.client.mc.Game;
import com.skipclient.client.mc.SkipScreen;
import com.skipclient.client.module.impl.Sounds;
import com.skipclient.client.music.Cover;
import com.skipclient.client.music.Media;
import com.skipclient.client.online.Online;
import com.skipclient.client.sky.SkyboxManager;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;

import static com.skipclient.client.Lang.t;

/** Wlasny ekran startowy: niebo ze Skyboxa plynie w tle, na nim aura i przyciski. */
public class MainMenuScreen extends SkipScreen {
    private record Hit(int x, int y, int w, int h, Runnable run) {}

    private static float spin = 0;
    private final List<Hit> hits = new ArrayList<>();
    private final float[] glow = new float[16];
    private float open = 0;
    private int mx, my, n;

    public MainMenuScreen() { super("Skip Client"); }

    @Override protected void opened() { SkyboxManager.rescan(); }
    @Override protected boolean escapes() { return false; }
    @Override protected boolean backdrop(GuiGraphics g) { return true; }

    private void button(GuiGraphics g, String label, int x, int y, int w, int h, boolean main, Runnable run) {
        int i = n++;
        boolean hover = Draw.in(mx, my, x, y, w, h);
        glow[i] = Draw.ease(glow[i], hover ? 1 : 0, 14);
        float v = glow[i];
        if (v > 0.02f) Draw.glow(g, x + w / 2, y + h / 2, Math.round(w * 0.62f), Theme.mix(0.4f), 0.30f * v * open);
        int fill = main ? Theme.lerp(Theme.a(), 0xFFFFFF, 0.12f * v) : Theme.lerp(0x12121C, Theme.a(), 0.10f + 0.28f * v);
        Draw.card(g, x, y, w, h, 8, Draw.alpha(main ? Theme.b() : Theme.a(), (0.35f + 0.55f * v) * open), Draw.alpha(fill, (main ? 0.95f : 0.80f) * open));
        String s = Draw.fit(label, w - 12);
        Fonts.draw(g, s, x + (w - Fonts.width(s)) / 2, y + (h - 8) / 2, Draw.alpha(0xFFFFFF, Math.max(0.05f, open)), false);
        hits.add(new Hit(x, y, w, h, run));
    }

    @Override
    protected void draw(GuiGraphics g, int mouseX, int mouseY) {
        Draw.frame();
        mx = mouseX;
        my = mouseY;
        n = 0;
        hits.clear();
        open = Draw.ease(open, 1, 5);
        int w = this.width, h = this.height;
        float time = com.skipclient.client.util.Zegar.ms() % 100000000L / 1000f, bass = Media.isPlaying() ? Media.bass() : 0;

        g.fill(0, 0, w, h, 0xFF07070D);
        var sky = SkyboxManager.panorama();
        if (sky != null) { // panorama 2:1 jedzie w bok i sklada sie sama ze soba
            int ph = Math.max(h, w / 2) + 40, pw = ph * 2, off = (int) (time * 5 % pw), py = -20 + Math.round((h / 2f - my) * 0.03f);
            for (int x = -off; x < w; x += pw) Draw.tex(g, sky, x, py - (ph - 40 - h) / 2, pw, ph, 0xFFFFFFFF);
        }
        g.fillGradient(0, 0, w, h, 0x50000008, 0xD0000008);
        for (int i = 0; i < 5; i++) {
            double px = 0.5 + 0.5 * Math.sin(time * (0.10 + i * 0.02) + i * 2.1), py = 0.5 + 0.5 * Math.cos(time * (0.09 + i * 0.025) + i * 1.4);
            Draw.glow(g, (int) (w * px), (int) (h * py), Math.round(w * (0.24f + 0.04f * (i % 3)) * (1 + bass * 0.25f)), Theme.mix(i / 4f), 0.26f * open);
        }

        int bw = Math.min(220, w - 40), bh = 22, gap = 6, x = (w - bw) / 2;
        String last = Config.lastServer();
        int rows = last.isEmpty() ? 4 : 5, y = Math.max(74, h / 2 - rows * (bh + gap) / 2 + 24);

        // logo
        float s = 3.2f + bass * 0.12f;
        String name = "SKIP CLIENT";
        g.pose().pushMatrix();
        g.pose().translate(w / 2f, y - 46 - (1 - open) * 12);
        g.pose().scale(s, s);
        Fonts.logo(g, name, s, i -> Theme.mix((float) (0.5 + 0.5 * Math.sin(time * 1.6 - i * 0.45))), Math.max(0.05f, open));
        g.pose().popMatrix();

        button(g, t("Singleplayer"), x, y, bw, bh, false, () -> Game.singleplayer(this));
        y += bh + gap;
        button(g, t("Multiplayer"), x, y, bw, bh, false, () -> Game.multiplayer(this));
        y += bh + gap;
        if (!last.isEmpty()) {
            button(g, t("Join %s", last), x, y, bw, bh, false, () -> Game.connect(this, last));
            y += bh + gap;
        }
        button(g, t("Skip Menu"), x, y, bw, bh, true, () -> Game.open(new ClickGuiScreen(this)));
        y += bh + gap;
        int half = (bw - gap) / 2;
        button(g, t("Options"), x, y, half, bh, false, () -> Game.options(this));
        button(g, t("Quit"), x + half + gap, y, bw - half - gap, bh, false, this.minecraft::stop);

        // rogi
        String lang = Lang.index == 0 ? "Auto" : Lang.NAMES[Lang.index], via = Via.installed() ? t("Version") + ": " + Via.version() : t("Other versions");
        int lw = Fonts.width(lang) + 16, vw = Fonts.width(via) + 16;
        button(g, lang, w - lw - 8, 8, lw, 18, false, () -> Lang.index = (Lang.index + 1) % Lang.CODES.length);
        if (Via.EXISTS) button(g, via, w - lw - vw - 14, 8, vw, 18, false, () -> Via.open(this));
        var me = Accounts.active();
        String nick = Draw.fit(me.name, 110);
        button(g, "", 8, 8, Fonts.width(nick) + 34, 22, false, () -> Game.open(ClickGuiScreen.accounts(this)));
        Game.face(g, me.skin(), 13, 12, 14);
        Fonts.draw(g, nick, 33, 15, Draw.alpha(0xFFFFFF, Math.max(0.05f, open)), false);
        String info = "Skip Client " + SkipClientClient.VERSION + "  -  Minecraft " + Game.VERSION;
        Fonts.draw(g, info, w - Fonts.width(info) - 8, h - 14, Draw.alpha(0xB8B8CC, 0.85f * open + 0.05f), false);
        if (Online.state() == Online.State.OK) {
            String on = t("%s playing on Skip Client", Online.count());
            Fonts.draw(g, on, w - Fonts.width(on) - 8, h - 26, Draw.alpha(0x7CFF9B, 0.9f * open + 0.05f), false);
        }
        if (Media.exists()) {
            if (Media.isPlaying()) spin += Math.min(0.1f, 1 / 60f);
            Draw.round(g, 8, h - 40, 176, 32, 8, 0x900B0B14);
            Draw.disc(g, 26, h - 24, 13, spin, Cover.get());
            Fonts.draw(g, Draw.fit(Media.title(), 106), 46, h - 34, 0xFFFFFFFF, false);
            Fonts.draw(g, Draw.fit(Media.artist(), 106), 46, h - 23, 0xFFA8A8BE, false);
            Draw.icon(g, Media.isPlaying() ? "pause" : "play", 169, h - 24, 11, 0xFFFFFFFF);
            hits.add(new Hit(8, h - 40, 176, 32, Media::toggle));
        }
    }

    @Override
    protected boolean press(double mouseX, double mouseY, int button) {
        if (button == 0) for (Hit t : List.copyOf(hits)) if (Draw.in(mouseX, mouseY, t.x, t.y, t.w, t.h)) {
            Sounds.ui("click");
            t.run.run();
            return true;
        }
        return false;
    }
}
