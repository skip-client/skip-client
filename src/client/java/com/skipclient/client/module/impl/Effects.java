package com.skipclient.client.module.impl;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.skipclient.client.Theme;
import com.skipclient.client.cosmetic.Totems;
import com.skipclient.client.gui.Draw;
import com.skipclient.client.module.Module;
import com.skipclient.client.module.Setting;
import com.skipclient.client.music.Cover;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Druga paczka efektow. Wszystko tylko na Twoim ekranie. */
public class Effects {
    private static final Minecraft MC = Minecraft.getInstance();
    private static final Random RND = new Random();
    private static final String[] PARTICLES = {"Totem", "Stars", "Hearts", "Flames", "Souls", "Magic", "Crit", "Notes", "Petals", "Snow"};
    private static TotemPop totem;
    private static Swing swing;
    private static Shield shield;
    private static Fire fire;
    private static Weather weather;
    private static Fov fov;

    public static List<Module> create() {
        return List.of(totem = new TotemPop(), new KillEffect(), new JumpCircles(), new HurtFlash(), new SpeedLines(), new Vignette(), new Frame(), new Bars(),
                swing = new Swing(), shield = new Shield(), fire = new Fire(), weather = new Weather(), fov = new Fov(), new Outline(), new CustomTheme(), new Waypoints(), new MainMenu(), new CleanHud());
    }

    private static String[] colors() { return new String[]{"Theme", "White", "Red", "Rainbow"}; }

    private static int color(Setting.Mode m) {
        return switch (m.get()) {
            case "White" -> 0xFFFFFF;
            case "Red" -> 0xFF2B45;
            case "Black" -> 0;
            case "Rainbow" -> Theme.hsv(System.currentTimeMillis() % 5000L / 5000f, 0.65f, 1);
            default -> Theme.a();
        };
    }

    private static void spawn(String type, double x, double y, double z, double vx, double vy, double vz) {
        ParticleOptions p = Visuals.particle(type);
        if (MC.level != null) MC.level.addParticle(p, x, y, z, vx, vy, vz);
    }

    // ---------- totem ----------

    /** Wlasna animacja pekajacego totemu zamiast zwyklej. */
    static class TotemPop extends Module {
        private final Setting.Mode style = add(new Setting.Mode("Animation", 0, "Burst", "Spin", "Drop", "Zoom", "Small", "None"));
        private final Setting.Slider size = add(new Setting.Slider("Size", 0.3, 2, 0.1, 1, "x"));
        private final Setting.Slider time = add(new Setting.Slider("Duration", 0.5, 3, 0.1, 1.6, " s"));
        private final Setting.Mode particle = add(new Setting.Mode("Particles", 0, PARTICLES));
        private final Setting.Slider amount = add(new Setting.Slider("Amount", 0, 150, 5, 60, ""));
        private final Setting.Bool flash = add(new Setting.Bool("Flash", true));
        private long start = 0;

        TotemPop() {
            super("Totem Pop", Category.VISUAL, "Własna animacja, gdy pęknie totem");
            listed = false;
            add(new Setting.Action("Test Animation", this::play));
        }

        void play() {
            start = System.currentTimeMillis();
            if (MC.player != null) for (int i = 0; i < amount.geti(); i++) {
                spawn(particle.get(), MC.player.getX(), MC.player.getY() + 1, MC.player.getZ(), RND.nextGaussian() * 0.35, RND.nextDouble() * 0.6, RND.nextGaussian() * 0.35);
            }
            if (!Sounds.totem()) MC.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.TOTEM_USE, 1, 1));
        }

        @Override public void onRender(GuiGraphics g) { draw(g); }

        void draw(GuiGraphics g) {
            float t = (System.currentTimeMillis() - start) / 1000f / time.getf();
            if (t >= 1 || style.get().equals("None")) return;
            float out = Math.min(1, (1 - t) * 3), in = Math.min(1, t * 6), pop = 1 - (1 - in) * (1 - in), s = 70 * size.getf(), angle = 0, x = 0, y = 0, a = out;
            switch (style.get()) {
                case "Spin" -> { angle = (float) (1 - Math.pow(1 - t, 3)) * 12.566f; s *= 0.4f + 0.6f * pop; }
                case "Drop" -> { float b = Math.min(1, t * 2.2f); y = -g.guiHeight() * 0.6f * (float) (Math.abs(Math.cos(b * 7.85)) * Math.pow(1 - b, 1.6)); angle = 0.25f * (float) Math.sin(t * 9) * (1 - t); }
                case "Zoom" -> { s *= 0.6f + t * 2.4f; a = 1 - t; }
                case "Small" -> { s *= 0.42f; y = 34 + (1 - pop) * 14; }
                default -> { s *= 1.35f - 0.35f * pop; angle = 0.12f * (float) Math.sin(t * 22) * (1 - t); }
            }
            int cx = g.guiWidth() / 2 + Math.round(x), cy = g.guiHeight() / 2 + Math.round(y), c = Totems.color();
            if (flash.value && t < 0.25f) g.fill(0, 0, g.guiWidth(), g.guiHeight(), Draw.alpha(c, 0.30f * (1 - t * 4)));
            Draw.glow(g, cx, cy, Math.round(s * (0.9f + 0.4f * pop)), c, 0.7f * a);
            if (style.get().equals("Burst")) for (int i = 0; i < 14; i++) {
                double r = i * Math.PI / 7 + 0.2, d = s * (0.5 + 1.5 * (1 - Math.pow(1 - t, 3)));
                Draw.glow(g, cx + (int) (Math.cos(r) * d), cy + (int) (Math.sin(r) * d), Math.max(2, Math.round(s * 0.10f * (1 - t))), Theme.mix(i / 13f), 1 - t);
            }
            g.pose().pushMatrix();
            g.pose().translate(cx, cy);
            g.pose().rotate(angle);
            Totems.icon(g, Math.max(2, Math.round(s)), a);
            g.pose().popMatrix();
        }
    }

    /** true = nasza animacja zastepuje te z gry. */
    static boolean totemPop() {
        if (totem != null && totem.isEnabled()) {
            totem.play();
            return true;
        }
        Sounds.totem();
        return false;
    }

    // ---------- czasteczki ----------

    static class KillEffect extends Module {
        private final Setting.Mode shape = add(new Setting.Mode("Shape", 0, "Helix", "Explosion", "Ring", "Fountain", "Pillar"));
        private final Setting.Mode type = add(new Setting.Mode("Particles", 1, PARTICLES));
        private final Setting.Slider amount = add(new Setting.Slider("Amount", 10, 200, 10, 80, ""));

        KillEffect() {
            super("Kill Effect", Category.VISUAL, "Efekt w miejscu pokonanego gracza albo moba");
            listed = false;
            Combat.KILL.add(e -> { if (isEnabled()) play(e); });
        }

        private void play(Entity e) {
            int n = amount.geti();
            for (int i = 0; i < n; i++) {
                double k = i / (double) n, a = k * Math.PI * 2;
                double x = e.getX(), y = e.getY(), z = e.getZ(), vx = 0, vy = 0, vz = 0;
                switch (shape.get()) {
                    case "Explosion" -> { y += 1; vx = RND.nextGaussian() * 0.3; vy = RND.nextGaussian() * 0.3; vz = RND.nextGaussian() * 0.3; }
                    case "Ring" -> { y += 0.2; vx = Math.cos(a) * 0.35; vz = Math.sin(a) * 0.35; }
                    case "Fountain" -> { vx = RND.nextGaussian() * 0.08; vy = 0.4 + RND.nextDouble() * 0.4; vz = RND.nextGaussian() * 0.08; }
                    case "Pillar" -> { x += RND.nextGaussian() * 0.15; y += k * 6; z += RND.nextGaussian() * 0.15; vy = 0.05; }
                    default -> { double b = a * 4 + (i % 2) * Math.PI; x += Math.cos(b) * 0.9; y += k * 3; z += Math.sin(b) * 0.9; vy = 0.04; }
                }
                spawn(type.get(), x, y, z, vx, vy, vz);
            }
        }
    }

    static class JumpCircles extends Module {
        private final Setting.Mode type = add(new Setting.Mode("Particles", 1, PARTICLES));
        private final Setting.Slider amount = add(new Setting.Slider("Amount", 8, 48, 4, 24, ""));
        private final Setting.Bool land = add(new Setting.Bool("On Landing", false));
        private boolean ground = true;

        JumpCircles() {
            super("Jump Circles", Category.VISUAL, "Krąg pod nogami przy skoku");
            listed = false;
        }

        @Override
        public void onTick() {
            if (MC.player == null || MC.isPaused()) return;
            boolean now = MC.player.onGround();
            if (now != ground && (now ? land.value : MC.player.getY() > MC.player.yo + 0.1)) for (int i = 0; i < amount.geti(); i++) {
                double a = Math.PI * 2 * i / amount.geti(), c = Math.cos(a), s = Math.sin(a);
                spawn(type.get(), MC.player.xo + c * 0.4, MC.player.yo + 0.05, MC.player.zo + s * 0.4, c * 0.11, 0, s * 0.11);
            }
            ground = now;
        }
    }

    // ---------- caly ekran ----------

    static class HurtFlash extends Module {
        private final Setting.Mode color = add(new Setting.Mode("Color", 2, colors()));
        private final Setting.Slider power = add(new Setting.Slider("Strength", 0.05, 0.6, 0.05, 0.3, ""));
        private final Setting.Slider time = add(new Setting.Slider("Duration", 100, 800, 50, 300, " ms"));

        HurtFlash() {
            super("Hurt Flash", Category.VISUAL, "Błysk na krawędziach, gdy dostaniesz");
            listed = false;
        }

        @Override
        public void onRenderUnder(GuiGraphics g) {
            float p = 1 - (System.currentTimeMillis() - Combat.lastHurt) / time.getf();
            if (p <= 0) return;
            int c = color(color), w = g.guiWidth(), h = g.guiHeight(), e = h / 3;
            g.fillGradient(0, 0, w, e, Draw.alpha(c, p * power.getf()), Draw.alpha(c, 0));
            g.fillGradient(0, h - e, w, h, Draw.alpha(c, 0), Draw.alpha(c, p * power.getf()));
            for (int x : new int[]{0, w}) Draw.glow(g, x, h / 2, h / 2, c, p * power.getf());
        }
    }

    static class SpeedLines extends Module {
        private final Setting.Slider from = add(new Setting.Slider("From Speed", 5, 30, 1, 9, " b/s"));
        private final Setting.Slider power = add(new Setting.Slider("Strength", 0.1, 1, 0.05, 0.45, ""));
        private float v = 0;

        SpeedLines() {
            super("Speed Lines", Category.VISUAL, "Linie jak w anime przy dużej prędkości");
            listed = false;
        }

        @Override
        public void onRenderUnder(GuiGraphics g) {
            if (MC.player == null) return;
            double x = MC.player.getX() - MC.player.xo, y = MC.player.getY() - MC.player.yo, z = MC.player.getZ() - MC.player.zo, s = Math.sqrt(x * x + y * y + z * z) * 20;
            v = Draw.ease(v, s > from.value ? (float) Math.min(1, 0.4 + (s - from.value) / 20) : 0, 8);
            if (v < 0.03f) return;
            int w = g.guiWidth(), h = g.guiHeight();
            Random r = new Random(System.currentTimeMillis() / 45); // nowy uklad co 45 ms, niezaleznie od FPS
            for (int i = 0; i < 34; i++) {
                float a = (float) (r.nextDouble() * Math.PI * 2), len = (0.12f + r.nextFloat() * 0.2f) * w * v, far = 0.62f + r.nextFloat() * 0.1f;
                g.pose().pushMatrix();
                g.pose().translate(w / 2f, h / 2f);
                g.pose().rotate(a);
                g.fill(Math.round(w * far - len), 0, Math.round(w * far), 1 + r.nextInt(2), Draw.alpha(0xFFFFFF, power.getf() * v * (0.3f + 0.7f * r.nextFloat())));
                g.pose().popMatrix();
            }
        }
    }

    static class Vignette extends Module {
        private final Setting.Mode color = add(new Setting.Mode("Color", 0, "Black", "Theme", "White", "Red", "Rainbow"));
        private final Setting.Slider power = add(new Setting.Slider("Strength", 0.1, 1, 0.05, 0.6, ""));

        Vignette() {
            super("Vignette", Category.VISUAL, "Przyciemnione rogi jak w filmie");
            listed = false;
        }

        @Override
        public void onRenderUnder(GuiGraphics g) {
            int c = color(color), w = g.guiWidth(), h = g.guiHeight(), r = Math.round(h * 0.62f);
            for (int x : new int[]{0, w}) for (int y : new int[]{0, h}) for (int i = 0; i < 2; i++) Draw.glow(g, x, y, i == 0 ? r : r / 2, c, power.getf() * (i == 0 ? 0.8f : 0.5f));
        }
    }

    static class Frame extends Module {
        private final Setting.Slider size = add(new Setting.Slider("Thickness", 1, 8, 1, 2, " px"));
        private final Setting.Slider speed = add(new Setting.Slider("Speed", 0, 3, 0.1, 0.6, "x"));

        Frame() {
            super("Screen Frame", Category.VISUAL, "Płynąca kolorowa ramka wokół ekranu");
            listed = false;
        }

        @Override
        public void onRenderUnder(GuiGraphics g) {
            int w = g.guiWidth(), h = g.guiHeight(), t = size.geti(), step = 8, round = 2 * (w + h);
            float move = System.currentTimeMillis() % 1000000L / 1000f * speed.getf() * 0.2f;
            for (int i = 0; i < w; i += step) {
                g.fill(i, 0, Math.min(w, i + step), t, wave(i / (float) round - move));
                g.fill(i, h - t, Math.min(w, i + step), h, wave((w + h + w - i) / (float) round - move));
            }
            for (int i = t; i < h - t; i += step) {
                g.fill(w - t, i, w, Math.min(h - t, i + step), wave((w + i) / (float) round - move));
                g.fill(0, i, t, Math.min(h - t, i + step), wave((2 * w + h + h - i) / (float) round - move));
            }
        }

        private static int wave(float k) { return 0xFF000000 | Theme.mix((float) (0.5 + 0.5 * Math.sin(k * Math.PI * 4))); }
    }

    static class Bars extends Module {
        private final Setting.Slider size = add(new Setting.Slider("Size", 4, 25, 1, 11, "%"));
        private float v = 0;

        Bars() {
            super("Cinema Bars", Category.VISUAL, "Czarne pasy jak w kinie");
            listed = false;
        }

        @Override protected void onEnable() { v = 0; }

        @Override
        public void onRenderUnder(GuiGraphics g) {
            v = Draw.ease(v, 1, 6);
            int s = Math.round(g.guiHeight() * size.getf() / 100 * v);
            g.fill(0, 0, g.guiWidth(), s, 0xFF000000);
            g.fill(0, g.guiHeight() - s, g.guiWidth(), g.guiHeight(), 0xFF000000);
        }
    }

    // ---------- reka ----------

    /** Wlasny zamach. Szybkosc ataku i zasieg zostaja takie same, zmienia sie tylko obraz. */
    static class Swing extends Module {
        private final Setting.Mode style = add(new Setting.Mode("Animation", 0, "Slash", "Stab", "Spin", "Chop", "Swipe", "Push", "Vanilla"));
        private final Setting.Slider power = add(new Setting.Slider("Strength", 0.3, 2, 0.1, 1, "x"));
        private final Setting.Bool raise = add(new Setting.Bool("No Raise Animation", false));
        private final float[] real = new float[2];

        Swing() { super("Attack Animation", Category.VISUAL, "Własna animacja uderzenia, 6 rodzajów"); }

        void apply(PoseStack p, InteractionHand hand, float value) {
            float t = value > 0 ? value : real[hand.ordinal()];
            if (t <= 0 || style.get().equals("Vanilla")) return;
            float side = hand == InteractionHand.MAIN_HAND ? 1 : -1, k = power.getf(), w = (float) Math.sin(t * Math.PI), fast = (float) Math.sin(Math.sqrt(t) * Math.PI);
            float px = 0.56f * side, py = -0.52f, pz = -0.72f;
            p.translate(px, py, pz);
            switch (style.get()) {
                case "Stab" -> { p.translate(-0.18f * side * fast * k, 0.10f * fast * k, -0.55f * fast * k); p.mulPose(Axis.XP.rotationDegrees(-55 * fast * Math.min(1.3f, k))); }
                case "Spin" -> p.mulPose(Axis.XP.rotationDegrees(-360 * (1 - (1 - t) * (1 - t))));
                case "Chop" -> { p.translate(0f, 0.16f * w * k, -0.1f * w * k); p.mulPose(Axis.XP.rotationDegrees(-85 * fast * k)); }
                case "Swipe" -> { p.translate(-0.75f * side * fast * k, 0.05f * w, 0f); p.mulPose(Axis.YP.rotationDegrees(70 * side * fast * k)); }
                case "Push" -> { p.translate(0f, 0f, -0.35f * fast * k); p.scale(1 + 0.12f * w * k, 1 + 0.12f * w * k, 1); }
                default -> {
                    p.translate(-0.35f * side * fast * k, 0.12f * w * k, -0.15f * fast * k);
                    p.mulPose(Axis.ZP.rotationDegrees(62 * side * fast * k));
                    p.mulPose(Axis.XP.rotationDegrees(-48 * fast * k));
                }
            }
            p.translate(-px, -py, -pz);
        }
    }

    /** Zamach, ktory ma zobaczyc gra: 0, gdy rysujemy wlasny. */
    public static float vanillaSwing(InteractionHand hand, float value) {
        if (swing == null) return value;
        swing.real[hand.ordinal()] = value;
        return swing.isEnabled() && !swing.style.get().equals("Vanilla") ? 0 : value;
    }

    /** Opuszczenie reki po ciosie i przy zmianie przedmiotu. */
    public static float vanillaRaise(float value) { return swing != null && swing.isEnabled() && swing.raise.value ? 0 : value; }

    public static void hand(PoseStack p, InteractionHand hand, float value, ItemStack stack) {
        if (shield != null && shield.isEnabled() && stack.is(Items.SHIELD)) p.translate(0f, -shield.low.getf(), 0f);
        if (swing != null && swing.isEnabled()) swing.apply(p, hand, value);
    }

    static class Shield extends Module {
        final Setting.Slider low = add(new Setting.Slider("Lower By", 0.05, 0.6, 0.05, 0.25, ""));

        Shield() {
            super("Low Shield", Category.VISUAL, "Tarcza niżej, więc nie zasłania widoku");
            listed = false;
        }
    }

    static class Fire extends Module {
        final Setting.Slider low = add(new Setting.Slider("Lower By", 0.05, 0.6, 0.05, 0.3, ""));

        Fire() {
            super("Low Fire", Category.VISUAL, "Ogień na ekranie niżej");
            listed = false;
        }
    }

    public static float fireOffset() { return fire != null && fire.isEnabled() ? fire.low.getf() : 0; }

    // ---------- swiat ----------

    static class Weather extends Module {
        final Setting.Mode mode = add(new Setting.Mode("Weather", 0, "Clear", "Rain", "Storm"));

        Weather() { super("Weather Changer", Category.VISUAL, "Pogoda, jaką chcesz, tylko u Ciebie"); }
    }

    /** Deszcz 0..1 albo -1, gdy ma zostac prawdziwa pogoda. */
    public static float rain() { return weather == null || !weather.isEnabled() ? -1 : weather.mode.index == 0 ? 0 : 1; }
    public static float thunder() { return weather == null || !weather.isEnabled() ? -1 : weather.mode.index == 2 ? 1 : 0; }

    static class Fov extends Module {
        final Setting.Slider value = add(new Setting.Slider("FOV", 30, 140, 1, 100, " deg"));

        Fov() {
            super("Custom FOV", Category.VISUAL, "Pole widzenia także poza limitem gry");
            listed = false;
        }
    }

    /** Pole widzenia z ostatniej klatki, razem ze zblizeniem. Potrzebne do waypointow. */
    public static float lastFov = 70;

    public static float fov(float f) {
        if (fov != null && fov.isEnabled()) f = f * fov.value.getf() / Math.max(1, MC.options.fov().get());
        return Math.min(165, f * MusicHud.beat);
    }

    /** Ramka na bloku, na ktory patrzysz. Tak jak zwykla, pokazuje sie tylko na widocznym bloku w zasiegu. */
    static class Outline extends Module {
        private final Setting.Mode style = add(new Setting.Mode("Style", 2, "Fill", "Lines", "Both"));
        private final Setting.Mode color = add(new Setting.Mode("Color", 0, colors()));
        private final Setting.Slider fill = add(new Setting.Slider("Fill Opacity", 5, 80, 5, 20, "%"));
        private final Setting.Slider thick = add(new Setting.Slider("Line Width", 0.005, 0.06, 0.005, 0.02, ""));
        private final Setting.Bool smooth = add(new Setting.Bool("Smooth Move", true));
        private double[] now = null;
        private long last = 0;

        Outline() {
            super("Block Outline", Category.VISUAL, "Kolorowa ramka bloku, płynnie przeskakuje");
            listed = false;
            WorldRenderEvents.BEFORE_BLOCK_OUTLINE.register((ctx, state) -> !isEnabled() || !draw(ctx.matrices(), ctx.consumers(), state.pos()));
        }

        /** true = narysowane, zwykla ramka niepotrzebna. */
        private boolean draw(PoseStack pose, MultiBufferSource out, BlockPos pos) {
            if (MC.level == null || out == null || pose == null) return false;
            var shape = MC.level.getBlockState(pos).getShape(MC.level, pos);
            if (shape.isEmpty()) return false;
            AABB b = shape.bounds();
            double[] to = {pos.getX() + b.minX, pos.getY() + b.minY, pos.getZ() + b.minZ, pos.getX() + b.maxX, pos.getY() + b.maxY, pos.getZ() + b.maxZ};
            long t = System.nanoTime();
            float dt = (t - last) / 1e9f, k = !smooth.value || now == null || dt > 0.3f || Math.abs(now[0] - to[0]) + Math.abs(now[1] - to[1]) + Math.abs(now[2] - to[2]) > 6 ? 1 : 1 - (float) Math.exp(-18 * dt);
            last = t;
            if (now == null) now = to.clone();
            var cam = MC.gameRenderer.getMainCamera().position();
            float[] c = new float[6];
            for (int i = 0; i < 6; i++) {
                now[i] += (to[i] - now[i]) * k;
                c[i] = (float) (now[i] - (i % 3 == 0 ? cam.x : i % 3 == 1 ? cam.y : cam.z)) + (i < 3 ? -0.003f : 0.003f);
            }
            Matrix4f m = pose.last().pose();
            VertexConsumer v = out.getBuffer(RenderTypes.debugFilledBox());
            int rgb = color(color);
            if (style.index != 1) box(v, m, c[0], c[1], c[2], c[3], c[4], c[5], Draw.alpha(rgb, fill.getf() / 100));
            if (style.index != 0) {
                float w = thick.getf() / 2;
                for (int axis = 0; axis < 3; axis++) for (int i = 0; i < 4; i++) { // 12 krawedzi jako cienkie belki
                    float[] lo = {c[0], c[1], c[2]}, hi = {c[3], c[4], c[5]};
                    int p = (axis + 1) % 3, q = (axis + 2) % 3;
                    float a = i % 2 == 0 ? lo[p] : hi[p], d = i < 2 ? lo[q] : hi[q];
                    lo[p] = a - w; hi[p] = a + w;
                    lo[q] = d - w; hi[q] = d + w;
                    box(v, m, lo[0], lo[1], lo[2], hi[0], hi[1], hi[2], Draw.alpha(rgb, 0.95f));
                }
            }
            return true;
        }

        static void box(VertexConsumer v, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1, int c) {
            float[][] q = {
                    {x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0}, {x1, y0, z1, x0, y0, z1, x0, y1, z1, x1, y1, z1},
                    {x0, y0, z1, x0, y0, z0, x0, y1, z0, x0, y1, z1}, {x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0},
                    {x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1}, {x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0}};
            for (float[] f : q) for (int i = 0; i < 12; i += 3) v.addVertex(m, f[i], f[i + 1], f[i + 2]).setColor(c);
        }
    }

    /** Ekran startowy zamiast zwyklego. */
    public static class MainMenu extends Module {
        private static MainMenu self;

        MainMenu() {
            super("Main Menu", Category.VISUAL, "Własny ekran startowy z niebem i aurą");
            listed = false;
            self = this;
        }

        public static boolean on() { return self != null && self.isEnabled(); }
    }

    /** Chowa wybrane czesci zwyklego HUD-u gry. */
    public static class CleanHud extends Module {
        private static CleanHud self;
        private static final Map<String, Identifier> PARTS = new LinkedHashMap<>();

        static {
            PARTS.put("Hide Scoreboard", VanillaHudElements.SCOREBOARD);
            PARTS.put("Hide Boss Bar", VanillaHudElements.BOSS_BAR);
            PARTS.put("Hide Effects", VanillaHudElements.STATUS_EFFECTS);
            PARTS.put("Hide Item Name", VanillaHudElements.HELD_ITEM_TOOLTIP);
            PARTS.put("Hide Titles", VanillaHudElements.TITLE_AND_SUBTITLE);
            PARTS.put("Hide Action Bar", VanillaHudElements.OVERLAY_MESSAGE);
            PARTS.put("Hide Hotbar", VanillaHudElements.HOTBAR);
            PARTS.put("Hide Pumpkin And Portal", VanillaHudElements.MISC_OVERLAYS);
        }

        CleanHud() {
            super("Clean HUD", Category.HUD, "Chowa scoreboard, boss bar i inne części HUD-u gry");
            listed = false;
            self = this;
            for (String s : PARTS.keySet()) add(new Setting.Bool(s, s.equals("Hide Scoreboard")));
        }

        /** Podpina sie pod HUD gry, raz przy starcie. */
        public static void register() {
            for (Setting s : self.getSettings()) {
                Setting.Bool hide = (Setting.Bool) s;
                HudElementRegistry.replaceElement(PARTS.get(s.name), old -> (g, tick) -> {
                    if (!self.isEnabled() || !hide.value) old.render(g, tick);
                });
            }
        }
    }

    /** Dwa wlasne kolory dla calego klienta albo kolory z okladki piosenki. */
    public static class CustomTheme extends Module {
        private final Setting.Mode source = add(new Setting.Mode("Source", 0, "Sliders", "Album Cover"));
        private final Setting.Slider first = add(new Setting.Slider("Color 1", 0, 360, 1, 190, " deg"));
        private final Setting.Slider second = add(new Setting.Slider("Color 2", 0, 360, 1, 320, " deg"));
        private final Setting.Slider sat = add(new Setting.Slider("Saturation", 0, 100, 5, 70, "%"));
        private final Setting.Slider bright = add(new Setting.Slider("Brightness", 40, 100, 5, 100, "%"));

        CustomTheme() {
            super("Custom Theme", Category.VISUAL, "Własne kolory menu i HUD-u albo z okładki");
            listed = false;
        }

        @Override protected void onEnable() { onTick(); }

        @Override
        public void onTick() {
            int cover = source.index == 1 ? Cover.color(-1) : -1;
            if (cover >= 0) {
                Theme.customA = cover;
                Theme.customB = Theme.lerp(cover, 0xFFFFFF, 0.5f);
            } else if (source.index == 1) Theme.customA = Theme.customB = -1;
            else {
                Theme.customA = Theme.hsv(first.getf() / 360, sat.getf() / 100, bright.getf() / 100);
                Theme.customB = Theme.hsv(second.getf() / 360, sat.getf() / 100, bright.getf() / 100);
            }
        }

        @Override public void onSettingChanged() { if (isEnabled()) onTick(); }
        @Override protected void onDisable() { Theme.customA = Theme.customB = -1; }
    }
}
