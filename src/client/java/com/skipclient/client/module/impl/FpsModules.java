package com.skipclient.client.module.impl;

import com.skipclient.client.SkipClientClient;
import com.skipclient.client.mc.Game;
import com.skipclient.client.mc.Opts;
import com.skipclient.client.mc.Opts.Opt;
import com.skipclient.client.module.Module;
import com.skipclient.client.module.Setting;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

/** Kazdy modul zapamietuje Twoje ustawienie gry i oddaje je po wylaczeniu. */
public class FpsModules {
    static class Option<T> extends Module {
        private final Opt<T> option;
        private final UnaryOperator<T> value;
        private T old;

        Option(String name, Category cat, String desc, Opt<T> option, UnaryOperator<T> value) {
            super(name, cat, desc);
            this.option = option;
            this.value = value;
            listed = false;
        }

        @Override
        protected void onEnable() {
            if (smart != null) smart.release(); // najpierw prawdziwe ustawienia, potem je zapamietujemy
            old = option.get();
            option.set(value.apply(old));
        }

        @Override
        protected void onDisable() {
            if (old != null) option.set(old);
            old = null;
        }
    }

    static class Number extends Module {
        private final Setting.Slider slider;
        private final Opt<Integer> option;
        private Integer old;

        Number(String name, String desc, int min, int max, int step, int def, Opt<Integer> option) {
            super(name, Category.FPS, desc);
            this.slider = add(new Setting.Slider("Value", min, max, step, def, ""));
            this.option = option;
            listed = false;
        }

        @Override
        protected void onEnable() {
            old = option.get();
            onSettingChanged();
        }

        @Override
        protected void onDisable() {
            if (old != null) option.set(old);
            old = null;
        }

        @Override
        public void onSettingChanged() {
            if (old != null) option.set(slider.geti());
        }
    }

    static class Background extends Module {
        private final Setting.Slider limit = add(new Setting.Slider("FPS in background", 10, 60, 5, 30, ""));
        private Integer old;

        Background() {
            super("Background Limiter", Category.FPS, "Oszczędza GPU, gdy gra jest w tle");
            listed = false;
        }

        @Override
        public void onTick() {
            boolean active = Game.active();
            if (!active && old == null) {
                old = Opts.FPS_LIMIT.get();
                Opts.FPS_LIMIT.set(limit.geti());
            } else if (active) onDisable();
        }

        @Override
        protected void onDisable() {
            if (old != null) Opts.FPS_LIMIT.set(old);
            old = null;
        }
    }

    private static Smart smart;

    /** Gdy FPS spada, po kolei scina drobiazgi, a gdy wraca, oddaje je. Bez przeladowania chunkow, wiec bez przyciec. */
    static class Smart extends Module {
        private final Setting.Slider target = add(new Setting.Slider("Target FPS", 30, 240, 10, 100, ""));
        private Double distance;
        private Enum<?> particles;
        private Boolean shadows;
        private int level = 0, ticks = 0, good = 0;

        Smart() {
            super("Smart FPS", Category.FPS, "Sam ścina efekty, gdy FPS spada");
            listed = false;
        }

        private static boolean free(String module) {
            for (Module m : SkipClientClient.MODULES.getModules()) if (m.name.equals(module)) return !m.isEnabled();
            return true;
        }

        void release() {
            if (distance != null) Opts.ENTITY_DISTANCE.set(distance);
            if (particles != null) Opts.PARTICLES.set(particles);
            if (shadows != null) Opts.ENTITY_SHADOWS.set(shadows);
            distance = null;
            particles = null;
            shadows = null;
            level = good = 0;
        }

        private void apply(int next) {
            release();
            level = next;
            if (level >= 1 && free("Min Particles")) {
                particles = Opts.PARTICLES.get();
                Opts.PARTICLES.set(last(particles));
            }
            if (level >= 2 && free("No Entity Shadows")) {
                shadows = Opts.ENTITY_SHADOWS.get();
                Opts.ENTITY_SHADOWS.set(false);
            }
            if (level >= 3 && free("Entity Distance")) {
                distance = Opts.ENTITY_DISTANCE.get();
                Opts.ENTITY_DISTANCE.set(0.5);
            }
        }

        @Override
        public void onTick() {
            if (++ticks % 40 != 0 || !Game.inWorld() || Game.screen() != null || !Game.active()) return;
            int fps = Game.fps(), goal = Math.min(target.geti(), Opts.FPS_LIMIT.get());
            if (fps < goal * 0.9) {
                good = 0;
                if (level < 3) apply(level + 1);
            } else if (level > 0 && ++good >= 5) apply(level - 1); // dopiero po 10 s spokoju, zeby nie skakalo
        }

        @Override protected void onDisable() { release(); }
    }

    private static Enum<?> last(Enum<?> e) {
        Enum<?>[] v = e.getDeclaringClass().getEnumConstants();
        return v[v.length - 1];
    }

    private static Enum<?> first(Enum<?> e) { return e.getDeclaringClass().getEnumConstants()[0]; }

    public static List<Module> create() {
        Module.Category F = Module.Category.FPS, V = Module.Category.VISUAL;
        List<Module> l = new ArrayList<>(List.of(
                new Number("Render Distance", "Największy wpływ na FPS", 2, 32, 1, 8, Opts.RENDER_DISTANCE),
                new Number("Simulation Distance", "Mniej pracy dla procesora", 5, 32, 1, 5, Opts.SIMULATION_DISTANCE),
                new Number("FPS Limit", "260 = bez limitu", 30, 260, 10, 260, Opts.FPS_LIMIT),
                new Background(), smart = new Smart(),
                new Number("Cloud Range", "Zasięg chmur w chunkach", 2, 128, 2, 16, Opts.CLOUD_RANGE),
                new Number("Weather Radius", "Deszcz i śnieg tylko blisko Ciebie", 3, 10, 1, 4, Opts.WEATHER_RADIUS),
                new Option<>("Fast Leaves", F, "Pełne liście, duży zysk w lesie", Opts.CUTOUT_LEAVES, v -> false),
                new Option<>("Fast Transparency", F, "Prostsza woda i szkło", Opts.TRANSPARENCY, v -> false),
                new Option<>("No Chunk Fade", F, "Chunki pojawiają się od razu", Opts.CHUNK_FADE, v -> 0.0),
                new Option<>("Vignette Off", F, "Bez ciemnych rogów z gry", Opts.VIGNETTE, v -> false),
                new Option<>("AFK Saver", F, "Mniej klatek, gdy odejdziesz od komputera", Opts.AFK_LIMIT, FpsModules::last),
                new Option<>("VSync Off", F, "Mniejszy input lag", Opts.VSYNC, v -> false),
                new Option<>("Min Particles", F, "Minimum cząsteczek", Opts.PARTICLES, FpsModules::last),
                new Option<>("Entity Distance", F, "Moby i gracze renderowani bliżej", Opts.ENTITY_DISTANCE, v -> 0.5),
                new Option<>("No Entity Shadows", F, "Bez cieni pod mobami", Opts.ENTITY_SHADOWS, v -> false),
                new Option<>("Clouds Off", F, "Bez chmur", Opts.CLOUDS, FpsModules::first),
                new Option<>("No Biome Blend", F, "Szybsze ładowanie chunków", Opts.BIOME_BLEND, v -> 0),
                new Option<>("Smooth Light Off", F, "Prostsze światło", Opts.SMOOTH_LIGHT, v -> false),
                new Option<>("No Mipmaps", F, "Mniej pamięci GPU", Opts.MIPMAPS, v -> 0),
                new Option<>("No View Bobbing", V, "Kamera nie buja się w biegu", Opts.VIEW_BOBBING, v -> false),
                new Option<>("No Hurt Tilt", V, "Ekran nie trzęsie się po ciosie", Opts.HURT_TILT, v -> 0.0),
                new Option<>("No FOV Effects", V, "FOV nie skacze przy speedzie", Opts.FOV_EFFECTS, v -> 0.0),
                new Option<>("No Screen Effects", V, "Bez falowania od nudności", Opts.SCREEN_EFFECTS, v -> 0.0),
                new Option<>("No Lightning Flash", V, "Bez błysku piorunów", Opts.HIDE_LIGHTNING, v -> true)));
        l.removeIf(m -> m instanceof Option<?> o && o.option == null || m instanceof Number n && n.option == null); // starsza gra nie ma wszystkich opcji
        return l;
    }
}
