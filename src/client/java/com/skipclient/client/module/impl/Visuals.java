package com.skipclient.client.module.impl;

import com.skipclient.client.Theme;
import com.skipclient.client.gui.Draw;
import com.skipclient.client.module.Module;
import com.skipclient.client.module.Setting;
import com.skipclient.client.sky.SkyboxManager;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.InteractionResult;

import java.util.List;
import java.util.Random;

public class Visuals {
    private static final Minecraft MC = Minecraft.getInstance();
    private static final Random RND = new Random();
    /** Wymuszona pora dnia w tickach albo -1. Czyta ja ClientLevelDataMixin. */
    public static volatile long forcedTime = -1;
    /** Chowa zwykly celownik, gdy dziala nasz. */
    public static boolean customCrosshair = false;

    public static List<Module> create() {
        return List.of(new MotionBlurModule(), new Skybox(), new WorldTime(), new AmbientTint(), new AmbientParticles(),
                new HitParticles(), new HitMarker(), new LowHealth(), new CinematicCamera(), new MenuStyle(), new ViewModelModule(), new Fullbright(), new Crosshair());
    }

    /** Prawdziwy czas swiata, nawet gdy World Time pokazuje inny. */
    static long realTime() {
        long f = forcedTime;
        forcedTime = -1;
        try {
            return MC.level.getDayTime();
        } finally {
            forcedTime = f;
        }
    }

    static ParticleOptions particle(String s) {
        return switch (s) {
            case "Fireflies" -> ParticleTypes.FIREFLY;
            case "Petals" -> ParticleTypes.CHERRY_LEAVES;
            case "Snow" -> ParticleTypes.SNOWFLAKE;
            case "Souls" -> ParticleTypes.SOUL_FIRE_FLAME;
            case "Flames" -> ParticleTypes.FLAME;
            case "Hearts" -> ParticleTypes.HEART;
            case "Notes" -> ParticleTypes.NOTE;
            case "Magic" -> ParticleTypes.ENCHANTED_HIT;
            case "Crit" -> ParticleTypes.CRIT;
            case "Totem" -> ParticleTypes.TOTEM_OF_UNDYING;
            default -> ParticleTypes.END_ROD;
        };
    }

    static class Skybox extends Module {
        private final Setting.Slider speed = add(new Setting.Slider("Rotation", 0, 5, 0.1, 0.5, " deg/s"));
        private final Setting.Slider light = add(new Setting.Slider("Brightness", 0.2, 1, 0.05, 1, ""));

        Skybox() { super("Custom Skybox", Category.VISUAL, "Wybierz niebo w zakładce Skybox"); }

        @Override protected void onEnable() { SkyboxManager.enabled = true; onSettingChanged(); }
        @Override protected void onDisable() { SkyboxManager.enabled = false; }

        @Override
        public void onTick() { onSettingChanged(); }

        @Override
        public void onSettingChanged() {
            SkyboxManager.speed = speed.getf();
            SkyboxManager.brightness = light.getf();
        }
    }

    static class WorldTime extends Module {
        private final Setting.Mode mode = add(new Setting.Mode("Time", 3, "Day", "Noon", "Sunset", "Night", "Sunrise", "Custom", "Fast Cycle"));
        private final Setting.Slider custom = add(new Setting.Slider("Custom Time", 0, 24000, 100, 18000, ""));
        private long cycle = 0;

        WorldTime() { super("World Time", Category.VISUAL, "Dzień albo noc bez końca, tylko u Ciebie"); }

        @Override
        public void onTick() {
            forcedTime = switch (mode.get()) {
                case "Day" -> 1000;
                case "Noon" -> 6000;
                case "Sunset" -> 12800;
                case "Night" -> 18000;
                case "Sunrise" -> 23200;
                case "Custom" -> custom.geti();
                default -> cycle = (cycle + 20) % 24000;
            };
        }

        @Override protected void onDisable() { forcedTime = -1; }
    }

    static class AmbientTint extends Module {
        private final Setting.Mode color = add(new Setting.Mode("Color", 0, "Theme", "Warm", "Cold", "Purple", "Green"));
        private final Setting.Slider power = add(new Setting.Slider("Strength", 0.05, 0.6, 0.01, 0.25, ""));

        AmbientTint() { super("Ambient", Category.VISUAL, "Kolorowy klimat na ekranie"); }

        @Override
        public void onRenderUnder(GuiGraphics g) {
            if (MC.player == null) return;
            int a, b;
            switch (color.get()) {
                case "Warm" -> { a = 0xFF8A3D; b = 0xFF4D6D; }
                case "Cold" -> { a = 0x3D9BFF; b = 0x7CE7FF; }
                case "Purple" -> { a = 0xA45BFF; b = 0xFF5BD8; }
                case "Green" -> { a = 0x3DDC84; b = 0xC6FF3D; }
                default -> { a = Theme.a(); b = Theme.b(); }
            }
            int w = g.guiWidth(), h = g.guiHeight();
            float p = power.getf(), t = (System.currentTimeMillis() % 1000000L) / 1000f;
            g.fillGradient(0, 0, w, h, Draw.alpha(a, p * 0.25f), Draw.alpha(b, p * 0.25f));
            int r = (int) (w * 0.55);
            float s = (float) Math.sin(t * 0.4) * 0.05f;
            Draw.glow(g, 0, Math.round(h * (0.2f + s)), r, a, p);
            Draw.glow(g, w, Math.round(h * (0.8f - s)), r, b, p);
        }
    }

    static class AmbientParticles extends Module {
        private final Setting.Mode type = add(new Setting.Mode("Type", 0, "Fireflies", "Petals", "Snow", "Souls", "Stars"));
        private final Setting.Slider amount = add(new Setting.Slider("Amount", 1, 20, 1, 4, ""));

        AmbientParticles() { super("Ambient Particles", Category.VISUAL, "Świetliki, płatki albo śnieg wokół Ciebie"); }

        @Override
        public void onTick() {
            if (MC.level == null || MC.player == null || MC.isPaused()) return;
            for (int i = 0; i < amount.geti(); i++) {
                MC.level.addParticle(particle(type.get()), MC.player.getX() + RND.nextGaussian() * 9,
                        MC.player.getY() + 1 + RND.nextDouble() * 6, MC.player.getZ() + RND.nextGaussian() * 9,
                        RND.nextGaussian() * 0.01, -0.01, RND.nextGaussian() * 0.01);
            }
        }
    }

    static class HitParticles extends Module {
        private final Setting.Mode type = add(new Setting.Mode("Type", 0, "Hearts", "Crit", "Magic", "Totem", "Flames", "Souls", "Stars", "Notes"));
        private final Setting.Slider amount = add(new Setting.Slider("Amount", 1, 40, 1, 10, ""));

        HitParticles() {
            super("Hit Particles", Category.VISUAL, "Efekt po trafieniu");
            AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
                if (isEnabled() && world.isClientSide()) for (int i = 0; i < amount.geti(); i++) {
                    world.addParticle(particle(type.get()), entity.getX() + RND.nextGaussian() * 0.35,
                            entity.getY() + entity.getBbHeight() * (0.3 + RND.nextDouble() * 0.6), entity.getZ() + RND.nextGaussian() * 0.35,
                            RND.nextGaussian() * 0.15, RND.nextDouble() * 0.2, RND.nextGaussian() * 0.15);
                }
                return InteractionResult.PASS;
            });
        }
    }

    static class HitMarker extends Module {
        private final Setting.Slider size = add(new Setting.Slider("Size", 3, 14, 1, 6, " px"));
        private final Setting.Slider time = add(new Setting.Slider("Duration", 100, 800, 50, 300, " ms"));
        private final Setting.Mode color = add(new Setting.Mode("Color", 0, "White", "Theme", "Red"));

        HitMarker() {
            super("Hit Marker", Category.VISUAL, "Krzyżyk na celowniku po trafieniu");
            listed = false;
        }

        @Override
        public void onRender(GuiGraphics g) {
            float p = 1 - (System.currentTimeMillis() - HudWidgets.lastHit) / time.getf();
            if (p <= 0 || MC.screen != null || MC.options.hideGui) return;
            int c = Draw.alpha(switch (color.get()) { case "Theme" -> Theme.b(); case "Red" -> 0xFF3D4D; default -> 0xFFFFFF; }, p);
            int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2, from = 3 + Math.round((1 - p) * 3);
            for (int i = 0; i < size.geti(); i++) {
                int d = from + i;
                g.fill(cx - d - 1, cy - d - 1, cx - d, cy - d, c);
                g.fill(cx + d, cy - d - 1, cx + d + 1, cy - d, c);
                g.fill(cx - d - 1, cy + d, cx - d, cy + d + 1, c);
                g.fill(cx + d, cy + d, cx + d + 1, cy + d + 1, c);
            }
        }
    }

    static class LowHealth extends Module {
        private final Setting.Slider below = add(new Setting.Slider("Below", 1, 10, 0.5, 4, " hearts"));
        private final Setting.Slider power = add(new Setting.Slider("Strength", 0.1, 1, 0.05, 0.6, ""));

        LowHealth() {
            super("Low Health", Category.VISUAL, "Czerwone krawędzie, gdy masz mało HP");
            listed = false;
        }

        @Override
        public void onRender(GuiGraphics g) {
            if (MC.player == null || MC.screen != null) return;
            float hearts = MC.player.getHealth() / 2;
            if (hearts <= 0 || hearts > below.value) return;
            float pulse = 0.7f + 0.3f * (float) Math.sin(System.currentTimeMillis() % 100000L / 180.0);
            float a = power.getf() * pulse * (0.4f + 0.6f * (1 - hearts / below.getf()));
            int w = g.guiWidth(), h = g.guiHeight(), r = h / 2;
            for (int x : new int[]{0, w}) for (int y : new int[]{0, h / 2, h}) Draw.glow(g, x, y, r, 0xFF1530, a);
        }
    }

    static class CinematicCamera extends Module {
        CinematicCamera() { super("Cinematic Camera", Category.VISUAL, "Płynny ruch kamery jak na filmach"); }

        @Override protected void onEnable() { MC.options.smoothCamera = true; }
        @Override protected void onDisable() { MC.options.smoothCamera = false; }
    }

    /** Wyglad menu pod Right Shift. */
    public static class MenuStyle extends Module {
        public static float aura = 1, opacity = 0.95f, speed = 1;
        public static boolean beat = true;
        private static MenuStyle self;
        private final Setting.Mode font = add(new Setting.Mode("Font", 0, "Smooth", "Minecraft"));
        private final Setting.Slider power = add(new Setting.Slider("Aura", 0, 2, 0.1, 1.3, "x"));
        private final Setting.Slider fast = add(new Setting.Slider("Aura Speed", 0.2, 4, 0.1, 1, "x"));
        private final Setting.Slider panel = add(new Setting.Slider("Panel Opacity", 40, 100, 5, 85, "%"));
        private final Setting.Bool music = add(new Setting.Bool("React To Music", true));

        MenuStyle() {
            super("Menu Style", Category.VISUAL, "Czcionka, siła aury i przezroczystość menu");
            listed = false;
            self = this;
        }

        /** Dziala tez przy wylaczonym module. */
        public static boolean smoothFont() { return self == null || self.font.index == 0; }

        @Override protected void onEnable() { onSettingChanged(); }

        @Override
        protected void onDisable() {
            aura = speed = 1;
            opacity = 0.95f;
            beat = true;
        }

        @Override
        public void onSettingChanged() {
            if (!isEnabled()) return;
            aura = power.getf();
            speed = fast.getf();
            opacity = panel.getf() / 100;
            beat = music.value;
        }
    }

    static class Fullbright extends Module {
        private Double old;

        Fullbright() { super("Fullbright", Category.VISUAL, "Jasno w jaskiniach i w nocy"); }

        @Override
        protected void onEnable() {
            var gamma = MC.options.gamma();
            old = gamma.get();
            gamma.value = 15.0; // pole, bo set() nie przepuszcza wiecej niz 1.0
        }

        @Override
        protected void onDisable() {
            if (old != null) MC.options.gamma().set(old);
            old = null;
        }
    }

    static class Crosshair extends Module {
        private final Setting.Slider size = add(new Setting.Slider("Size", 1, 15, 1, 4, " px"));
        private final Setting.Slider gap = add(new Setting.Slider("Gap", 0, 10, 1, 2, " px"));
        private final Setting.Slider thick = add(new Setting.Slider("Thickness", 1, 4, 1, 1, " px"));
        private final Setting.Bool dot = add(new Setting.Bool("Dot", true));
        private final Setting.Bool tee = add(new Setting.Bool("T Shape", false));
        private final Setting.Bool outline = add(new Setting.Bool("Outline", true));
        private final Setting.Mode color = add(new Setting.Mode("Color", 0, "Theme", "White", "Green", "Red", "Yellow", "Rainbow"));
        private final Setting.Slider opacity = add(new Setting.Slider("Opacity", 20, 100, 5, 100, "%"));
        private final Setting.Bool dynamic = add(new Setting.Bool("Dynamic Gap", false));
        private final Setting.Bool flash = add(new Setting.Bool("Flash On Hit", true));
        private float spread = 0;

        Crosshair() {
            super("Custom Crosshair", Category.VISUAL, "Własny celownik zamiast zwykłego");
            listed = false;
        }

        @Override protected void onEnable() { customCrosshair = true; }
        @Override protected void onDisable() { customCrosshair = false; }

        private void part(GuiGraphics g, int x, int y, int w, int h, int c) {
            if (outline.value) g.fill(x - 1, y - 1, x + w + 1, y + h + 1, Draw.alpha(0, 0.63f * opacity.getf() / 100));
            g.fill(x, y, x + w, y + h, c);
        }

        @Override
        public void onRender(GuiGraphics g) {
            if (MC.player == null || MC.screen != null || MC.options.hideGui || !MC.options.getCameraType().isFirstPerson()) return;
            int c = switch (color.get()) {
                case "White" -> 0xFFFFFF;
                case "Green" -> 0x3DFF7A;
                case "Red" -> 0xFF3D4D;
                case "Yellow" -> 0xFFE03D;
                case "Rainbow" -> Theme.hsv(System.currentTimeMillis() % 4000L / 4000f, 0.7f, 1);
                default -> Theme.a();
            };
            if (flash.value && System.currentTimeMillis() - HudWidgets.lastHit < 150) c = 0xFF2B3D;
            c = Draw.alpha(c, opacity.getf() / 100);
            double dx = MC.player.getX() - MC.player.xo, dz = MC.player.getZ() - MC.player.zo;
            spread = Draw.ease(spread, dynamic.value ? (float) Math.min(6, Math.sqrt(dx * dx + dz * dz) * 18) : 0, 12);
            int t = thick.geti(), s = size.geti(), p = gap.geti() + Math.round(spread);
            int x = (g.guiWidth() - t) / 2, y = (g.guiHeight() - t) / 2;
            part(g, x - p - s, y, s, t, c);
            part(g, x + t + p, y, s, t, c);
            part(g, x, y + t + p, t, s, c);
            if (!tee.value) part(g, x, y - p - s, t, s, c);
            if (dot.value) part(g, x, y, t, t, c);
        }
    }

    public static class ToggleSprint extends Module {
        public ToggleSprint() { super("Toggle Sprint", Category.GAMEPLAY, "Sprint bez trzymania klawisza"); }

        @Override public void onTick() { if (MC.player != null && MC.screen == null) MC.options.keySprint.setDown(true); }
        @Override protected void onDisable() { MC.options.keySprint.setDown(false); }
    }
}
