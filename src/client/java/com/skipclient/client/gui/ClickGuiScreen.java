package com.skipclient.client.gui;

import com.skipclient.client.Config;
import com.skipclient.client.Lang;
import com.skipclient.client.SkipClientClient;
import com.skipclient.client.Theme;
import com.skipclient.client.Via;
import com.skipclient.client.account.Accounts;
import com.skipclient.client.account.Microsoft;
import com.skipclient.client.module.HudWidget;
import com.skipclient.client.module.Module;
import com.skipclient.client.module.Setting;
import com.skipclient.client.module.impl.Effects;
import com.skipclient.client.module.impl.MusicHud;
import com.skipclient.client.module.impl.Sounds;
import com.skipclient.client.module.impl.Waypoints;
import com.skipclient.client.module.impl.Visuals.MenuStyle;
import com.skipclient.client.music.Cover;
import com.skipclient.client.music.Links;
import com.skipclient.client.music.Media;
import com.skipclient.client.music.MusicPlayer;
import com.skipclient.client.music.Radio;
import com.skipclient.client.music.Spotify;
import com.skipclient.client.music.Track;
import com.skipclient.client.online.Online;
import com.skipclient.client.sky.SkyboxManager;
import com.skipclient.client.util.Files2;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.DoubleConsumer;
import java.util.function.IntConsumer;

import static com.skipclient.client.Lang.t;

public class ClickGuiScreen extends Screen {
    private static final int SIDE = 104, TEXT = 0xFFFFFFFF, DIM = 0xFFAFAFC4, FAINT = 0xFF8E8EA6;
    private static final String[] PAGES = {"All", "HUD", "FPS", "Gameplay", "Visuals", "Cosmetics", "Sounds", "Music", "Skybox", "Themes", "Waypoints", "Configs", "Accounts", "Settings"};
    private static final int MUSIC = 7, SKYBOX = 8, THEMES = 9, WAYPOINTS = 10, CONFIGS = 11, ACCOUNTS = 12, SETTINGS = 13;
    private static int page = 0;
    private static float discAngle = 0;

    private record Hit(int x, int y, int w, int h, IntConsumer click) {}

    private final List<Hit> hits = new ArrayList<>();
    private final Map<Object, Float> anim = new HashMap<>();
    private float open = 0, scroll = 0, scrollTarget = 0, pageFade = 0, indicator = -1;
    private int contentHeight = 0, clipTop = 0, clipBottom = 0;
    private boolean clipped = false;
    private Module editing;
    /** Pole tekstowe, do ktorego teraz piszesz. */
    private Setting.Text typing;
    private String search = "";
    private DoubleConsumer drag;
    private int dragX, dragW;
    private int x, y, w, h, mx, my;

    private final Screen parent;

    public ClickGuiScreen() { this(null); }

    /** Od razu strona z kontami, dla przycisku na ekranie startowym. */
    static ClickGuiScreen accounts(Screen parent) {
        ClickGuiScreen s = new ClickGuiScreen(parent);
        s.go(ACCOUNTS);
        return s;
    }

    /** parent = ekran, do ktorego wracamy, np. ekran startowy. */
    public ClickGuiScreen(Screen parent) {
        super(Component.literal("Skip Client"));
        this.parent = parent;
    }

    @Override public void onClose() { this.minecraft.setScreen(parent); }

    @Override
    protected void init() {
        SkyboxManager.rescan();
        MusicPlayer.INSTANCE.rescan();
    }

    // ---------- pomocnicze ----------

    private float anim(Object key, boolean on, float speed) {
        float v = Draw.ease(anim.getOrDefault(key, 0f), on ? 1 : 0, speed);
        anim.put(key, v);
        return v;
    }

    private boolean hover(int x, int y, int w, int h) {
        return Draw.in(mx, my, x, y, w, h) && (!clipped || my >= clipTop && my < clipBottom);
    }

    /** Klikalny obszar. Pozniejsze leza nad wczesniejszymi. */
    private void hit(int x, int y, int w, int h, IntConsumer click) {
        if (clipped) {
            int y1 = Math.min(y + h, clipBottom);
            y = Math.max(y, clipTop);
            h = y1 - y;
        }
        if (h > 0) hits.add(new Hit(x, y, w, h, click));
    }

    private void slider(int x, int y, int w, int h, DoubleConsumer set) {
        hit(x - 3, y, w + 6, h, b -> {
            drag = set;
            dragX = x;
            dragW = w;
            set.accept(frac(mx));
        });
    }

    private double frac(double mouse) { return Math.max(0, Math.min(1, (mouse - dragX) / dragW)); }

    private void text(GuiGraphics g, String s, int x, int y, int color) { Fonts.draw(g, s, x, y, color, false); }

    private void button(GuiGraphics g, String label, int x, int y, int w, int h, Runnable run) {
        label = Draw.fit(t(label), w - 6);
        float hv = anim("btn" + label + x + "," + (y + Math.round(clipped ? scroll : 0)), hover(x, y, w, h), 14);
        Draw.card(g, x, y, w, h, 6, Draw.alpha(Theme.a(), 0.25f + 0.6f * hv), 0xFF000000 | Theme.lerp(0x1A1A26, Theme.a(), 0.12f + 0.2f * hv));
        text(g, label, x + (w - Fonts.width(label)) / 2, y + (h - 8) / 2, TEXT);
        hit(x, y, w, h, b -> run.run());
    }

    private void go(int p) {
        cameFrom = -1;
        field = "";
        typing = null;
        binding = false;
        confirm = "";
        page = p;
        editing = null;
        search = "";
        scroll = scrollTarget = 0;
        pageFade = 0;
    }

    private void beginClip(GuiGraphics g, int x, int top, int w, int bottom) {
        clipped = true;
        clipTop = top;
        clipBottom = bottom;
        g.enableScissor(x, top, x + w, bottom);
        scrollTarget = Math.max(0, Math.min(scrollTarget, Math.max(0, contentHeight - (bottom - top))));
        scroll = Draw.ease(scroll, scrollTarget, 16);
    }

    private void endClip(GuiGraphics g, int x, int height) {
        contentHeight = height;
        g.disableScissor();
        clipped = false;
        int view = clipBottom - clipTop;
        if (height > view) {
            int bar = Math.max(16, view * view / height);
            int by = clipTop + Math.round((view - bar) * scroll / (height - view));
            Draw.round(g, x, by, 2, bar, 1, Draw.alpha(Theme.a(), 0.7f));
        }
    }

    // ---------- rysowanie ----------

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        if (this.minecraft.options.hideGui || this.minecraft.level == null) Draw.frame(); // bez HUD-u nikt nie liczy czasu za nas
        if (this.minecraft.level == null) g.fill(0, 0, this.width, this.height, 0xFF07070D);
        mx = mouseX;
        my = mouseY;
        hits.clear();
        open = Draw.ease(open, 1, 9);
        pageFade = Draw.ease(pageFade, 1, 10);
        w = Math.min(560, this.width - 20);
        h = Math.min(330, this.height - 16);
        x = (this.width - w) / 2;
        y = (this.height - h) / 2 + Math.round((1 - open) * 30);

        aura(g, 0, 0, this.width, this.height, 0.30f * open);
        panel(g);
        sidebar(g);

        int cx = x + SIDE + 14, cw = w - SIDE - 28;
        switch (page) {
            case MUSIC -> music(g, cx, cw);
            case SKYBOX -> skybox(g, cx, cw);
            case THEMES -> themes(g, cx, cw);
            case WAYPOINTS -> waypoints(g, cx, cw);
            case CONFIGS -> configs(g, cx, cw);
            case ACCOUNTS -> accounts(g, cx, cw);
            case SETTINGS -> general(g, cx, cw);
            default -> {
                if (editing != null) settings(g, cx, cw); else modules(g, cx, cw);
            }
        }
        // nowa strona wylania sie z tla
        if (pageFade < 0.98f) g.fill(x + SIDE + 6, y + 6, x + w - 6, y + h - 6, Draw.alpha(0x0E0E17, 1 - pageFade));
    }

    /** Plywajace plamy swiatla w kolorach motywu. W rytm muzyki lekko pulsuja. */
    private void aura(GuiGraphics g, int ax, int ay, int aw, int ah, float power) {
        float t = (System.currentTimeMillis() % 10000000L) / 1000f * MenuStyle.speed, bass = MenuStyle.beat ? bass() : 0;
        power *= MenuStyle.aura;
        if (power <= 0) return;
        for (int i = 0; i < 6; i++) {
            double px = 0.5 + 0.48 * Math.sin(t * (0.13 + i * 0.021) + i * 2.1), py = 0.5 + 0.48 * Math.cos(t * (0.11 + i * 0.027) + i * 1.3);
            int r = Math.round(Math.max(aw, ah) * (0.22f + 0.05f * (i % 3)) * (1 + bass * 0.18f));
            Draw.glow(g, ax + (int) (aw * px), ay + (int) (ah * py), r, Theme.mix(i / 5f), power * (0.75f + bass * 0.5f));
        }
    }

    private static float bass() { return Media.bass(); }

    private void panel(GuiGraphics g) {
        int r = 12;
        Draw.round(g, x - 4, y - 2, w + 8, h + 9, r + 4, 0x50000000);
        Draw.round(g, x, y, w, h, r, Draw.alpha(0x0D0D16, MenuStyle.opacity));
        // aura w srodku panelu, przy rogach paskami po 1 px, a ich schodki przykrywa krawedz
        auraBand(g, 0, r, h - r);
        for (int i = 0; i < r; i++) {
            double d = r - i - 0.5;
            int in = (int) Math.floor(r - Math.sqrt(r * r - d * d));
            auraBand(g, in, i, i + 1);
            auraBand(g, in, h - i - 1, h - i);
        }
        Draw.ring(g, x - 1, y - 1, w + 2, h + 2, Draw.alpha(Theme.a(), 0.6f));
        Draw.round(g, x + 6, y + 6, SIDE, h - 12, 9, 0x8007070D);
    }

    private void auraBand(GuiGraphics g, int inset, int from, int to) {
        g.enableScissor(x + inset, y + from, x + w - inset, y + to);
        aura(g, x, y, w, h, 0.42f);
        g.disableScissor();
    }

    private void sidebar(GuiGraphics g) {
        int sx = x + 6;
        text(g, "SKIP", sx + 12, y + 18, 0xFF000000 | Theme.a());
        text(g, "CLIENT", sx + 15 + Fonts.width("SKIP"), y + 18, TEXT);
        boolean mini = Media.exists() && (h - 106) / PAGES.length >= 11; // na malym ekranie wazniejsze sa zakladki
        int step = Math.min(20, (h - (mini ? 106 : 76)) / PAGES.length), ty = y + 34;
        float target = page * step;
        indicator = indicator < 0 ? target : Draw.ease(indicator, target, 16);
        int iy = ty + Math.round(indicator);
        Draw.round(g, sx + 6, iy, SIDE - 12, step - 2, 6, Draw.alpha(Theme.a(), 0.30f));
        Draw.round(g, sx + 6, iy + 3, 2, step - 8, 1, 0xFF000000 | Theme.b());
        for (int i = 0; i < PAGES.length; i++) {
            int py = ty + i * step, p = i;
            float a = Math.max(anim("nav" + i, hover(sx + 6, py, SIDE - 12, step - 2), 14) * 0.6f, i == page ? 1 : 0);
            text(g, Draw.fit(t(PAGES[i]), SIDE - 28), sx + 16 + Math.round(a * 2), py + (step - 9) / 2, 0xFF000000 | Theme.lerp(0x9A9AB0, 0xFFFFFF, a));
            hit(sx + 6, py, SIDE - 12, step - 2, b -> go(p));
        }

        // mini odtwarzacz
        int my0 = y + h - 66;
        if (mini) {
            text(g, Draw.fit(Media.title(), SIDE - 40), sx + 10, my0 + 6, TEXT);
            iconButton(g, Media.isPlaying() ? "pause" : "play", sx + SIDE - 16, my0 + 9, 10, false, Media::toggle);
            Draw.bar(g, sx + 10, my0 + 20, SIDE - 20, 2, Media.progress());
        }
        button(g, "Edit HUD", sx + 8, y + h - 34, SIDE - 16, 18, () -> {
            if (this.minecraft.player != null) this.minecraft.setScreen(new HudEditScreen());
        });
    }

    private void iconButton(GuiGraphics g, String icon, int cx, int cy, int size, boolean on, Runnable run) {
        int r = size / 2 + 4;
        float hv = anim("ico" + icon + cx, hover(cx - r, cy - r, 2 * r, 2 * r), 14);
        if (hv > 0) Draw.round(g, cx - r, cy - r, 2 * r, 2 * r, r, Draw.alpha(0xFFFFFF, 0.12f * hv));
        Draw.icon(g, icon, cx, cy, size, on ? 0xFF000000 | Theme.b() : 0xFF000000 | Theme.lerp(0xC4C4D4, 0xFFFFFF, hv));
        hit(cx - r, cy - r, 2 * r, 2 * r, b -> run.run());
    }

    private void header(GuiGraphics g, int cx, String title, String sub) {
        text(g, t(title), cx, y + 16, TEXT);
        text(g, t(sub), cx, y + 28, FAINT);
    }

    // ---------- moduly ----------

    private static boolean onlyOn = false;

    private List<Module> visible() {
        List<Module> l = new ArrayList<>();
        String q = search.toLowerCase(Locale.ROOT);
        for (Module m : SkipClientClient.MODULES.getModules()) {
            boolean cat = page == 0 || m.category.label.equals(PAGES[page]);
            if (cat && (!onlyOn || m.isEnabled()) && (q.isEmpty() || (m.name + " " + Lang.describe(m)).toLowerCase(Locale.ROOT).contains(q))) l.add(m);
        }
        return l;
    }

    private void modules(GuiGraphics g, int cx, int cw) {
        List<Module> mods = visible();
        long on = mods.stream().filter(Module::isEnabled).count();
        header(g, cx, page == 0 ? "All modules" : PAGES[page], t("%s / %s enabled", on, mods.size()));
        int sw = Math.min(130, cw / 2 - 10), sx = cx + cw - sw;
        iconButton(g, "check", sx - 14, y + 25, 10, onlyOn, () -> {
            onlyOn = !onlyOn;
            scroll = scrollTarget = 0;
        });
        Draw.card(g, sx, y + 16, sw, 18, 7, search.isEmpty() ? 0x30FFFFFF : Draw.alpha(Theme.a(), 0.8f), 0xFF12121C);
        boolean blink = System.currentTimeMillis() / 500 % 2 == 0;
        text(g, search.isEmpty() ? t("Type to search...") : Draw.fit(search, sw - 20) + (blink ? "_" : ""), sx + 8, y + 21, search.isEmpty() ? FAINT : TEXT);

        int top = y + 44, bottom = y + h - 12, gap = 8, cols = Math.max(1, Math.min(3, (cw + gap) / 128)), tw = (cw - gap * (cols - 1)) / cols, th = 46;
        beginClip(g, cx - 2, top, cw + 4, bottom);
        for (int i = 0; i < mods.size(); i++) {
            int tx = cx + (i % cols) * (tw + gap), ty = top + i / cols * (th + gap) - Math.round(scroll);
            if (ty + th > top && ty < bottom) tile(g, mods.get(i), tx, ty, tw, th);
        }
        if (mods.isEmpty()) text(g, t("Nothing found"), cx, top + 6, DIM);
        endClip(g, cx + cw + 4, (mods.size() + cols - 1) / cols * (th + gap) - gap);
    }

    private void tile(GuiGraphics g, Module m, int tx, int ty, int tw, int th) {
        float hv = anim("tile" + m.name, hover(tx, ty, tw, th), 14), on = anim(m, m.isEnabled(), 12);
        int border = Theme.lerp(0x2A2A38, Theme.a(), Math.max(on * 0.9f, hv * 0.5f));
        Draw.round(g, tx, ty, tw, th, 8, Draw.alpha(border, 0.55f + 0.45f * Math.max(on, hv)));
        Draw.round(g, tx + 1, ty + 1, tw - 2, th - 2, 7, Draw.alpha(Theme.lerp(Theme.lerp(0x12121C, 0x1E1E2C, hv), Theme.a(), on * 0.22f), 0.88f));
        text(g, Draw.fit(m.name, tw - 42), tx + 10, ty + 9, 0xFF000000 | Theme.lerp(0xC8C8D6, 0xFFFFFF, Math.max(on, hv)));
        Draw.toggle(g, tx + tw - 30, ty + 7, on);
        hit(tx, ty, tw, th, b -> {
            if (b == 1) edit(m); else flip(m);
        });
        text(g, Draw.fit(Lang.describe(m), tw - 36), tx + 10, ty + 28, FAINT);
        iconButton(g, "gear", tx + tw - 15, ty + 32, 10, false, () -> edit(m));
    }

    private void flip(Module m) {
        m.toggle();
        if (m.isEnabled() && m instanceof HudWidget w) w.settle();
        Sounds.ui(m.isEnabled() ? "on" : "off");
    }

    private void edit(Module m) {
        cameFrom = -1;
        typing = null;
        editing = m;
        binding = false;
        scroll = scrollTarget = 0;
        pageFade = 0;
    }

    private void endTyping() {
        typing = null;
        if (editing != null) editing.onSettingChanged();
    }

    private void leave() {
        if (typing != null) endTyping();
        editing = null;
        pageFade = 0;
        if (cameFrom >= 0) go(cameFrom);
    }

    private void settings(GuiGraphics g, int cx, int cw) {
        Module m = editing;
        iconButton(g, "back", cx + 5, y + 24, 12, false, () -> {
            leave();
            Config.save();
        });
        header(g, cx + 20, m.name, Draw.fit(Lang.describe(m), cw - 60));
        Draw.toggle(g, cx + cw - 24, y + 20, anim(m, m.isEnabled(), 12));
        hit(cx + cw - 28, y + 16, 30, 20, b -> flip(m));

        int top = y + 44, rh = 30, i = 0;
        beginClip(g, cx - 2, top, cw + 4, y + h - 12);
        for (Setting s : m.getSettings()) {
            int ry = top + i++ * (rh + 6) - Math.round(scroll);
            Draw.round(g, cx, ry, cw, rh, 7, 0xC814141F);
            if (s instanceof Setting.Bool b) {
                text(g, t(s.name), cx + 10, ry + 11, TEXT);
                Draw.toggle(g, cx + cw - 32, ry + 9, anim(s, b.value, 14));
                hit(cx, ry, cw, rh, n -> {
                    b.value = !b.value;
                    m.onSettingChanged();
                });
            } else if (s instanceof Setting.Slider sl) {
                String v = sl.shown(t(sl.suffix.trim()));
                text(g, t(s.name), cx + 10, ry + 6, TEXT);
                text(g, v, cx + cw - 10 - Fonts.width(v), ry + 6, 0xFF000000 | Theme.b());
                float f = (float) ((sl.value - sl.min) / (sl.max - sl.min));
                track(g, cx + 10, ry + 21, cw - 20, f);
                slider(cx + 10, ry + 15, cw - 20, 15, d -> {
                    sl.set(sl.min + d * (sl.max - sl.min));
                    m.onSettingChanged();
                });
            } else if (s instanceof Setting.Mode mode) {
                text(g, t(s.name), cx + 10, ry + 11, TEXT);
                int bw = 110, bx = cx + cw - bw - 8;
                Draw.round(g, bx, ry + 6, bw, 18, 6, 0xFF20202E);
                text(g, "<", bx + 7, ry + 11, DIM);
                text(g, ">", bx + bw - 12, ry + 11, DIM);
                String shown = Draw.fit(t(mode.get()), bw - 34);
                text(g, shown, bx + (bw - Fonts.width(shown)) / 2, ry + 11, 0xFF000000 | Theme.b());
                hit(bx, ry + 6, bw, 18, n -> {
                    mode.cycle(n == 1 || mx < bx + 20 ? -1 : 1);
                    m.onSettingChanged();
                });
            } else if (s instanceof Setting.Choice c) {
                text(g, t(s.name), cx + 10, ry + 11, TEXT);
                int bw = 140, bx = cx + cw - bw - 8;
                String v = Draw.fit(t(c.value.isEmpty() ? "None" : c.value), bw - 34);
                Draw.round(g, bx, ry + 6, bw, 18, 6, 0xFF20202E);
                text(g, "<", bx + 7, ry + 11, DIM);
                text(g, ">", bx + bw - 12, ry + 11, DIM);
                text(g, v, bx + (bw - Fonts.width(v)) / 2, ry + 11, 0xFF000000 | Theme.b());
                hit(bx, ry + 6, bw, 18, n -> {
                    c.cycle(n == 1 || mx < bx + 20 ? -1 : 1);
                    m.onSettingChanged();
                    if (m.category == Module.Category.SOUND) Sounds.play(c.value, 0.5f, 1); // od razu slychac, co wybierasz
                });
            } else if (s instanceof Setting.Text t) {
                boolean now = typing == t, blink = System.currentTimeMillis() / 500 % 2 == 0;
                text(g, t(s.name), cx + 10, ry + 11, TEXT);
                int bw = Math.min(200, cw - 90), bx = cx + cw - bw - 8;
                Draw.card(g, bx, ry + 6, bw, 18, 6, now ? 0xFF000000 | Theme.a() : 0xFF20202E, 0xFF20202E);
                String v = t.value;
                while (Fonts.width(v) > bw - 20) v = v.substring(1); // widac koniec, bo tam piszesz
                text(g, v.isEmpty() && !now ? t("Click to type") : v + (now && blink ? "_" : ""), bx + 7, ry + 11, v.isEmpty() && !now ? FAINT : 0xFF000000 | Theme.b());
                hit(bx, ry + 6, bw, 18, n -> typing = now ? null : t);
            } else if (s instanceof Setting.Action a) {
                button(g, s.name, cx, ry, cw, rh, a.run);
            }
        }
        // wlasny klawisz i powrot do domyslnych sa przy kazdym module
        int ry = top + i++ * (rh + 6) - Math.round(scroll);
        Draw.round(g, cx, ry, cw, rh, 7, 0xC814141F);
        text(g, t("Keybind"), cx + 10, ry + 11, TEXT);
        String key = binding ? t("Press a key...") : m.key == 0 ? t("None") : InputConstants.Type.KEYSYM.getOrCreate(m.key).getDisplayName().getString();
        int bx = cx + cw - 118;
        Draw.card(g, bx, ry + 6, 110, 18, 6, binding ? 0xFF000000 | Theme.a() : 0xFF20202E, 0xFF20202E);
        text(g, key, bx + (110 - Fonts.width(key)) / 2, ry + 11, 0xFF000000 | Theme.b());
        hit(bx, ry + 6, 110, 18, b -> {
            binding = b == 0;
            if (b == 1) m.key = 0;
        });
        button(g, "Reset to default", cx, top + i++ * (rh + 6) - Math.round(scroll), cw, 20, () -> Config.resetModule(m));
        endClip(g, cx + cw + 4, i * (rh + 6) - 16);
    }

    // ---------- configi ----------

    private boolean binding = false;
    private String configName = "", confirm = "", info = "";
    private long infoUntil = 0;
    private List<String> configList = List.of();
    private long listed = 0;

    private void say(String s) {
        info = t(s);
        infoUntil = System.currentTimeMillis() + 2500;
        listed = 0;
    }

    private void configs(GuiGraphics g, int cx, int cw) {
        long now = System.currentTimeMillis();
        if (now - listed > 1000) {
            listed = now;
            configList = Config.list();
        }
        header(g, cx, "Configs", now < infoUntil ? info : t("%s saved", configList.size()));
        button(g, "Paste code", cx + cw - 146, y + 16, 66, 18, () -> say(Config.paste(this.minecraft.keyboardHandler.getClipboard()) ? "Imported from clipboard" : "No valid code in clipboard"));
        button(g, "Open folder", cx + cw - 76, y + 16, 76, 18, () -> Files2.open(Config.dir()));

        int ny = y + 44;
        boolean blink = now / 500 % 2 == 0;
        Draw.card(g, cx, ny, cw - 76, 20, 7, configName.isEmpty() ? 0x30FFFFFF : Draw.alpha(Theme.a(), 0.8f), 0xFF12121C);
        text(g, configName.isEmpty() ? t("Type a name...") : Draw.fit(configName, cw - 100) + (blink ? "_" : ""), cx + 9, ny + 6, configName.isEmpty() ? FAINT : TEXT);
        button(g, "Create", cx + cw - 70, ny, 70, 20, () -> {
            Config.create(configName);
            configName = "";
            say("Config created");
        });

        int top = ny + 28, rh = 26, at = top;
        beginClip(g, cx - 2, top, cw + 4, y + h - 12);
        int off = Math.round(scroll);
        for (String c : configList) {
            int ry = at - off, bx = cx + cw - 12;
            at += rh;
            boolean on = c.equals(Config.active);
            float hv = anim("cfg" + c, hover(cx, ry, cw, rh - 4), 14);
            Draw.round(g, cx, ry, cw, rh - 4, 7, on ? Draw.alpha(Theme.a(), 0.30f) : Draw.alpha(Theme.lerp(0x14141F, 0x26263A, hv), 0.85f));
            if (on) Draw.round(g, cx + 5, ry + 6, 2, rh - 16, 1, 0xFF000000 | Theme.b());
            hit(cx, ry, cw, rh - 4, b -> {
                Config.use(c);
                say(t("Loaded %s", c));
            });
            boolean sure = confirm.equals(c);
            text(g, Draw.fit(sure ? t("Delete %s? Click again", c) : c, cw - 116), cx + 13, ry + 7, sure ? 0xFFFF6B7A : on ? TEXT : 0xFFC8C8D6);
            iconButton(g, "trash", bx, ry + 11, 10, false, () -> {
                if (confirm.equals(c)) {
                    Config.delete(c);
                    say(t("Deleted %s", c));
                    confirm = "";
                } else confirm = c;
            });
            iconButton(g, "server", bx - 22, ry + 11, 10, Config.isServerConfig(c), () -> say(Config.toggleServer(c) ? t("Loads by itself on %s", Config.server()) : t("No longer tied to %s", Config.server())));
            iconButton(g, "copy", bx - 44, ry + 11, 10, false, () -> {
                this.minecraft.keyboardHandler.setClipboard(Config.export(c));
                say("Code copied, send it to a friend");
            });
            iconButton(g, "save", bx - 66, ry + 11, 10, false, () -> {
                Config.store(c);
                say(t("Saved %s", c));
            });
        }
        if (configList.isEmpty()) {
            text(g, t("Your configs will show up here"), cx, at - off + 6, FAINT);
            at += 22;
        }

        text(g, t("Ready-made"), cx, at - off + 8, DIM);
        at += 24;
        int cols = Math.max(2, Math.min(4, cw / 90)), k = 0, pw = (cw - 6 * (cols - 1)) / cols;
        for (String p : Config.PRESETS.keySet()) {
            button(g, p, cx + k % cols * (pw + 6), at + k / cols * 28 - off, pw, 22, () -> {
                Config.preset(p);
                say(t("Preset %s is on", p));
            });
            k++;
        }
        at += (k + cols - 1) / cols * 28 + 6;
        int half = (cw - 6) / 2;
        button(g, Config.canUndo() ? "Undo last change" : "Nothing to undo", cx, at - off, half, 22, () -> {
            if (Config.canUndo()) say("Previous settings are back");
            Config.undo();
        });
        button(g, confirm.equals("*") ? "Sure? Click again" : "Reset everything", cx + half + 6, at - off, cw - half - 6, 22, () -> {
            if (confirm.equals("*")) {
                Config.reset();
                say("Default settings");
                confirm = "";
            } else confirm = "*";
        });
        at += 24;
        endClip(g, cx + cw + 4, at - top);
    }

    private void track(GuiGraphics g, int tx, int ty, int tw, float f) {
        Draw.bar(g, tx, ty, tw, 3, f);
        int kx = tx + Math.round(tw * f);
        Draw.round(g, kx - 4, ty - 2, 8, 8, 4, 0xFFFFFFFF);
    }

    // ---------- muzyka ----------

    private static String time(long ms) { return ms / 60000 + ":" + String.format("%02d", ms / 1000 % 60); }

    /** 0 = MP3, 1 = Spotify, 2 = YouTube, 3 = radio. */
    private static int tab = 0;
    private static final String[] TABS = {"MP3", "Spotify", "YouTube", "Radio"};
    /** Tekst wpisywany na stronach Music i Waypoints. */
    private String field = "", note = "";

    private MusicHud.PlayerLink link() { return SkipClientClient.MODULES.get(MusicHud.PlayerLink.class); }

    private void tabs(GuiGraphics g, int cx, int cw) {
        int text = 0;
        for (String s : TABS) text += Fonts.width(s);
        int pad = Math.max(6, Math.min(18, (cw - 88 - 15 - text) / TABS.length)); // zeby nie wjechac na przycisk z prawej
        for (int i = 0, tx = cx; i < TABS.length; i++) {
            int w = Fonts.width(TABS[i]) + pad, id = i;
            float a = Math.max(anim("tab" + i, hover(tx, y + 16, w, 18), 14) * 0.5f, tab == i ? 1 : 0);
            Draw.round(g, tx, y + 16, w, 18, 7, Draw.alpha(Theme.lerp(0x1C1C28, Theme.a(), a * 0.6f), 0.95f));
            text(g, TABS[i], tx + pad / 2, y + 21, 0xFF000000 | Theme.lerp(0x9A9AB0, 0xFFFFFF, a));
            hit(tx, y + 16, w, 18, b -> {
                tab = id;
                field = note = "";
                scroll = scrollTarget = 0;
                pageFade = 0;
                if (id == 3 && Radio.found.isEmpty()) Radio.search("", false);
            });
            tx += w + 5;
        }
    }

    /** Pole tekstowe strony. Pisac mozna od razu, bez klikania. */
    private void input(GuiGraphics g, String hint, int ix, int iy, int iw) {
        boolean blink = System.currentTimeMillis() / 500 % 2 == 0;
        Draw.card(g, ix, iy, iw, 20, 7, field.isEmpty() ? 0x30FFFFFF : Draw.alpha(Theme.a(), 0.8f), 0xFF12121C);
        String v = field;
        while (Fonts.width(v) > iw - 24) v = v.substring(1);
        text(g, field.isEmpty() ? Draw.fit(t(hint), iw - 18) : v + (blink ? "_" : ""), ix + 9, iy + 6, field.isEmpty() ? FAINT : TEXT);
    }

    /** Enter albo przycisk obok pola. */
    private void submit() {
        String s = field.trim();
        if (page == ACCOUNTS) {
            if (Accounts.addOffline(s)) field = "";
        } else if (page == WAYPOINTS) {
            if (Waypoints.add(s) != null) {
                widget("Waypoints").setEnabled(true);
                field = "";
            }
        } else if (tab == 3) {
            if (s.matches("(?i)https?://.*")) Links.open(s); else Radio.search(s, false);
        } else if (tab == 2 && !s.isEmpty()) {
            Links.Kind k = Links.open(s);
            field = "";
            if (k == Links.Kind.YOUTUBE || k == Links.Kind.SEARCH) link().connect(1);
            if (k == Links.Kind.SPOTIFY) {
                link().connect(0);
                tab = 1;
            }
            if (k == Links.Kind.STREAM) tab = 0;
            note = k == Links.Kind.SEARCH ? "Search opened in your browser" : "";
        }
    }

    private void music(GuiGraphics g, int cx, int cw) {
        MusicPlayer p = MusicPlayer.INSTANCE;
        Spotify sp = Spotify.INSTANCE;
        MusicHud.PlayerLink link = link();
        boolean s = tab == 1 || tab == 2, mine = link.isEnabled() && (link.source() == 2 || link.source() == tab - 1), ready = s ? mine && sp.ready() : p.current() != null,
                playing = s ? ready && sp.playing : p.isPlaying(), shown = Media.isSpotify() == s && ready;
        Track t = p.current();
        tabs(g, cx, cw);
        if (s) button(g, mine ? "Disconnect" : "Connect", cx + cw - 80, y + 16, 80, 18, () -> {
            if (mine) link.setEnabled(false); else link.connect(tab - 1);
        });
        else if (tab == 0) button(g, "Open folder", cx + cw - 80, y + 16, 80, 18, () -> Files2.open(MusicPlayer.dir()));

        int py = y + 44, ph = 112;
        Draw.card(g, cx, py, cw, ph, 10, Draw.alpha(Theme.a(), 0.35f), 0xC011111B);
        if (playing) discAngle += Math.min(0.1f, 1 / Math.max(10f, this.minecraft.getFps())) * 1.1f;
        int r = 42, dx = cx + 12 + r, dy = py + ph / 2;
        Draw.glow(g, dx, dy, Math.round(r * (1.35f + (shown ? bass() * 0.5f : 0))), Theme.a(), 0.55f);
        Draw.disc(g, dx, dy, r, discAngle, shown ? Cover.get() : null);

        String title, artist;
        if (ready) {
            title = s ? sp.title : t.title;
            artist = s ? sp.artist : t.artist.isEmpty() ? t("Unknown artist") : t.artist;
        } else if (s) {
            title = !mine ? t("%s is not connected", TABS[tab]) : switch (sp.state) {
                case CONNECTING -> t("Connecting...");
                case ERROR -> t("Can't connect");
                default -> t("Waiting for %s", TABS[tab]);
            };
            artist = !mine ? t("Click Connect, no login needed") : switch (sp.state) {
                case CONNECTING -> "";
                case ERROR -> sp.error;
                default -> t(tab == 1 ? "Open Spotify on this computer and play a song" : "Paste a link below or play a video in your browser");
            };
        } else {
            title = t("No music yet");
            artist = t(tab == 3 ? "Pick a station below" : "Drop MP3 files into the folder");
        }
        int ix = dx + r + 16, iw = cx + cw - 12 - ix;
        text(g, Draw.fit(title, iw), ix, py + 11, TEXT);
        text(g, Draw.fit(artist, iw), ix, py + 23, DIM);

        // equalizer
        float[] bands = shown ? Media.bands() : s ? null : p.bands;
        int n = MusicPlayer.BANDS, base = py + 65;
        for (int i = 0; i < n; i++) {
            int bx = ix + iw * i / n, bw = Math.max(1, iw / n - 1), bh = 1 + (bands == null ? 0 : Math.round(bands[i] * 26));
            g.fill(bx, base - bh, bx + bw, base, 0xFF000000 | Theme.mix(i / (float) (n - 1)));
        }

        boolean live = !s && ready && t.live;
        long pos = !ready ? 0 : s ? sp.positionMs() : p.positionMs(), dur = !ready || live ? 0 : s ? sp.durationMs : t.durationMs;
        track(g, ix, py + 72, iw, live ? 1 : seekTo >= 0 ? (float) seekTo : dur <= 0 ? 0 : Math.min(1, (float) pos / dur));
        if (dur > 0) slider(ix, py + 67, iw, 13, d -> seekTo = d);
        String left = time(seekTo >= 0 ? (long) (seekTo * dur) : pos), right = live ? "LIVE" : time(dur);
        text(g, left, ix, py + 80, FAINT);
        text(g, right, ix + iw - Fonts.width(right), py + 80, live ? 0xFFFF6B7A : FAINT);

        int by = py + 96, mid = s ? ix + iw / 2 : ix + iw / 2 - 20;
        iconButton(g, "previous", mid - 30, by, 12, false, s ? sp::previous : p::previous);
        Draw.round(g, mid - 11, by - 11, 22, 22, 11, 0xFF000000 | Theme.a());
        iconButton(g, playing ? "pause" : "play", mid, by, 12, false, () -> {
            if (!s) p.togglePause();
            else if (ready) sp.toggle();
            else if (!mine) link.connect(tab - 1);
        });
        iconButton(g, "next", mid + 30, by, 12, false, s ? sp::next : p::next);
        if (!s) {
            iconButton(g, "shuffle", mid - 56, by, 11, p.shuffle, () -> p.shuffle = !p.shuffle);
            iconButton(g, p.repeat == 2 ? "repeat_one" : "repeat", mid + 56, by, 11, p.repeat > 0, () -> p.repeat = (p.repeat + 1) % 3);
            int vx = mid + 88, vw = ix + iw - vx;
            if (vw > 20) {
                Draw.icon(g, "volume", vx - 10, by, 10, DIM);
                track(g, vx, by - 1, vw, p.volume);
                slider(vx, by - 7, vw, 14, d -> p.volume = (float) d);
            }
        }

        int top = py + ph + 8;
        switch (tab) {
            case 1 -> quick(g, cx, cw, top);
            case 2 -> youtube(g, cx, cw, top);
            case 3 -> radio(g, cx, cw, top);
            default -> files(g, cx, cw, top);
        }
    }

    /** Wiersz listy. Zwraca, czy jest widoczny. */
    private boolean row(GuiGraphics g, Object key, int cx, int cw, int ry, int top, int bottom, boolean on, IntConsumer click) {
        if (ry + 18 <= top || ry >= bottom) return false;
        float hv = anim(key, hover(cx, ry, cw, 18), 14);
        Draw.round(g, cx, ry, cw, 18, 6, on ? Draw.alpha(Theme.a(), 0.32f) : Draw.alpha(0x20202E, 0.45f + 0.5f * hv));
        hit(cx, ry, cw, 18, click);
        return true;
    }

    private void files(GuiGraphics g, int cx, int cw, int top) {
        MusicPlayer p = MusicPlayer.INSTANCE;
        int rh = 20, bottom = y + h - 12;
        beginClip(g, cx - 2, top, cw + 4, bottom);
        for (int i = 0; i < p.tracks.size(); i++) {
            Track tr = p.tracks.get(i);
            int ry = top + i * rh - Math.round(scroll);
            boolean cur = tr == p.current();
            if (!row(g, tr, cx, cw, ry, top, bottom, cur, b -> p.play(tr, 0))) continue;
            text(g, String.valueOf(i + 1), cx + 8, ry + 5, cur ? 0xFF000000 | Theme.b() : FAINT);
            text(g, Draw.fit(tr.label(), cw - 76), cx + 28, ry + 5, cur ? TEXT : 0xFFC8C8D6);
            String d = tr.scanned ? time(tr.durationMs) : "...";
            text(g, d, cx + cw - 8 - Fonts.width(d), ry + 5, FAINT);
        }
        if (!p.error.isEmpty()) text(g, Draw.fit(p.error, cw - 20), cx + 8, top + p.tracks.size() * rh + 4 - Math.round(scroll), 0xFFFF6B7A);
        endClip(g, cx + cw + 4, p.tracks.size() * rh + (p.error.isEmpty() ? -2 : 16));
    }

    /** To samo, co w zakladce Sounds i HUD, ale pod reka. */
    private void quick(GuiGraphics g, int cx, int cw, int top) {
        String[] names = {"Now Playing", "Music Visualizer", "Music Bar", "Music Glow", "Beat FOV", "Track Toast"};
        beginClip(g, cx - 2, top, cw + 4, y + h - 12);
        for (int i = 0; i < names.length; i++) {
            Module m = widget(names[i]);
            int ry = top + i * 20 - Math.round(scroll);
            if (!row(g, "quick" + i, cx, cw, ry, top, y + h - 12, false, b -> {
                if (b == 1) edit(m, page); else flip(m);
            })) continue;
            text(g, m.name, cx + 10, ry + 5, 0xFFC8C8D6);
            text(g, Draw.fit(Lang.describe(m), cw - 190), cx + 110, ry + 5, FAINT);
            Draw.toggle(g, cx + cw - 30, ry + 3, anim(m, m.isEnabled(), 12));
            iconButton(g, "gear", cx + cw - 44, ry + 9, 9, false, () -> edit(m, page));
        }
        endClip(g, cx + cw + 4, names.length * 20 - 2);
    }

    private void youtube(GuiGraphics g, int cx, int cw, int top) {
        input(g, "Paste a YouTube, Spotify or MP3 link, or type a song", cx, top, cw - 66);
        button(g, "Play", cx + cw - 60, top, 60, 20, this::submit);
        if (!note.isEmpty()) text(g, t(note), cx + 2, top + 26, FAINT);
        int list = top + (note.isEmpty() ? 26 : 40), bottom = y + h - 12, i = 0;
        beginClip(g, cx - 2, list, cw + 4, bottom);
        for (Links.Link l : List.copyOf(Links.saved())) {
            int ry = list + i++ * 20 - Math.round(scroll);
            if (!row(g, l, cx, cw, ry, list, bottom, false, b -> {
                Links.play(l);
                link().connect(1);
            })) continue;
            Draw.icon(g, "play", cx + 12, ry + 9, 8, 0xFFFF5B5B);
            text(g, Draw.fit(l.title, cw - 56), cx + 24, ry + 5, 0xFFC8C8D6);
            iconButton(g, "trash", cx + cw - 12, ry + 9, 9, false, () -> Links.remove(l));
        }
        if (i == 0) text(g, Draw.fit(t("Videos play in your browser, you control them from here"), cw), cx + 2, list + 4, FAINT);
        endClip(g, cx + cw + 4, i * 20 - 2);
    }

    private void radio(GuiGraphics g, int cx, int cw, int top) {
        input(g, "Search stations or paste a stream link", cx, top, cw - 66);
        button(g, "Search", cx + cw - 60, top, 60, 20, this::submit);
        int gx = cx, gy = top + 25;
        for (String s : Radio.GENRES) {
            int gw = Fonts.width(s) + 12;
            if (gx + gw > cx + cw) break;
            float hv = anim("genre" + s, hover(gx, gy, gw, 14), 14);
            Draw.round(g, gx, gy, gw, 14, 6, Draw.alpha(Theme.lerp(0x1C1C28, Theme.a(), 0.15f + 0.5f * hv), 0.95f));
            text(g, s, gx + 6, gy + 3, hv > 0.3f ? TEXT : DIM);
            hit(gx, gy, gw, 14, b -> {
                field = "";
                scrollTarget = 0;
                Radio.search(s, true);
            });
            gx += gw + 4;
        }
        MusicPlayer p = MusicPlayer.INSTANCE;
        List<Track> all = new ArrayList<>(Radio.favorites());
        for (Track t : Radio.found) if (!all.contains(t)) all.add(t);
        int list = gy + 20, bottom = y + h - 12, i = 0;
        beginClip(g, cx - 2, list, cw + 4, bottom);
        for (Track t : all) {
            int ry = list + i++ * 20 - Math.round(scroll);
            boolean cur = t.equals(p.current()), fav = Radio.isFavorite(t);
            if (!row(g, "radio" + t.url, cx, cw, ry, list, bottom, cur, b -> {
                p.stations = all;
                p.play(t, 0);
            })) continue;
            text(g, Draw.fit(t.station, cw - 130), cx + 10, ry + 5, cur ? TEXT : 0xFFC8C8D6);
            text(g, t.info, cx + cw - 26 - Fonts.width(t.info), ry + 5, FAINT);
            iconButton(g, "star", cx + cw - 12, ry + 9, 9, fav, () -> Radio.toggleFavorite(t));
        }
        String state = !p.error.isEmpty() ? p.error : Radio.status;
        if (!state.isEmpty()) text(g, Draw.fit(t(state), cw - 10), cx + 4, list + i * 20 + 4 - Math.round(scroll), p.error.isEmpty() ? FAINT : 0xFFFF6B7A);
        endClip(g, cx + cw + 4, i * 20 + (state.isEmpty() ? -2 : 16));
    }

    // ---------- waypointy ----------

    private void accounts(GuiGraphics g, int cx, int cw) {
        List<Accounts.Account> all = List.copyOf(Accounts.all());
        header(g, cx, "Accounts", t("Playing as %s", Accounts.active().name));
        boolean busy = Microsoft.busy();
        if (Microsoft.available()) button(g, busy ? "Cancel" : "Add Microsoft", cx + cw - 96, y + 16, 96, 18, busy ? Microsoft::cancel : Microsoft::login);
        int top = y + 44;
        input(g, "Nick for an offline account...", cx, top, cw - 102);
        button(g, "Add offline", cx + cw - 96, top, 96, 20, this::submit);
        String note = Accounts.note;
        if (!note.isEmpty()) text(g, Draw.fit(t(note), cw - 8), cx + 4, top + 28, Microsoft.busy() ? 0xFF000000 | Theme.b() : DIM);
        int list = top + (note.isEmpty() ? 30 : 44), bottom = y + h - 12, i = 0;
        beginClip(g, cx - 2, list, cw + 4, bottom);
        for (Accounts.Account a : all) {
            int ry = list + i++ * 32 - Math.round(scroll);
            if (ry + 28 <= list || ry >= bottom) continue;
            boolean on = a == Accounts.active();
            float hv = anim(a, hover(cx, ry, cw, 28), 14);
            Draw.card(g, cx, ry, cw, 28, 8, Draw.alpha(Theme.a(), on ? 1 : 0.15f + 0.4f * hv), 0xFF000000 | Theme.lerp(0x14141F, Theme.a(), on ? 0.32f : 0.10f * hv));
            hit(cx, ry, cw, 28, b -> Accounts.use(a));
            PlayerFaceRenderer.draw(g, a.skin(), cx + 7, ry + 6, 16);
            text(g, Draw.fit(a.name, cw - 150), cx + 31, ry + 5, TEXT);
            text(g, Draw.fit(t(switch (a.kind) {
                case LAUNCHER -> "From the launcher";
                case OFFLINE -> "Offline";
                case MICROSOFT -> a.ready() ? "Microsoft" : "Microsoft, sign in again";
            }), cw - 150), cx + 31, ry + 16, FAINT);
            String s = on ? t("In use") : hv > 0.3f ? t("Switch") : "";
            text(g, s, cx + cw - (a.kind == Accounts.Kind.LAUNCHER ? 10 : 28) - Fonts.width(s), ry + 10, on ? 0xFF000000 | Theme.b() : DIM);
            if (a.kind != Accounts.Kind.LAUNCHER) iconButton(g, "trash", cx + cw - 14, ry + 14, 10, false, () -> Accounts.remove(a));
        }
        endClip(g, cx + cw + 4, i * 32 - 4);
    }

    private void waypoints(GuiGraphics g, int cx, int cw) {
        Module m = widget("Waypoints");
        List<Waypoints.Point> all = Waypoints.here();
        header(g, cx, "Waypoints", this.minecraft.level == null ? t("Join a world first") : t("%s in this world", all.size()));
        Draw.toggle(g, cx + cw - 24, y + 19, anim(m, m.isEnabled(), 12));
        hit(cx + cw - 28, y + 16, 30, 18, b -> flip(m));
        iconButton(g, "gear", cx + cw - 40, y + 25, 11, false, () -> edit(m, page));
        int top = y + 44;
        input(g, "Name this place...", cx, top, cw - 96);
        button(g, "Add here", cx + cw - 90, top, 90, 20, this::submit);
        int list = top + 28, bottom = y + h - 12, i = 0;
        beginClip(g, cx - 2, list, cw + 4, bottom);
        for (Waypoints.Point w : all) {
            int ry = list + i++ * 20 - Math.round(scroll);
            if (!row(g, w, cx, cw, ry, list, bottom, false, b -> {
                w.shown = !w.shown;
                Waypoints.save();
            })) continue;
            Draw.round(g, cx + 8, ry + 5, 8, 8, 4, 0xFF000000 | Waypoints.COLORS[w.color]);
            hit(cx, ry, 22, 18, b -> {
                w.color = (w.color + 1) % Waypoints.COLORS.length;
                Waypoints.save();
            });
            text(g, Draw.fit(w.label(), cw - 220), cx + 26, ry + 5, w.shown ? TEXT : FAINT);
            String s = w.x + " " + w.y + " " + w.z + "   " + Math.round(w.distance()) + " m";
            text(g, s, cx + cw - 64 - Fonts.width(s), ry + 5, FAINT);
            Draw.toggle(g, cx + cw - 48, ry + 3, anim("wp" + System.identityHashCode(w), w.shown, 12));
            iconButton(g, "trash", cx + cw - 12, ry + 9, 9, false, () -> Waypoints.remove(w));
        }
        endClip(g, cx + cw + 4, i * 20 - 2);
    }

    // ---------- ustawienia ogolne ----------

    private void general(GuiGraphics g, int cx, int cw) {
        header(g, cx, "Settings", "Language, online and other versions");
        int top = y + 44, off, at = top;
        beginClip(g, cx - 2, top, cw + 4, y + h - 12);
        off = Math.round(scroll);

        text(g, t("Language"), cx, at - off, DIM);
        at += 13;
        int n = Lang.NAMES.length, cols = cw > 380 ? n : 3, bw = (cw - 6 * (cols - 1)) / cols;
        for (int i = 0; i < n; i++) {
            int bx = cx + i % cols * (bw + 6), by = at + i / cols * 26 - off, id = i;
            float a = Math.max(anim("lang" + i, hover(bx, by, bw, 20), 14) * 0.5f, Lang.index == i ? 1 : 0);
            Draw.card(g, bx, by, bw, 20, 6, Draw.alpha(Theme.a(), 0.2f + 0.8f * a), 0xFF000000 | Theme.lerp(0x14141F, Theme.a(), 0.3f * a));
            String s = Draw.fit(Lang.NAMES[i], bw - 8);
            text(g, s, bx + (bw - Fonts.width(s)) / 2, by + 6, TEXT);
            hit(bx, by, bw, 20, b -> Lang.index = id);
        }
        at += (n + cols - 1) / cols * 26 + 10;

        text(g, "Skip Online", cx, at - off, DIM);
        at += 13;
        Module online = widget("Skip Online");
        String state = switch (Online.state()) {
            case OFF -> t("Turned off");
            case NO_SERVER -> t("No server yet, see README");
            case CONNECTING -> t("Connecting...");
            case OK -> t("%s playing on Skip Client", Online.count());
            case NO_ACCOUNT -> t("Needs a Microsoft account");
            case ERROR -> t("Can't connect") + ": " + Online.error();
        };
        Draw.round(g, cx, at - off, cw, 26, 7, 0xC814141F);
        Draw.round(g, cx + 10, at + 10 - off, 6, 6, 3, Online.state() == Online.State.OK ? 0xFF7CFF9B : Online.state() == Online.State.ERROR ? 0xFFFF5B6E : 0xFF8E8EA6);
        text(g, Draw.fit(state, cw - 90), cx + 24, at + 9 - off, TEXT);
        Draw.toggle(g, cx + cw - 32, at + 7 - off, anim(online, online.isEnabled(), 12));
        hit(cx, at - off, cw, 26, b -> flip(online));
        iconButton(g, "gear", cx + cw - 46, at + 13 - off, 11, false, () -> edit(online, page));
        at += 36;

        text(g, t("Minecraft version"), cx, at - off, DIM);
        at += 13;
        Draw.round(g, cx, at - off, cw, 26, 7, 0xC814141F);
        text(g, Draw.fit(Via.installed() ? t("Joining servers as %s", Via.version()) : t("Install ViaFabricPlus to join other versions"), cw - 110), cx + 10, at + 9 - off, TEXT);
        button(g, Via.installed() ? "Change" : "Download", cx + cw - 88, at + 4 - off, 80, 18, () -> Via.open(this));
        at += 36;

        for (String s : new String[]{"Main Menu", "Menu Style", "UI Sounds", "Custom Theme"}) {
            Module m = widget(s);
            int ry = at - off;
            if (row(g, "gen" + s, cx, cw, ry, top, y + h - 12, false, b -> {
                if (b == 1) edit(m, page); else flip(m);
            })) {
                text(g, m.name, cx + 10, ry + 5, 0xFFC8C8D6);
                text(g, Draw.fit(Lang.describe(m), cw - 190), cx + 110, ry + 5, FAINT);
                Draw.toggle(g, cx + cw - 30, ry + 3, anim(m, m.isEnabled(), 12));
                iconButton(g, "gear", cx + cw - 44, ry + 9, 9, false, () -> edit(m, page));
            }
            at += 20;
        }
        endClip(g, cx + cw + 4, at - top);
    }

    private static Module widget(String name) {
        for (Module m : SkipClientClient.MODULES.getModules()) if (m.name.equals(name)) return m;
        throw new IllegalStateException(name);
    }

    /** Ustawienia otwarte z innej strony. Strzalka wraca tam, skad przyszedles. */
    private void edit(Module m, int from) {
        for (int i = 1; i < MUSIC; i++) if (PAGES[i].equals(m.category.label)) page = i;
        edit(m);
        cameFrom = from;
    }

    private int cameFrom = -1;

    private double seekTo = -1;

    // ---------- skybox i motywy ----------

    private void skybox(GuiGraphics g, int cx, int cw) {
        Module m = widget("Custom Skybox");
        header(g, cx, "Skybox", Draw.fit(t("PNG or JPG: 2:1 panorama or 3:2 OptiFine"), cw - 178));
        button(g, "Refresh", cx + cw - 170, y + 16, 54, 18, SkyboxManager::rescan);
        button(g, "Open folder", cx + cw - 110, y + 16, 76, 18, () -> Files2.open(SkyboxManager.dir()));
        Draw.toggle(g, cx + cw - 24, y + 19, anim(m, m.isEnabled(), 12));
        hit(cx + cw - 28, y + 16, 30, 18, b -> m.toggle());

        int top = y + 44, bottom = y + h - 12, gap = 8, cols = Math.max(1, Math.min(3, (cw + gap) / 128)), tw = (cw - gap * (cols - 1)) / cols, ih = (tw - 8) / 2, th = ih + 24, i = 0;
        beginClip(g, cx - 2, top, cw + 4, bottom);
        for (SkyboxManager.Sky s : SkyboxManager.SKIES) {
            int tx = cx + i % cols * (tw + gap), ty = top + i / cols * (th + gap) - Math.round(scroll);
            i++;
            if (ty + th <= top || ty >= bottom) continue;
            boolean sel = m.isEnabled() && s.name.equals(SkyboxManager.selected);
            float hv = Math.max(anim(s, hover(tx, ty, tw, th), 14) * 0.5f, sel ? 1 : 0);
            Draw.card(g, tx, ty, tw, th, 8, 0xFF000000 | Theme.lerp(0x2A2A38, Theme.a(), hv), 0xFF14141F);
            var id = s.thumb();
            if (id != null) Draw.tex(g, id, tx + 4, ty + 4, tw - 8, ih, TEXT);
            else text(g, t(s.failed() ? "Can't read file" : "Loading..."), tx + 10, ty + ih / 2, FAINT);
            text(g, Draw.fit(s.name, tw - 20), tx + 8, ty + ih + 10, sel ? TEXT : DIM);
            hit(tx, ty, tw, th, b -> {
                SkyboxManager.selected = s.name;
                m.setEnabled(true);
            });
        }
        endClip(g, cx + cw + 4, (i + cols - 1) / cols * (th + gap) - gap);
    }

    private void themes(GuiGraphics g, int cx, int cw) {
        header(g, cx, "Themes", "Colors for menu, HUD and cosmetics");
        Module custom = SkipClientClient.MODULES.get(Effects.CustomTheme.class);
        button(g, "Own colors", cx + cw - 80, y + 16, 80, 18, () -> {
            custom.setEnabled(true);
            edit(custom, page);
        });
        int top = y + 44, gap = 8, cols = 3, tw = (cw - gap * 2) / 3, th = 54, n = Theme.NAMES.length;
        beginClip(g, cx - 2, top, cw + 4, y + h - 12);
        for (int i = 0; i < n; i++) {
            int tx = cx + i % cols * (tw + gap), ty = top + i / cols * (th + gap) - Math.round(scroll), id = i;
            boolean sel = i == Theme.index && !custom.isEnabled();
            float hv = Math.max(anim("theme" + i, hover(tx, ty, tw, th), 14) * 0.5f, sel ? 1 : 0);
            Draw.card(g, tx, ty, tw, th, 8, 0xFF000000 | Theme.lerp(0x2A2A38, Theme.a(i), hv), 0xFF14141F);
            int gx = tx + 8, gw = tw - 16;
            for (int k = 0; k < gw; k += 2) g.fill(gx + k, ty + 8, gx + Math.min(gw, k + 2), ty + 28, 0xFF000000 | Theme.lerp(Theme.a(i), Theme.b(i), k / (float) gw));
            text(g, Theme.NAMES[i], tx + 9, ty + 37, sel ? TEXT : DIM);
            hit(tx, ty, tw, th, b -> {
                Theme.index = id;
                custom.setEnabled(false);
            });
        }
        endClip(g, cx + cw + 4, (n + 2) / 3 * (th + gap) - gap);
    }

    // ---------- wejscie ----------

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
        mx = (int) e.x();
        my = (int) e.y();
        if (e.button() <= 1) for (int i = hits.size() - 1; i >= 0; i--) {
            Hit t = hits.get(i);
            if (Draw.in(e.x(), e.y(), t.x, t.y, t.w, t.h)) {
                Setting.Text was = typing;
                t.click.accept(e.button());
                if (was != null && typing == was) endTyping();
                Sounds.ui("click");
                return true;
            }
        }
        return super.mouseClicked(e, twice);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (drag == null) return super.mouseDragged(e, dx, dy);
        drag.accept(frac(e.x()));
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent e) {
        if (drag == null) return super.mouseReleased(e);
        drag = null;
        if (seekTo >= 0) { // przewijamy raz, po puszczeniu
            if (tab == 1 || tab == 2) Spotify.INSTANCE.seek(seekTo); else MusicPlayer.INSTANCE.seek(seekTo);
        }
        seekTo = -1;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double sx, double sy) {
        scrollTarget -= (float) sy * 32;
        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent e) {
        if (typing != null) {
            if (e.codepoint() >= 32 && typing.value.length() < 100) typing.value += Character.toString(e.codepoint());
            return true;
        }
        if (page == MUSIC || page == WAYPOINTS || page == ACCOUNTS) {
            if (e.codepoint() >= 32 && field.length() < 300) field += Character.toString(e.codepoint());
            return true;
        }
        if (page == CONFIGS) {
            if (e.codepoint() >= 32 && configName.length() < 24) configName += Character.toString(e.codepoint());
            return true;
        }
        if (page >= MUSIC || editing != null || search.length() > 24) return super.charTyped(e);
        if (e.codepoint() >= 32) search += Character.toString(e.codepoint());
        scrollTarget = 0;
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        if (binding && editing != null) {
            editing.key = e.key() == GLFW.GLFW_KEY_ESCAPE || e.key() == GLFW.GLFW_KEY_BACKSPACE || e.key() < 0 ? 0 : e.key();
            binding = false;
            return true;
        }
        if (typing != null) {
            if (e.key() == GLFW.GLFW_KEY_BACKSPACE && !typing.value.isEmpty()) typing.value = typing.value.substring(0, typing.value.length() - 1);
            else if (e.key() == GLFW.GLFW_KEY_ESCAPE || e.key() == GLFW.GLFW_KEY_ENTER) {
                endTyping();
            }
            return true;
        }
        if (page == MUSIC && tab >= 2 || page == WAYPOINTS || page == ACCOUNTS) {
            if (e.key() == GLFW.GLFW_KEY_BACKSPACE && !field.isEmpty()) {
                field = field.substring(0, field.length() - 1);
                return true;
            }
            if (e.key() == GLFW.GLFW_KEY_V && (e.modifiers() & (GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_SUPER)) != 0) {
                field = (field + this.minecraft.keyboardHandler.getClipboard().replaceAll("[\\r\\n\\t]", " ").trim());
                if (field.length() > 300) field = field.substring(0, 300);
                return true;
            }
            if (e.key() == GLFW.GLFW_KEY_ENTER) {
                submit();
                return true;
            }
        }
        if (page == CONFIGS && e.key() == GLFW.GLFW_KEY_BACKSPACE && !configName.isEmpty()) {
            configName = configName.substring(0, configName.length() - 1);
            return true;
        }
        if (e.key() == GLFW.GLFW_KEY_BACKSPACE && !search.isEmpty()) {
            search = search.substring(0, search.length() - 1);
            return true;
        }
        if (e.key() == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            this.onClose();
            return true;
        }
        if (e.key() == GLFW.GLFW_KEY_ESCAPE && editing != null) {
            leave();
            return true;
        }
        return super.keyPressed(e);
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void removed() { Config.save(); }
}
