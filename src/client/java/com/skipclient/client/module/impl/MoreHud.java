package com.skipclient.client.module.impl;

import com.skipclient.client.SkipClientClient;
import com.skipclient.client.Theme;
import com.skipclient.client.gui.Draw;
import com.skipclient.client.module.HudWidget;
import com.skipclient.client.module.Module;
import com.skipclient.client.module.Setting;
import com.skipclient.client.online.Online;
import com.skipclient.client.util.Files2;
import com.skipclient.client.util.Sfx;
import com.skipclient.client.util.Tex;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/** Druga paczka HUD-u: informacje o swiecie, postaci, walce i sprzecie. */
public class MoreHud {
    private static final Minecraft MC = Minecraft.getInstance();
    private static final int WHITE = 0xFFFFFFFF;

    private static String f(String s, Object... a) { return HudWidgets.f(s, a); }
    private static Module line(String name, String desc, double x, double y, Supplier<String> text) { return new HudWidgets.Line(name, desc, x, y, text); }

    public static List<Module> create() {
        return List.of(
                // swiat
                line("Nether Coords", "Przeliczone na Nether albo z powrotem", 1, 50, () -> {
                    boolean nether = MC.level.dimension() == Level.NETHER;
                    double k = nether ? 8 : 0.125;
                    return f("%s %.0f  %.0f", nether ? "Overworld" : "Nether", MC.player.getX() * k, MC.player.getZ() * k);
                }),
                line("Dimension", "W jakim wymiarze jesteś", 1, 57, () -> title(MC.level.dimension().identifier().getPath())),
                line("Chunk", "Chunk i miejsce w chunku", 1, 64, () -> {
                    BlockPos p = MC.player.blockPosition();
                    return f("Chunk %d %d  [%d %d]", p.getX() >> 4, p.getZ() >> 4, p.getX() & 15, p.getZ() & 15);
                }),
                line("Biome", "Nazwa biomu", 99, 71, () -> MC.level.getBiome(MC.player.blockPosition()).unwrapKey().map(k -> title(k.identifier().getPath())).orElse("?")),
                line("Light Level", "Światło w miejscu, gdzie stoisz", 99, 64, () -> {
                    BlockPos p = MC.player.blockPosition();
                    return f("Light %d  Sky %d", MC.level.getBrightness(LightLayer.BLOCK, p), MC.level.getBrightness(LightLayer.SKY, p));
                }),
                line("Day Counter", "Który to dzień świata", 99, 57, () -> "Day " + (Visuals.realTime() / 24000 + 1)),
                line("World Clock", "Prawdziwa godzina w grze", 99, 50, () -> {
                    long t = (Visuals.realTime() + 6000) % 24000;
                    return f("%02d:%02d ingame", t / 1000, t % 1000 * 60 / 1000);
                }),
                line("Weather", "Jaka jest pogoda", 99, 43, () -> MC.level.getThunderLevel(1) > 0.5f ? "Thunder" : MC.level.getRainLevel(1) > 0.2f ? "Rain" : "Clear"),
                line("Block Info", "Na jaki blok patrzysz", 50, 8, () -> MC.hitResult instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK
                        ? MC.level.getBlockState(b.getBlockPos()).getBlock().getName().getString() : null),
                line("Entities", "Ile stworzeń jest w pobliżu", 99, 36, () -> MC.level.getEntityCount() + " entities"),
                line("Players Online", "Ilu graczy jest na serwerze", 50, 15, () -> (MC.getConnection() == null ? 1 : MC.getConnection().getOnlinePlayers().size()) + " online"),
                line("Last Death", "Gdzie ostatnio zginąłeś", 1, 71, () -> Combat.death == null ? null : f("Death %d %d %d", Combat.death[0], Combat.death[1], Combat.death[2])),
                line("Odometer", "Ile kratek już przeszedłeś", 1, 78, Odometer::text),
                // postac
                line("Health", "Twoje HP liczbą", 38, 86, () -> f("%.1f HP", MC.player.getHealth())),
                line("Saturation", "Ukryte najedzenie", 62, 86, () -> f("%.1f sat", MC.player.getFoodData().getSaturationLevel())),
                line("XP Level", "Poziom i postęp", 50, 86, () -> f("%d lvl  %.0f%%", MC.player.experienceLevel, MC.player.experienceProgress * 100)),
                line("Held Item", "Nazwa, ilość i wytrzymałość", 50, 78, () -> {
                    ItemStack s = MC.player.getInventory().getSelectedItem();
                    if (s.isEmpty()) return null;
                    String n = s.getHoverName().getString() + (s.getCount() > 1 ? " x" + s.getCount() : "");
                    return s.isDamageableItem() ? n + "  " + (s.getMaxDamage() - s.getDamageValue()) : n;
                }),
                line("Air", "Ile powietrza zostało pod wodą", 62, 80, () -> MC.player.getAirSupply() >= 300 ? null : f("%.0f s air", Math.max(0, MC.player.getAirSupply() / 20f))),
                line("Fall Distance", "Z jakiej wysokości spadasz", 62, 74, () -> MC.player.fallDistance < 2 ? null : f("%.1f blocks fall", MC.player.fallDistance)),
                line("Elytra Info", "Prędkość i kąt w locie", 50, 70, () -> {
                    if (!MC.player.isFallFlying()) return null;
                    var v = MC.player.getDeltaMovement();
                    return f("%.0f b/s   %.0f deg   Y %.0f", Math.sqrt(v.x * v.x + v.y * v.y + v.z * v.z) * 20, -MC.player.getXRot(), MC.player.getY());
                }),
                line("Skip Users", "Ilu graczy na serwerze ma Skip Client", 50, 22, () -> {
                    int n = 1;
                    if (MC.getConnection() != null) for (var p : MC.getConnection().getOnlinePlayers()) {
                        if (!p.getProfile().id().equals(MC.player.getUUID()) && Online.look(p.getProfile().id(), p.getProfile().name()) != null) n++;
                    }
                    return n + " on Skip Client";
                }),
                line("Nearest Waypoint", "Najbliższy zapisany punkt", 50, 29, () -> {
                    var l = Waypoints.here();
                    return l.isEmpty() ? null : l.get(0).label() + "  " + Math.round(l.get(0).distance()) + " m";
                }),
                // walka
                line("TNT Timer", "Za ile wybuchnie najbliższe TNT", 50, 43, () -> {
                    int fuse = -1;
                    double best = 20 * 20;
                    for (Entity e : MC.level.entitiesForRendering()) if (e instanceof PrimedTnt t && e.distanceToSqr(MC.player) < best) {
                        best = e.distanceToSqr(MC.player);
                        fuse = t.getFuse();
                    }
                    return fuse < 0 ? null : f("TNT %.1f s", fuse / 20f);
                }),
                new Cooldown(), new Cooldowns(),
                line("Hit Stats", "Trafienia i celność w tej sesji", 1, 85, () -> f("%d hits  %d%%", Combat.hits, Math.min(100, Combat.hits * 100 / Math.max(1, HudWidgets.Clicks.total)))),
                line("Kill Counter", "Ile razy wygrałeś w tej sesji", 1, 90, () -> Combat.kills + " kills"),
                line("Totem Pops", "Ile totemów Ci pękło", 62, 92, () -> Combat.pops + " pops"),
                // sprzet
                new Lows(), new Cpu(),
                line("Frame Time", "Milisekundy na klatkę", 14, 1, () -> f("%.1f ms", 1000f / Math.max(1, MC.getFps()))),
                new HudWidgets.Graph("Ping Graph", "Wykres opóźnienia", 25, 95, HudWidgets::ping),
                new HudWidgets.Graph("CPS Graph", "Wykres klikania", 75, 95, HudWidgets.Clicks::left),
                new HudWidgets.Graph("Speed Graph", "Wykres prędkości", 75, 80, () -> {
                    if (MC.player == null) return 0;
                    double x = MC.player.getX() - MC.player.xo, z = MC.player.getZ() - MC.player.zo;
                    return (int) Math.round(Math.sqrt(x * x + z * z) * 20);
                }),
                // dodatki
                new Mouse(), new Inv(), new Watch(), new Timer(), new CustomText(), new Watermark(), new Picture());
    }

    /** "cherry_grove" -> "Cherry Grove" */
    static String title(String id) {
        StringBuilder s = new StringBuilder();
        for (String w : id.substring(id.lastIndexOf('/') + 1).split("_")) if (!w.isEmpty()) s.append(s.isEmpty() ? "" : " ").append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        return s.toString();
    }

    private static class Odometer {
        private static double sum = 0, x, z;
        private static boolean started = false;

        static String text() {
            double dx = MC.player.getX() - x, dz = MC.player.getZ() - z, d = Math.sqrt(dx * dx + dz * dz);
            if (started && d < 20) sum += d; // wieksze skoki to teleport
            x = MC.player.getX();
            z = MC.player.getZ();
            started = true;
            return sum < 1000 ? f("%.0f m", sum) : f("%.2f km", sum / 1000);
        }
    }

    // ---------- walka ----------

    static class Cooldown extends HudWidget {
        private final Setting.Slider width = add(new Setting.Slider("Width", 16, 120, 2, 40, " px"));
        private final Setting.Bool full = add(new Setting.Bool("Hide When Ready", true));

        Cooldown() {
            super("Attack Cooldown", "Pasek naładowania ciosu", 50, 56);
            background.value = false;
        }

        @Override public int width() { return !editing() && full.value && MC.player.getAttackStrengthScale(0) >= 1 ? 0 : width.geti(); }
        @Override public int height() { return 4; }
        @Override protected void draw(GuiGraphics g) { Draw.bar(g, 0, 0, width(), 4, MC.player.getAttackStrengthScale(0)); }
    }

    /** Perly, tarcza, wind charge: wszystko, co ma teraz przerwe. */
    static class Cooldowns extends HudWidget {
        Cooldowns() { super("Item Cooldowns", "Przerwy pereł, tarczy i innych", 50, 90); }

        private List<ItemStack> items() {
            List<ItemStack> l = new ArrayList<>();
            var inv = MC.player.getInventory();
            for (int i = 0; i < 9; i++) add(l, inv.getItem(i));
            add(l, MC.player.getOffhandItem());
            return l;
        }

        private void add(List<ItemStack> l, ItemStack s) {
            if (s.isEmpty() || MC.player.getCooldowns().getCooldownPercent(s, 0) <= 0) return;
            for (ItemStack x : l) if (x.is(s.getItem())) return;
            l.add(s);
        }

        @Override public int width() { return Math.max(items().size() * 18, editing() ? 72 : 0); }
        @Override public int height() { return 20; }

        @Override
        protected void draw(GuiGraphics g) {
            int x = 0;
            for (ItemStack s : items()) {
                g.renderItem(s, x + 1, 0);
                Draw.bar(g, x + 1, 17, 16, 3, MC.player.getCooldowns().getCooldownPercent(s, 0));
                x += 18;
            }
            if (x == 0) g.drawString(MC.font, "Cooldowns", 4, 6, WHITE, true);
        }
    }

    // ---------- sprzet ----------

    /** Srednia z najgorszego procenta klatek: pokazuje przyciecia, ktorych nie widac w zwyklym FPS. */
    static class Lows extends HudWidget {
        private final long[] frames = new long[1000];
        private int n = 0;
        private long last = 0, at = 0;
        private String text = "1% low ...";

        Lows() { super("1% Low FPS", "Najgorsze klatki, czyli przycięcia", 14, 8); }

        @Override public int width() { return MC.font.width(text); }
        @Override public int height() { return 8; }

        @Override
        protected void draw(GuiGraphics g) {
            long now = System.nanoTime();
            if (last != 0) frames[n++ % frames.length] = now - last;
            last = now;
            if (now - at > 1_000_000_000L && n > 100) {
                at = now;
                long[] s = Arrays.copyOf(frames, Math.min(n, frames.length));
                Arrays.sort(s);
                int k = Math.max(1, s.length / 100);
                long sum = 0;
                for (int i = 0; i < k; i++) sum += s[s.length - 1 - i];
                text = "1% low " + Math.round(1e9 * k / sum);
            }
            HudStyle.text(g, text, 0, 0);
        }
    }

    static class Cpu extends HudWidgets.Line {
        private static volatile int load = -1;
        private int ticks = 0;

        Cpu() { super("CPU Usage", "Ile procesora zabiera gra", 99, 29, () -> load < 0 ? "CPU ..." : "CPU " + load + "%"); }

        @Override
        public void onTick() {
            if (ticks++ % 30 != 0) return;
            Tex.IO.execute(() -> { // odczyt potrafi chwile potrwac, wiec nie na watku gry
                if (ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean o) load = (int) Math.round(o.getProcessCpuLoad() * 100);
            });
        }
    }

    // ---------- dodatki ----------

    /** Kropka goni ruch myszki, do nagran i cwiczenia celowania. */
    static class Mouse extends HudWidget {
        private float x = 0, y = 0, yaw = 0, pitch = 0;

        Mouse() { super("Mouse Movement", "Ruch myszki na małym polu", 12, 60); }

        @Override public int width() { return 40; }
        @Override public int height() { return 40; }

        @Override
        protected void draw(GuiGraphics g) {
            float dx = HudWidgets.wrap(MC.player.getYRot() - yaw), dy = MC.player.getXRot() - pitch;
            yaw = MC.player.getYRot();
            pitch = MC.player.getXRot();
            x = Draw.ease(Math.max(-1, Math.min(1, x + dx * 0.06f)), 0, 9);
            y = Draw.ease(Math.max(-1, Math.min(1, y + dy * 0.06f)), 0, 9);
            g.fill(19, 4, 20, 36, 0x30FFFFFF);
            g.fill(4, 19, 36, 20, 0x30FFFFFF);
            int px = 20 + Math.round(x * 16), py = 20 + Math.round(y * 16);
            Draw.glow(g, px, py, 10, Theme.a(), 0.7f);
            Draw.round(g, px - 3, py - 3, 6, 6, 3, 0xFF000000 | Theme.b());
        }
    }

    static class Inv extends HudWidget {
        private final Setting.Bool hotbar = add(new Setting.Bool("Show Hotbar", false));

        Inv() { super("Inventory", "Podgląd ekwipunku bez otwierania", 1, 40); }

        @Override public int width() { return 9 * 18; }
        @Override public int height() { return (hotbar.value ? 4 : 3) * 18; }

        @Override
        protected void draw(GuiGraphics g) {
            var inv = MC.player.getInventory();
            for (int i = 0; i < (hotbar.value ? 36 : 27); i++) {
                int slot = i < 27 ? i + 9 : i - 27, x = i % 9 * 18, y = i / 9 * 18;
                Draw.round(g, x, y, 17, 17, 3, 0x28FFFFFF);
                ItemStack s = inv.getItem(slot);
                if (s.isEmpty()) continue;
                g.renderItem(s, x, y);
                g.renderItemDecorations(MC.font, s, x, y);
            }
        }
    }

    /** Modul-akcja nie jest potrzebny: klawisz modulu wlacza i zatrzymuje pomiar. */
    static class Watch extends HudWidgets.Line {
        private static long start = 0, sum = 0;
        private static boolean run = false;

        Watch() {
            super("Stopwatch", "Stoper, start i stop w ustawieniach", 50, 22, () -> {
                long t = sum + (run ? System.currentTimeMillis() - start : 0);
                return f("%d:%02d.%d", t / 60000, t / 1000 % 60, t / 100 % 10);
            });
            add(new Setting.Action("Start / Stop", Watch::press));
            add(new Setting.Action("Reset", () -> {
                sum = 0;
                start = System.currentTimeMillis();
            }));
        }

        private static void press() {
            if (run) sum += System.currentTimeMillis() - start;
            start = System.currentTimeMillis();
            run = !run;
        }

        /** Ukryty stoper klawisz pokazuje, widoczny uruchamia i zatrzymuje. */
        @Override protected void onKey() { if (isEnabled()) press(); else setEnabled(true); }
    }

    static class Timer extends HudWidget {
        private final Setting.Slider minutes = add(new Setting.Slider("Minutes", 0, 60, 1, 5, " min"));
        private final Setting.Slider seconds = add(new Setting.Slider("Seconds", 0, 59, 1, 0, " s"));
        private final Setting.Bool repeat = add(new Setting.Bool("Repeat", false));
        private final Setting.Choice sound = add(new Setting.Choice("Sound", "Bell", Sounds::all));
        private long end = 0;
        private boolean rang = false;

        Timer() {
            super("Timer", "Odlicza czas i dzwoni", 50, 29);
            add(new Setting.Action("Restart", this::onEnable));
        }

        private long total() { return Math.max(1000, (minutes.geti() * 60L + seconds.geti()) * 1000); }

        @Override
        protected void onEnable() {
            end = System.currentTimeMillis() + total();
            rang = false;
        }

        @Override
        public void onTick() {
            if (System.currentTimeMillis() < end || rang) return;
            Sounds.play(sound.value, 0.7f, 1);
            Alerts.show("Time is up", Theme.b());
            if (repeat.value) onEnable(); else rang = true;
        }

        @Override public int width() { return 60; }
        @Override public int height() { return 14; }

        @Override
        protected void draw(GuiGraphics g) {
            long left = Math.max(0, end - System.currentTimeMillis() + 999);
            HudStyle.text(g, f("%d:%02d", left / 60000, left / 1000 % 60), 0, 0);
            Draw.bar(g, 0, 11, 60, 3, Math.min(1, left / (float) total()));
        }
    }

    static class CustomText extends HudWidgets.Line {
        CustomText() { this(new Setting.Text("Text", "Skip Client")); }

        private CustomText(Setting.Text text) {
            super("Custom Text", "Dowolny napis na ekranie", 50, 36, () -> text.value.replace("{fps}", String.valueOf(MC.getFps())).replace("{ping}", String.valueOf(HudWidgets.ping()))
                    .replace("{name}", MC.player.getName().getString()).replace("{x}", f("%.0f", MC.player.getX())).replace("{y}", f("%.0f", MC.player.getY())).replace("{z}", f("%.0f", MC.player.getZ())));
            add(text);
        }
    }

    static class Watermark extends HudWidget {
        private final Setting.Bool info = add(new Setting.Bool("Show FPS And Ping", true));
        private final Setting.Text name = add(new Setting.Text("Name", "SKIP CLIENT"));

        Watermark() { super("Watermark", "Logo klienta na ekranie", 0, 0); }

        private String rest() { return info.value ? "  " + MC.getFps() + " fps  " + HudWidgets.ping() + " ms" : ""; }

        @Override public int width() { return MC.font.width(name.value) + MC.font.width(rest()) + 2; }
        @Override public int height() { return 10; }

        @Override
        protected void draw(GuiGraphics g) {
            int x = 0;
            float t = System.currentTimeMillis() % 100000L / 1000f;
            for (int i = 0; i < name.value.length(); i++) {
                String c = name.value.substring(i, i + 1);
                g.drawString(MC.font, c, x, 1, 0xFF000000 | Theme.mix((float) (0.5 + 0.5 * Math.sin(t * 2 - i * 0.4))), true);
                x += MC.font.width(c);
            }
            g.drawString(MC.font, rest(), x, 1, 0xFFD0D0DC, true);
        }
    }

    /** Wlasny obrazek na HUD-zie, np. logo druzyny. */
    static class Picture extends HudWidget {
        private static final Identifier ID = Tex.id("dynamic/hud_image");
        private final Setting.Choice file = add(new Setting.Choice("Image", "", Picture::files));
        private final Setting.Slider size = add(new Setting.Slider("Size", 16, 200, 2, 64, " px"));
        private final Setting.Slider opacity = add(new Setting.Slider("Opacity", 10, 100, 5, 100, "%"));
        private String asked = null;
        private volatile float ratio = 0;

        Picture() {
            super("Custom Image", "Twój obrazek na ekranie", 99, 20);
            background.value = false;
            add(new Setting.Action("Open Images Folder", () -> Files2.open(Files2.dir("images"))));
        }

        static List<String> files() {
            String[] f = Files2.dir("images").list((d, n) -> n.toLowerCase(Locale.ROOT).matches(".*\\.(png|jpe?g)"));
            if (f == null) return List.of();
            Arrays.sort(f);
            return List.of(f);
        }

        @Override
        public void onTick() {
            if (file.value.isEmpty() && !files().isEmpty()) file.value = files().get(0);
            if (file.value.equals(asked)) return;
            String name = asked = file.value;
            ratio = 0;
            if (name.isEmpty()) return;
            Tex.IO.execute(() -> {
                try {
                    BufferedImage img = ImageIO.read(new File(Files2.dir("images"), new File(name).getName()));
                    int w = img.getWidth(), h = img.getHeight(), max = Math.max(w, h);
                    BufferedImage small = max <= 512 ? img : Tex.scale(img, Math.max(1, w * 512 / max), Math.max(1, h * 512 / max), false);
                    Tex.upload(ID, small, () -> ratio = h / (float) w);
                } catch (Exception e) {
                    System.out.println("[Skip Client] Obrazek " + name + ": " + e);
                }
            });
        }

        @Override public int width() { return ratio == 0 && !editing() ? 0 : size.geti(); }
        @Override public int height() { return ratio == 0 ? 20 : Math.max(1, Math.round(size.geti() * ratio)); }

        @Override
        protected void draw(GuiGraphics g) {
            if (ratio == 0) g.drawString(MC.font, "Custom Image", 0, 6, WHITE, true);
            else Draw.tex(g, ID, 0, 0, width(), height(), Draw.alpha(0xFFFFFF, opacity.getf() / 100));
        }
    }
}
