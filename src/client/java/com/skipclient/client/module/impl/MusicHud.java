package com.skipclient.client.module.impl;

import com.skipclient.client.Theme;
import com.skipclient.client.gui.Draw;
import com.skipclient.client.gui.Fonts;
import com.skipclient.client.mc.Game;
import com.skipclient.client.module.HudWidget;
import com.skipclient.client.module.Module;
import com.skipclient.client.module.Notifier;
import com.skipclient.client.module.Setting;
import com.skipclient.client.music.Cover;
import com.skipclient.client.music.Lyrics;
import com.skipclient.client.music.Media;
import com.skipclient.client.music.MusicPlayer;
import com.skipclient.client.music.Spotify;
import com.skipclient.client.util.Files2;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;

import java.util.List;

/** Muzyka na ekranie. Dziala tak samo dla MP3 i Spotify. */
public class MusicHud {
    private static final Minecraft MC = Minecraft.getInstance();
    private static final int WHITE = 0xFFFFFFFF, DIM = 0xFFA0A0B4;
    /** Mnoznik FOV z modulu Beat FOV. */
    static float beat = 1;

    public static List<Module> create() {
        return List.of(new Playing(), new MusicBar(), new LyricsWidget(), new PlayerLink(), new Toast(), new EdgeGlow(), new BeatFov(), new Notes());
    }

    static String time(long ms) { return ms / 60000 + ":" + (ms / 1000 % 60 < 10 ? "0" : "") + ms / 1000 % 60; }

    private static String title() { return Media.exists() ? Media.title() : "Now Playing"; }
    private static String artist() { return Media.artist().isEmpty() ? "Skip Client" : Media.artist(); }

    /** Za dlugi tekst jezdzi w lewo i zaczyna od nowa. */
    static void marquee(GuiGraphics g, String s, int x, int y, int w, int color, boolean move) {
        int full = Fonts.width(s);
        if (full <= w || !move) {
            Fonts.draw(g, Draw.fit(s, w), x, y, color, true);
            return;
        }
        int loop = full + 24, off = (int) (com.skipclient.client.util.Zegar.ms() / 40 % (loop + 50)) - 50; // na starcie 2 s przerwy
        off = Math.max(0, off);
        g.enableScissor(x, y - 1, x + w, y + 10);
        Fonts.draw(g, s, x - off, y, color, true);
        Fonts.draw(g, s, x - off + loop, y, color, true);
        g.disableScissor();
    }

    private static void bar(GuiGraphics g, int x, int y, int w, int h, float f, int color) {
        Draw.round(g, x, y, w, h, h / 2, 0x40FFFFFF);
        int fw = Math.round(w * f);
        if (fw > 0) Draw.round(g, x, y, Math.max(h, fw), h, h / 2, 0xFF000000 | color);
    }

    static class Playing extends HudWidget {
        private final Setting.Mode style = add(new Setting.Mode("Style", 0, "Wide", "Card", "Vinyl", "Compact", "Island", "Cover"));
        private final Setting.Slider width = add(new Setting.Slider("Width", 100, 260, 5, 170, " px"));
        private final Setting.Bool colors = add(new Setting.Bool("Cover Colors", true));
        private final Setting.Bool scroll = add(new Setting.Bool("Scroll Long Titles", true));
        private final Setting.Bool bars = add(new Setting.Bool("Equalizer", true));
        private final Setting.Bool hide = add(new Setting.Bool("Hide When Paused", false));
        private float spin = 0, grow = 0;
        private long last = 0;

        Playing() {
            super("Now Playing", "Co teraz leci: MP3, radio, Spotify albo YouTube, 6 stylów", 50, 82);
            background.value = false;
        }

        private boolean visible() { return editing() || Media.exists() && (!hide.value || Media.isPlaying()); }

        @Override
        public int width() {
            if (!visible()) return 0;
            return switch (style.get()) {
                case "Vinyl", "Cover" -> 70;
                case "Island" -> 60 + Math.round(grow * (width.geti() - 60));
                default -> width.geti();
            };
        }

        @Override
        public int height() {
            return switch (style.get()) {
                case "Wide" -> 48;
                case "Vinyl" -> 82;
                case "Cover" -> 96;
                case "Compact" -> 12;
                case "Island" -> 16;
                default -> 30;
            };
        }

        private void equalizer(GuiGraphics g, int x, int y, int w, int h, int a, int b, float alpha) {
            if (!bars.value) return;
            float[] v = Media.bands();
            int n = Math.max(3, Math.min(v.length, w / 4));
            for (int i = 0; i < n; i++) {
                int bx = x + w * i / n, bh = 1 + Math.round(v[i * v.length / n] * (h - 1));
                g.fill(bx, y + h - bh, bx + Math.max(1, w / n - 1), y + h, Draw.alpha(Theme.lerp(a, b, i / (float) n), alpha));
            }
        }

        private void cover(GuiGraphics g, int x, int y, int s, int color) {
            Identifier id = Cover.getSquare();
            if (id != null) {
                Draw.tex(g, id, x, y, s, s, WHITE);
                return;
            }
            Draw.round(g, x, y, s, s, s / 5, 0xFF000000 | Theme.lerp(color, 0x101018, 0.55f));
            Draw.icon(g, "music", x + s / 2, y + s / 2, s / 2, WHITE);
        }

        @Override
        protected void draw(GuiGraphics g) {
            long now = com.skipclient.client.util.Zegar.ns();
            float dt = last == 0 ? 0 : Math.min(0.1f, (now - last) / 1e9f);
            last = now;
            if (Media.isPlaying()) spin += dt;
            int a = colors.value ? Cover.color(Theme.a()) : Theme.a(), b = colors.value ? Theme.lerp(a, 0xFFFFFF, 0.45f) : Theme.b();
            int w = width(), h = height();
            float f = Media.progress();
            boolean mv = scroll.value;
            switch (style.get()) {
                case "Wide" -> {
                    // tlo w kolorach okladki, w nim equalizer
                    Draw.round(g, -4, -3, w + 8, h + 6, 9, Draw.alpha(Theme.lerp(a, 0x07070C, 0.80f), 0.88f));
                    equalizer(g, 55, 12, w - 57, 25, a, b, 0.24f);
                    cover(g, 0, 0, 48, a);
                    marquee(g, title(), 55, 3, w - 57, WHITE, mv);
                    Fonts.draw(g, Draw.fit(artist(), w - 57), 55, 14, DIM, true);
                    Fonts.draw(g, time(Media.positionMs()), 55, 28, DIM, true);
                    String d = Media.durationMs() <= 0 ? "LIVE" : time(Media.durationMs());
                    Fonts.draw(g, d, w - 2 - Fonts.width(d), 28, DIM, true);
                    bar(g, 55, 40, w - 57, 4, f, b);
                }
                case "Vinyl" -> {
                    Draw.glow(g, 35, 30, Math.round(40 * (1 + Media.bass() * 0.35f)), a, 0.6f);
                    Draw.disc(g, 35, 30, 30, spin, Cover.get());
                    Fonts.draw(g, Draw.fit(title(), 70), 35 - Fonts.width(Draw.fit(title(), 70)) / 2, 64, WHITE, true);
                    bar(g, 5, 76, 60, 3, f, b);
                }
                case "Cover" -> {
                    cover(g, 0, 0, 70, a);
                    marquee(g, title(), 0, 74, 70, WHITE, mv);
                    Fonts.draw(g, Draw.fit(artist(), 70), 0, 84, DIM, true);
                    bar(g, 0, 94, 70, 2, f, b);
                }
                case "Compact" -> {
                    Draw.round(g, -3, -2, w + 6, 16, 8, 0xB00B0B12);
                    equalizer(g, 4, 1, 16, 10, a, b, 1);
                    marquee(g, title() + "  " + artist(), 25, 2, w - 30, WHITE, mv);
                }
                case "Island" -> {
                    // rozwija sie na kilka sekund po zmianie utworu
                    if (!shown.equals(title())) {
                        shown = title();
                        shownAt = com.skipclient.client.util.Zegar.ms();
                    }
                    grow = Draw.ease(grow, com.skipclient.client.util.Zegar.ms() - shownAt < 5000 || editing() ? 1 : 0, 9);
                    Draw.round(g, -2, -1, w + 4, 18, 9, 0xF0050508);
                    cover(g, 2, 2, 12, a);
                    equalizer(g, w - 20, 3, 16, 10, a, b, 1);
                    if (grow > 0.3f) marquee(g, title() + "  " + artist(), 18, 4, w - 42, Draw.alpha(0xFFFFFF, grow), mv);
                }
                default -> {
                    Draw.round(g, -4, -3, w + 8, h + 6, 6, 0x8C0B0B12);
                    Draw.disc(g, 15, 15, 15, spin, Cover.get());
                    marquee(g, title(), 36, 0, w - 38, WHITE, mv);
                    Fonts.draw(g, Draw.fit(artist(), w - 38), 36, 11, DIM, true);
                    bar(g, 36, 25, w - 38, 3, f, b);
                }
            }
        }

        private String shown = "";
        private long shownAt = 0;
    }

    static class MusicBar extends HudWidget {
        private final Setting.Slider width = add(new Setting.Slider("Width", 120, 500, 10, 260, " px"));

        MusicBar() {
            super("Music Bar", "Cienki pasek z tytułem i postępem", 50, 8);
            background.value = false;
        }

        @Override public int width() { return Media.exists() || editing() ? width.geti() : 0; }
        @Override public int height() { return 12; }

        @Override
        protected void draw(GuiGraphics g) {
            int w = width(), fw = Math.round(w * Media.progress());
            Draw.round(g, 0, 0, w, 12, 4, 0x900B0B12);
            for (int i = 0; i < fw; i += 4) g.fill(i, 10, Math.min(fw, i + 4), 12, 0xFF000000 | Theme.mix(i / (float) w));
            String t = time(Media.positionMs()) + (Media.durationMs() <= 0 ? "" : " / " + time(Media.durationMs()));
            int tw = Fonts.width(t);
            marquee(g, title() + (Media.artist().isEmpty() ? "" : "  -  " + Media.artist()), 5, 1, w - tw - 16, WHITE, true);
            Fonts.draw(g, t, w - tw - 4, 1, DIM, true);
        }
    }

    static class LyricsWidget extends HudWidget {
        private final Setting.Slider width = add(new Setting.Slider("Width", 120, 400, 10, 240, " px"));
        private final Setting.Slider shift = add(new Setting.Slider("Delay", -3, 3, 0.1, 0, " s"));
        private float pos = 0;

        LyricsWidget() {
            super("Lyrics", "Tekst piosenki z pliku .lrc obok MP3", 50, 64);
            background.value = false;
            add(new Setting.Action("Open Music Folder", () -> Files2.open(MusicPlayer.dir())));
        }

        @Override public int width() { return editing() || Media.exists() && !Lyrics.get().isEmpty() ? width.geti() : 0; }
        @Override public int height() { return 36; }

        @Override
        protected void draw(GuiGraphics g) {
            var l = Lyrics.get();
            int w = width(), i = Lyrics.index(l, Media.positionMs() - Math.round(shift.value * 1000));
            if (l.isEmpty()) {
                Fonts.draw(g, "Lyrics", (w - Fonts.width("Lyrics")) / 2, 14, WHITE, true);
                return;
            }
            pos = Math.abs(pos - i) > 3 ? i : Draw.ease(pos, i, 9);
            g.enableScissor(0, 0, w, 36);
            for (int k = Math.max(0, i - 2); k <= Math.min(l.size() - 1, i + 2); k++) {
                float d = k - pos, near = Math.max(0, 1 - Math.abs(d));
                String s = Draw.fit(l.get(k).text(), w);
                Fonts.draw(g, s, (w - Fonts.width(s)) / 2, 14 + Math.round(d * 13), Draw.alpha(Theme.lerp(0xB8B8C8, Theme.b(), near), 0.35f + 0.65f * near), true);
            }
            g.disableScissor();
        }
    }

    public static class PlayerLink extends Module {
        private final Setting.Mode source = add(new Setting.Mode("Source", 0, "Spotify", "YouTube", "Any Player"));
        private final Setting.Bool bars = add(new Setting.Bool("Animated Bars", true));

        PlayerLink() {
            super("Player Link", Category.SOUND, "Łączy się ze Spotify albo YouTube na Twoim komputerze");
            listed = false;
            add(new Setting.Action("Reconnect", () -> {
                if (!isEnabled()) setEnabled(true);
                else Spotify.INSTANCE.connect();
            }));
        }

        /** 0 = Spotify, 1 = YouTube, 2 = cokolwiek gra. */
        public int source() { return source.index; }

        public void connect(int to) {
            source.index = to;
            onSettingChanged();
            setEnabled(true);
        }

        @Override
        protected void onEnable() {
            onSettingChanged();
            Spotify.INSTANCE.connect();
        }

        @Override protected void onDisable() { Spotify.INSTANCE.disconnect(); }

        @Override
        public void onSettingChanged() {
            Spotify.INSTANCE.source = source.index == 0 ? "spotify" : source.index == 1 ? "browser" : "any";
            Media.animateSpotify = bars.value;
        }
    }

    static class Toast extends Module {
        private String shown = "";

        Toast() {
            super("Track Toast", Category.SOUND, "Powiadomienie z tytułem, gdy zmieni się utwór");
            listed = false;
        }

        @Override
        public void onTick() {
            if (!Media.isPlaying() || Media.title().equals(shown)) return;
            shown = Media.title();
            Notifier.push("Now: " + shown, true);
        }
    }

    static class EdgeGlow extends Module {
        private final Setting.Slider power = add(new Setting.Slider("Strength", 0.1, 1, 0.05, 0.6, ""));
        private final Setting.Bool cover = add(new Setting.Bool("Cover Colors", false));
        private float v = 0;

        EdgeGlow() {
            super("Music Glow", Category.VISUAL, "Krawędzie ekranu świecą do bitu");
            listed = false;
        }

        @Override
        public void onRenderUnder(GuiGraphics g) {
            v = Draw.ease(v, Media.isPlaying() ? Math.min(1, Media.bass() * 1.3f) : 0, 14);
            if (v < 0.02f || Game.screen() != null) return;
            int w = g.guiWidth(), h = g.guiHeight(), n = 6;
            for (int i = 0; i <= n; i++) for (int s = 0; s < 2; s++) {
                int c = cover.value ? Cover.color(Theme.a()) : Theme.mix(i / (float) n);
                Draw.glow(g, w * i / n, s * h, Math.round(h * 0.26f * (0.7f + 0.5f * v)), c, v * power.getf());
                if (i % 2 == 0) Draw.glow(g, s * w, h * i / n, Math.round(h * 0.26f * (0.7f + 0.5f * v)), c, v * power.getf());
            }
        }
    }

    static class BeatFov extends Module {
        private final Setting.Slider power = add(new Setting.Slider("Strength", 1, 10, 0.5, 3, "%"));

        BeatFov() { super("Beat FOV", Category.VISUAL, "Kamera delikatnie pulsuje do bitu"); }

        @Override
        public void onRenderUnder(GuiGraphics g) { beat = Draw.ease(beat, 1 + (Media.isPlaying() ? Media.bass() * power.getf() / 100 : 0), 16); }

        @Override protected void onDisable() { beat = 1; }
    }

    static class Notes extends Module {
        private final Setting.Slider amount = add(new Setting.Slider("Amount", 1, 5, 1, 2, ""));
        private final java.util.Random rnd = new java.util.Random();
        private float before = 0;

        Notes() {
            super("Music Notes", Category.COSMETIC, "Nutki wylatują z Ciebie w rytm muzyki");
            listed = false;
        }

        @Override
        public void onTick() {
            float b = Media.isPlaying() ? Media.bass() : 0;
            if (MC.level != null && MC.player != null && !MC.isPaused() && b > 0.35f && b > before + 0.05f) for (int i = 0; i < amount.geti(); i++) {
                MC.level.addParticle(ParticleTypes.NOTE, MC.player.getX() + rnd.nextGaussian() * 0.5, MC.player.getY() + 1.6 + rnd.nextDouble() * 0.7,
                        MC.player.getZ() + rnd.nextGaussian() * 0.5, rnd.nextDouble(), 0, 0);
            }
            before = b;
        }
    }
}
