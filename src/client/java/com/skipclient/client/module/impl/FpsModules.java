package com.skipclient.client.module.impl;

import com.skipclient.client.SkipClientClient;
import com.skipclient.client.module.Module;
import com.skipclient.client.module.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.server.level.ParticleStatus;

import java.util.List;
import java.util.function.Function;
import java.util.function.UnaryOperator;

/** Kazdy modul zapamietuje Twoje ustawienie gry i oddaje je po wylaczeniu. */
public class FpsModules {
    private static Options o() { return Minecraft.getInstance().options; }

    static class Option<T> extends Module {
        private final Function<Options, OptionInstance<T>> option;
        private final UnaryOperator<T> value;
        private T old;

        Option(String name, Category cat, String desc, Function<Options, OptionInstance<T>> option, UnaryOperator<T> value) {
            super(name, cat, desc);
            this.option = option;
            this.value = value;
            listed = false;
        }

        @Override
        protected void onEnable() {
            if (smart != null) smart.release(); // najpierw prawdziwe ustawienia, potem je zapamietujemy
            old = option.apply(o()).get();
            option.apply(o()).set(value.apply(old));
        }

        @Override
        protected void onDisable() {
            if (old != null) option.apply(o()).set(old);
            old = null;
        }
    }

    static class Number extends Module {
        private final Setting.Slider slider;
        private final Function<Options, OptionInstance<Integer>> option;
        private Integer old;

        Number(String name, String desc, int min, int max, int step, int def, Function<Options, OptionInstance<Integer>> option) {
            super(name, Category.FPS, desc);
            this.slider = add(new Setting.Slider("Value", min, max, step, def, ""));
            this.option = option;
            listed = false;
        }

        @Override
        protected void onEnable() {
            old = option.apply(o()).get();
            onSettingChanged();
        }

        @Override
        protected void onDisable() {
            if (old != null) option.apply(o()).set(old);
            old = null;
        }

        @Override
        public void onSettingChanged() {
            if (old != null) option.apply(o()).set(slider.geti());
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
            boolean active = Minecraft.getInstance().isWindowActive();
            if (!active && old == null) {
                old = o().framerateLimit().get();
                o().framerateLimit().set(limit.geti());
            } else if (active) onDisable();
        }

        @Override
        protected void onDisable() {
            if (old != null) o().framerateLimit().set(old);
            old = null;
        }
    }

    private static Smart smart;

    /** Gdy FPS spada, po kolei scina drobiazgi, a gdy wraca, oddaje je. Bez przeladowania chunkow, wiec bez przyciec. */
    static class Smart extends Module {
        private final Setting.Slider target = add(new Setting.Slider("Target FPS", 30, 240, 10, 100, ""));
        private Double distance;
        private ParticleStatus particles;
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
            if (distance != null) o().entityDistanceScaling().set(distance);
            if (particles != null) o().particles().set(particles);
            if (shadows != null) o().entityShadows().set(shadows);
            distance = null;
            particles = null;
            shadows = null;
            level = good = 0;
        }

        private void apply(int next) {
            release();
            level = next;
            if (level >= 1 && free("Min Particles")) {
                particles = o().particles().get();
                o().particles().set(last(particles));
            }
            if (level >= 2 && free("No Entity Shadows")) {
                shadows = o().entityShadows().get();
                o().entityShadows().set(false);
            }
            if (level >= 3 && free("Entity Distance")) {
                distance = o().entityDistanceScaling().get();
                o().entityDistanceScaling().set(0.5);
            }
        }

        @Override
        public void onTick() {
            Minecraft mc = Minecraft.getInstance();
            if (++ticks % 40 != 0 || mc.level == null || mc.screen != null || !mc.isWindowActive()) return;
            int fps = mc.getFps(), goal = Math.min(target.geti(), o().framerateLimit().get());
            if (fps < goal * 0.9) {
                good = 0;
                if (level < 3) apply(level + 1);
            } else if (level > 0 && ++good >= 5) apply(level - 1); // dopiero po 10 s spokoju, zeby nie skakalo
        }

        @Override protected void onDisable() { release(); }
    }

    @SuppressWarnings("unchecked")
    private static <E extends Enum<E>> E last(E e) {
        E[] v = e.getDeclaringClass().getEnumConstants();
        return v[v.length - 1];
    }

    private static <E extends Enum<E>> E first(E e) { return e.getDeclaringClass().getEnumConstants()[0]; }

    public static List<Module> create() {
        Module.Category F = Module.Category.FPS, V = Module.Category.VISUAL;
        return List.of(
                new Number("Render Distance", "Największy wpływ na FPS", 2, 32, 1, 8, Options::renderDistance),
                new Number("Simulation Distance", "Mniej pracy dla procesora", 5, 32, 1, 5, Options::simulationDistance),
                new Number("FPS Limit", "260 = bez limitu", 30, 260, 10, 260, Options::framerateLimit),
                new Background(), smart = new Smart(),
                new Number("Cloud Range", "Zasięg chmur w chunkach", 2, 128, 2, 16, Options::cloudRange),
                new Number("Weather Radius", "Deszcz i śnieg tylko blisko Ciebie", 3, 10, 1, 4, Options::weatherRadius),
                new Option<>("Fast Leaves", F, "Pełne liście, duży zysk w lesie", Options::cutoutLeaves, v -> false),
                new Option<>("Fast Transparency", F, "Prostsza woda i szkło", Options::improvedTransparency, v -> false),
                new Option<>("No Chunk Fade", F, "Chunki pojawiają się od razu", Options::chunkSectionFadeInTime, v -> 0.0),
                new Option<>("Vignette Off", F, "Bez ciemnych rogów z gry", Options::vignette, v -> false),
                new Option<>("AFK Saver", F, "Mniej klatek, gdy odejdziesz od komputera", Options::inactivityFpsLimit, FpsModules::last),
                new Option<>("VSync Off", F, "Mniejszy input lag", Options::enableVsync, v -> false),
                new Option<>("Min Particles", F, "Minimum cząsteczek", Options::particles, FpsModules::last),
                new Option<>("Entity Distance", F, "Moby i gracze renderowani bliżej", Options::entityDistanceScaling, v -> 0.5),
                new Option<>("No Entity Shadows", F, "Bez cieni pod mobami", Options::entityShadows, v -> false),
                new Option<>("Clouds Off", F, "Bez chmur", Options::cloudStatus, FpsModules::first),
                new Option<>("No Biome Blend", F, "Szybsze ładowanie chunków", Options::biomeBlendRadius, v -> 0),
                new Option<>("Smooth Light Off", F, "Prostsze światło", Options::ambientOcclusion, v -> false),
                new Option<>("No Mipmaps", F, "Mniej pamięci GPU", Options::mipmapLevels, v -> 0),
                new Option<>("No View Bobbing", V, "Kamera nie buja się w biegu", Options::bobView, v -> false),
                new Option<>("No Hurt Tilt", V, "Ekran nie trzęsie się po ciosie", Options::damageTiltStrength, v -> 0.0),
                new Option<>("No FOV Effects", V, "FOV nie skacze przy speedzie", Options::fovEffectScale, v -> 0.0),
                new Option<>("No Screen Effects", V, "Bez falowania od nudności", Options::screenEffectScale, v -> 0.0),
                new Option<>("No Lightning Flash", V, "Bez błysku piorunów", Options::hideLightningFlash, v -> true));
    }
}
