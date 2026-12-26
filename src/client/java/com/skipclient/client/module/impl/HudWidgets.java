package com.skipclient.client.module.impl;

import com.skipclient.client.SkipClientClient;
import com.skipclient.client.Theme;
import com.skipclient.client.gui.Draw;
import com.skipclient.client.module.HudWidget;
import com.skipclient.client.module.Module;
import com.skipclient.client.module.Notifier;
import com.skipclient.client.module.Setting;
import com.skipclient.client.music.Media;
import com.skipclient.client.music.MusicPlayer;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

public class HudWidgets {
    private static final Minecraft MC = Minecraft.getInstance();
    private static final int WHITE = 0xFFFFFFFF;

    // --- combo i zasieg liczone z wlasnych trafien ---
    private static int combo = 0, lastHurt = 0;
    static long lastHit = 0;
    private static double reach = 0;

    static int combo() { return combo; }
    static double lastReach() { return reach; }
    static boolean aimsAtNothing() { return MC.hitResult == null || MC.hitResult.getType() == HitResult.Type.MISS; }

    public static void init() {
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClientSide() && player == MC.player) {
                combo++;
                lastHit = System.currentTimeMillis();
                if (MC.hitResult instanceof EntityHitResult r) reach = r.getLocation().distanceTo(player.getEyePosition());
            }
            return InteractionResult.PASS;
        });
        Combat.init(); // po naszym liczniku, zeby dzwiek combo znal juz nowa wartosc
    }

    public static void tick() {
        Combat.tick();
        if (MC.player == null) return;
        if (MC.player.hurtTime > lastHurt || System.currentTimeMillis() - lastHit > 3000) combo = 0;
        lastHurt = MC.player.hurtTime;
    }

    public static List<Module> create() {
        long start = System.currentTimeMillis();
        DateTimeFormatter clock = DateTimeFormatter.ofPattern("HH:mm:ss");
        List<Module> l = new ArrayList<>(List.of(
                new Line("FPS", "Licznik klatek", 1, 1, () -> MC.getFps() + " FPS"),
                new Line("Coordinates", "Twoja pozycja XYZ", 1, 8, () -> f("%.1f  %.1f  %.1f", MC.player.getX(), MC.player.getY(), MC.player.getZ())),
                new Line("CPS", "Kliknięcia na sekundę", 1, 15, () -> Clicks.left() + " | " + Clicks.right() + " CPS"),
                new Line("Ping", "Opóźnienie do serwera", 1, 22, () -> ping() + " ms"),
                new Line("Direction", "Kierunek patrzenia", 1, 29, () -> Direction.fromYRot(MC.player.getYRot()).getName().toUpperCase(Locale.ROOT)),
                new Line("Speed", "Prędkość w kratkach/s", 1, 36, () -> {
                    double x = MC.player.getX() - MC.player.xo, z = MC.player.getZ() - MC.player.zo;
                    return f("%.2f b/s", Math.sqrt(x * x + z * z) * 20);
                }),
                new Line("Combo", "Trafienia pod rząd", 50, 60, () -> combo + " combo"),
                new Line("Reach", "Dystans ostatniego trafienia", 50, 67, () -> f("%.2f blocks", reach)),
                new Line("Clock", "Godzina", 99, 99, () -> LocalTime.now().format(clock)),
                new Line("Memory", "Zużycie RAM", 99, 92, () -> {
                    Runtime r = Runtime.getRuntime();
                    return (r.totalMemory() - r.freeMemory()) * 100 / r.maxMemory() + "% RAM";
                }),
                new Line("Session Time", "Ile już grasz", 99, 85, () -> {
                    long s = (System.currentTimeMillis() - start) / 1000;
                    return f("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60);
                }),
                new Line("Angle", "Obrót i pochylenie kamery", 1, 43, () -> f("%.1f / %.1f", wrap(MC.player.getYRot()), MC.player.getXRot())),
                new Line("Sprint Status", "Czy teraz sprintujesz", 50, 74, () -> MC.player.isSprinting() ? "Sprinting" : "Walking"),
                new Line("Date", "Dzisiejsza data", 99, 78, () -> java.time.LocalDate.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))),
                new Line("Server IP", "Adres serwera", 50, 1, () -> MC.getCurrentServer() == null ? "Singleplayer" : MC.getCurrentServer().ip)));
        l.add(0, new HudStyle());
        l.add(new Keystrokes());
        l.add(new Compass());
        l.add(new Counter());
        l.add(new Graph("FPS Graph", "Wykres klatek na żywo", 1, 95, MC::getFps));
        l.add(new Visualizer());
        l.add(new Armor());
        l.add(new Potions());
        l.add(new Active());
        l.add(new Notifications());
        return l;
    }

    static float wrap(float yaw) { return ((yaw % 360) + 540) % 360 - 180; }

    static String f(String s, Object... a) { return String.format(Locale.ROOT, s, a); }

    static int ping() {
        var c = MC.getConnection();
        var info = c == null ? null : c.getPlayerInfo(MC.player.getUUID());
        return info == null ? 0 : info.getLatency();
    }

    static class Line extends HudWidget {
        private final Supplier<String> text;
        private String cached = "";
        private long at = 0;

        Line(String name, String desc, double x, double y, Supplier<String> text) {
            super(name, desc, x, y);
            this.text = text;
        }

        /** Tekst liczony 20 razy na sekunde, nie co klatke: przy 300 FPS to duza roznica. */
        private String text() {
            long now = System.currentTimeMillis();
            if (now - at >= 50) {
                at = now;
                String s = text.get();
                cached = s == null ? editing() ? name : "" : s;
            }
            return cached;
        }

        @Override public int width() { return MC.font.width(text()); }
        @Override public int height() { return 8; }
        @Override protected void draw(GuiGraphics g) { HudStyle.text(g, text(), 0, 0); }
    }

    public static class Clicks {
        private static final ArrayDeque<Long> L = new ArrayDeque<>(), R = new ArrayDeque<>();
        private static boolean wasL, wasR;
        static final List<Runnable> LEFT = new ArrayList<>();
        static int total = 0;

        public static void poll() {
            long now = System.currentTimeMillis();
            boolean l = MC.options.keyAttack.isDown(), r = MC.options.keyUse.isDown();
            if (l && !wasL) {
                L.add(now);
                total++;
                LEFT.forEach(Runnable::run);
            }
            if (r && !wasR) R.add(now);
            wasL = l;
            wasR = r;
            while (!L.isEmpty() && now - L.peek() > 1000) L.poll();
            while (!R.isEmpty() && now - R.peek() > 1000) R.poll();
        }

        public static int left() { return L.size(); }
        public static int right() { return R.size(); }
    }

    static class Keystrokes extends HudWidget {
        private static final int S = 20, G = 2, W = 3 * S + 2 * G;
        private final Setting.Bool cps = add(new Setting.Bool("Show CPS", true));
        private final Setting.Bool mouse = add(new Setting.Bool("Show Mouse", true));
        private final Setting.Bool space = add(new Setting.Bool("Show Space", true));
        private final Setting.Slider round = add(new Setting.Slider("Key Radius", 0, 10, 1, 4, " px"));
        private final Setting.Slider dark = add(new Setting.Slider("Key Opacity", 0, 100, 5, 55, "%"));
        private final float[] glow = new float[7];

        Keystrokes() {
            super("Keystrokes", "WASD i myszka na ekranie", 1, 60);
            background.value = false;
        }

        @Override public int width() { return W; }
        @Override public int height() { return 2 * S + G + (mouse.value ? S + G : 0) + (space.value ? 12 + G : 0); }

        private void key(GuiGraphics g, int i, KeyMapping k, String label, int x, int y, int w, int h) {
            glow[i] = Draw.ease(glow[i], k.isDown() ? 1 : 0, 18);
            int r = round.geti();
            Draw.round(g, x, y, w, h, r, Draw.alpha(0x0B0B12, dark.getf() / 100));
            if (glow[i] > 0.01f) Draw.round(g, x, y, w, h, r, Draw.alpha(Theme.mix((y + x * 0.5f) / 90f), glow[i] * 0.85f));
            g.drawString(MC.font, label, x + (w - MC.font.width(label)) / 2, y + (h - 7) / 2, WHITE, false);
        }

        @Override
        protected void draw(GuiGraphics g) {
            var o = MC.options;
            int r2 = S + G, r3 = 2 * (S + G), half = (W - G) / 2;
            key(g, 0, o.keyUp, "W", S + G, 0, S, S);
            key(g, 1, o.keyLeft, "A", 0, r2, S, S);
            key(g, 2, o.keyDown, "S", S + G, r2, S, S);
            key(g, 3, o.keyRight, "D", 2 * (S + G), r2, S, S);
            if (mouse.value) key(g, 4, o.keyAttack, cps.value ? "L " + Clicks.left() : "LMB", 0, r3, half, S);
            if (mouse.value) key(g, 5, o.keyUse, cps.value ? "R " + Clicks.right() : "RMB", half + G, r3, half, S);
            if (space.value) key(g, 6, o.keyJump, "SPACE", 0, mouse.value ? r3 + r2 : r3, W, 12);
        }
    }

    static class Armor extends HudWidget {
        private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND};

        Armor() { super("Armor", "Zbroja i wytrzymałość", 99, 55); }

        private List<ItemStack> items() {
            List<ItemStack> l = new ArrayList<>();
            if (MC.player != null) for (EquipmentSlot s : SLOTS) {
                ItemStack i = MC.player.getItemBySlot(s);
                if (!i.isEmpty() && (s != EquipmentSlot.MAINHAND || i.isDamageableItem())) l.add(i);
            }
            return l;
        }

        @Override public int width() { return items().isEmpty() && !editing() ? 0 : 46; }
        @Override public int height() { return Math.max(1, items().size()) * 17; }

        @Override
        protected void draw(GuiGraphics g) {
            int y = 0;
            for (ItemStack s : items()) {
                g.renderItem(s, 0, y);
                if (s.isDamageableItem()) {
                    int left = s.getMaxDamage() - s.getDamageValue();
                    int c = Theme.lerp(0xFF4D5E, 0x7CFF9B, (float) left / s.getMaxDamage());
                    g.drawString(MC.font, String.valueOf(left), 20, y + 4, 0xFF000000 | c, true);
                }
                y += 17;
            }
            if (y == 0) g.drawString(MC.font, "Armor", 0, 4, WHITE, true);
        }
    }

    static class Potions extends HudWidget {
        Potions() { super("Potions", "Efekty i ile zostało", 99, 30); }

        private List<String> lines() {
            List<String> l = new ArrayList<>();
            if (MC.player != null) for (MobEffectInstance e : MC.player.getActiveEffects()) {
                int s = e.getDuration() / 20;
                l.add(e.getEffect().value().getDisplayName().getString() + " " + (e.getAmplifier() + 1) + "  "
                        + (e.isInfiniteDuration() ? "inf" : f("%d:%02d", s / 60, s % 60)));
            }
            if (l.isEmpty() && editing()) l.add("Speed 2  1:30");
            return l;
        }

        @Override public int width() { return lines().stream().mapToInt(MC.font::width).max().orElse(0); }
        @Override public int height() { return lines().size() * 11 - 3; }

        @Override
        protected void draw(GuiGraphics g) {
            int y = 0;
            for (String s : lines()) {
                HudStyle.text(g, s, 0, y);
                y += 11;
            }
        }
    }

    /** Pasek ze stronami swiata, przesuwa sie z kamera. */
    static class Compass extends HudWidget {
        private static final String[] DIR = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
        private final Setting.Slider width = add(new Setting.Slider("Width", 80, 300, 10, 180, " px"));

        Compass() { super("Compass", "Kompas na górze ekranu", 50, 1); }

        @Override public int width() { return width.geti(); }
        @Override public int height() { return 14; }

        @Override
        protected void draw(GuiGraphics g) {
            float yaw = wrap(MC.player.getYRot()), half = width() / 2f;
            for (int a = -180; a < 180; a += 15) {
                float d = wrap(a - yaw), x = half + d * half / 75;
                if (Math.abs(d) > 75) continue;
                float fade = 1 - Math.abs(d) / 80;
                if (a % 45 == 0) {
                    String s = DIR[Math.floorMod(a / 45, 8)];
                    int c = a % 90 == 0 ? Theme.a() : 0xFFFFFF;
                    g.drawString(MC.font, s, Math.round(x) - MC.font.width(s) / 2, 0, Draw.alpha(c, Math.max(0.1f, fade)), true);
                } else g.fill(Math.round(x), 2, Math.round(x) + 1, 6, Draw.alpha(0xFFFFFF, fade * 0.6f));
            }
            for (float[] p : Waypoints.compass()) {
                float d = Math.max(-75, Math.min(75, wrap(p[0] - yaw)));
                Draw.round(g, Math.round(half + d * half / 75) - 2, 9, 4, 4, 2, 0xFF000000 | (int) p[1]);
            }
            Draw.round(g, Math.round(half) - 1, 11, 3, 3, 1, 0xFF000000 | Theme.b());
        }
    }

    /** Ile masz w ekwipunku rzeczy waznych w walce. */
    static class Counter extends HudWidget {
        private static final Item[] ITEMS = {Items.TOTEM_OF_UNDYING, Items.GOLDEN_APPLE, Items.ENCHANTED_GOLDEN_APPLE, Items.ENDER_PEARL, Items.ARROW, Items.EXPERIENCE_BOTTLE, Items.END_CRYSTAL, Items.OBSIDIAN};
        private static final String[] NAMES = {"Totems", "Golden Apples", "God Apples", "Pearls", "Arrows", "XP Bottles", "Crystals", "Obsidian"};
        private final Setting.Bool[] show = new Setting.Bool[ITEMS.length];

        Counter() {
            super("Item Counter", "Totemy, jabłka, perły i strzały", 65, 99);
            for (int i = 0; i < ITEMS.length; i++) show[i] = add(new Setting.Bool(NAMES[i], i < 5));
        }

        private int count(Item item) {
            var inv = MC.player.getInventory();
            int n = 0;
            for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(item)) n += inv.getItem(i).getCount();
            return n;
        }

        private List<Integer> visible() {
            List<Integer> l = new ArrayList<>();
            if (MC.player != null) for (int i = 0; i < ITEMS.length; i++) if (show[i].value && (editing() || count(ITEMS[i]) > 0)) l.add(i);
            return l;
        }

        @Override public int width() { return visible().size() * 32; }
        @Override public int height() { return 16; }

        @Override
        protected void draw(GuiGraphics g) {
            int x = 0;
            for (int i : visible()) {
                g.renderItem(new ItemStack(ITEMS[i]), x, 0);
                HudStyle.text(g, String.valueOf(count(ITEMS[i])), x + 17, 5);
                x += 32;
            }
        }
    }

    static class Graph extends HudWidget {
        private final Setting.Slider width = add(new Setting.Slider("Width", 60, 240, 10, 100, " px"));
        private final int[] data = new int[240];
        private int pos = 0;
        private long last = 0;

        private final IntSupplier value;

        Graph(String name, String desc, double x, double y, IntSupplier value) {
            super(name, desc, x, y);
            this.value = value;
        }

        @Override public int width() { return width.geti(); }
        @Override public int height() { return 28; }

        @Override
        protected void draw(GuiGraphics g) {
            long now = System.currentTimeMillis();
            if (now - last > 100) {
                last = now;
                data[pos = (pos + 1) % data.length] = value.getAsInt();
            }
            int w = width(), max = 1;
            for (int i = 0; i < w; i++) max = Math.max(max, data[Math.floorMod(pos - i, data.length)]);
            for (int i = 0; i < w; i++) {
                int v = data[Math.floorMod(pos - i, data.length)], h = v * 26 / max, x = w - 1 - i;
                if (v <= 0) continue;
                int c = Theme.mix(x / (float) w);
                g.fill(x, 28 - h, x + 1, 28, Draw.alpha(c, 0.3f));
                g.fill(x, 27 - h, x + 1, 29 - h, 0xFF000000 | c);
            }
            g.drawString(MC.font, String.valueOf(max), 1, 1, 0xB0FFFFFF, true);
        }
    }

    static class Visualizer extends HudWidget {
        private final Setting.Slider width = add(new Setting.Slider("Width", 60, 400, 10, 160, " px"));
        private final Setting.Slider tall = add(new Setting.Slider("Height", 10, 80, 2, 30, " px"));
        private final Setting.Mode style = add(new Setting.Mode("Style", 0, "Bars", "Mirror", "Dots"));

        Visualizer() {
            super("Music Visualizer", "Słupki tańczące do muzyki", 50, 64);
            background.value = false;
        }

        @Override public int width() { return Media.isPlaying() || editing() ? width.geti() : 0; }
        @Override public int height() { return tall.geti(); }

        @Override
        protected void draw(GuiGraphics g) {
            int n = MusicPlayer.BANDS, w = width(), h = height();
            float[] bands = Media.bands();
            for (int i = 0; i < n; i++) {
                int x = w * i / n, bw = Math.max(1, w / n - 1), v = 1 + Math.round(bands[i] * (h - 1));
                int c = 0xE6000000 | Theme.mix(i / (float) (n - 1));
                switch (style.get()) {
                    case "Mirror" -> g.fill(x, (h - v) / 2, x + bw, (h + v + 1) / 2, c);
                    case "Dots" -> { for (int y = 0; y < v; y += 4) g.fill(x, h - y - 3, x + bw, h - y, c); }
                    default -> g.fill(x, h - v, x + bw, h, c);
                }
            }
        }
    }

    /** Lista wlaczonych modulow. Po prawej stronie ekranu rowna sie do prawej. */
    static class Active extends HudWidget {
        private final Setting.Mode sort = add(new Setting.Mode("Sort", 0, "Length", "Name"));
        private final Setting.Bool all = add(new Setting.Bool("Show Everything", false));
        private final Setting.Bool bar = add(new Setting.Bool("Side Bar", true));
        private final Setting.Slider wave = add(new Setting.Slider("Wave Speed", 0, 4, 0.1, 1, "x"));
        private final Map<Module, Float> anim = new HashMap<>();

        Active() {
            super("Active Modules", "Lista włączonych modułów", 100, 0);
            background.value = false;
        }

        private List<Module> mods() {
            List<Module> l = new ArrayList<>();
            for (Module m : SkipClientClient.MODULES.getModules()) {
                if ((m.listed || all.value && !(m instanceof HudWidget) && !(m instanceof HudStyle) && !(m instanceof MotionBlurModule)) && (m.isEnabled() || anim.getOrDefault(m, 0f) > 0.02f)) l.add(m);
            }
            l.sort((a, b) -> sort.index == 1 ? a.name.compareTo(b.name) : MC.font.width(b.name) - MC.font.width(a.name));
            return l;
        }

        @Override public int width() { return Math.max(mods().stream().mapToInt(m -> MC.font.width(m.name) + 6).max().orElse(0), editing() ? 60 : 0); }
        @Override public int height() { return Math.max(1, mods().size()) * 11; }

        @Override
        protected void draw(GuiGraphics g) {
            boolean right = posX.value > 50;
            int full = width(), i = 0;
            float y = 0;
            for (Module m : mods()) {
                float a = Draw.ease(anim.getOrDefault(m, 0f), m.isEnabled() ? 1 : 0, 12);
                anim.put(m, a);
                int w = MC.font.width(m.name) + 6, yy = Math.round(y);
                int x = right ? full - Math.round(w * a) : Math.round(w * (a - 1));
                int c = Theme.mix((float) (0.5 + 0.5 * Math.sin(System.currentTimeMillis() % 10000000L / 600.0 * wave.value - i * 0.5)));
                g.fill(x, yy, x + w, yy + 11, Draw.alpha(0x0B0B12, 0.55f * a));
                if (bar.value) g.fill(right ? x + w - 2 : x, yy, right ? x + w : x + 2, yy + 11, Draw.alpha(c, a));
                g.drawString(MC.font, m.name, x + (right ? 1 : 4), yy + 2, Draw.alpha(c, Math.max(0.05f, a)), true);
                y += 11 * a;
                i++;
            }
        }
    }

    static class Notifications extends HudWidget {
        private static final int W = 130;
        private static final long LIFE = 2500;

        Notifications() {
            super("Notifications", "Animacja przy włączaniu modułów", 100, 78);
            background.value = false;
        }

        @Override protected void onEnable() { Notifier.active = true; }
        @Override protected void onDisable() { Notifier.active = false; Notifier.ENTRIES.clear(); }
        @Override public int width() { return W; }
        @Override public int height() { return 5 * 18; }

        @Override
        protected void draw(GuiGraphics g) {
            long now = System.currentTimeMillis();
            Notifier.ENTRIES.removeIf(e -> now - e.born() > LIFE);
            if (editing() && Notifier.ENTRIES.isEmpty()) g.drawString(MC.font, "Notifications", 4, 80, WHITE, true);
            boolean right = posX.value > 50;
            int y = height() - 16;
            for (int i = Notifier.ENTRIES.size() - 1; i >= 0; i--, y -= 18) {
                Notifier.Entry e = Notifier.ENTRIES.get(i);
                long age = now - e.born();
                float in = Math.min(1, age / 300f), out = Math.min(1, (LIFE - age) / 300f);
                float p = (1 - (1 - in) * (1 - in) * (1 - in)) * out;
                int x = Math.round((1 - p) * (W + 12) * (right ? 1 : -1));
                int c = e.on() ? Theme.a() : 0xFF4D5E;
                Draw.round(g, x, y, W, 16, 5, Draw.alpha(0x0B0B12, 0.85f * p));
                Draw.round(g, x + 3, y + 4, 2, 8, 1, Draw.alpha(c, p));
                g.drawString(MC.font, Draw.fit(e.text(), W - 14), x + 9, y + 4, Draw.alpha(0xFFFFFF, Math.max(0.05f, p)), false);
                int w = Math.round((W - 8) * (1 - age / (float) LIFE));
                if (w > 0) g.fill(x + 4, y + 15, x + 4 + w, y + 16, Draw.alpha(c, p * 0.8f));
            }
        }
    }
}
