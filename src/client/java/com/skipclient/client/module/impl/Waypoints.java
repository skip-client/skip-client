package com.skipclient.client.module.impl;

import com.skipclient.client.Config;
import com.skipclient.client.Lang;
import com.skipclient.client.Theme;
import com.skipclient.client.gui.Draw;
import com.skipclient.client.gui.Fonts;
import com.skipclient.client.module.Module;
import com.skipclient.client.module.Notifier;
import com.skipclient.client.module.Setting;
import com.skipclient.client.util.Files2;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/** Zapisane miejsca, osobno dla kazdego serwera, swiata i wymiaru. */
public class Waypoints extends Module {
    public static final int[] COLORS = {0xFF5B6E, 0xFFC83D, 0x3DDC84, 0x4DB8FF, 0xB48BFF, 0xFFFFFF};

    public static class Point {
        public String name;
        final String place, dimension;
        public final int x, y, z;
        public int color;
        public boolean shown;

        Point(String place, String dimension, String name, int x, int y, int z, int color, boolean shown) {
            this.place = place;
            this.dimension = dimension;
            this.name = name;
            this.x = x;
            this.y = y;
            this.z = z;
            this.color = color;
            this.shown = shown;
        }

        /** Nazwa do pokazania: punkt smierci w jezyku klienta. */
        public String label() { return name.equals(DEATH) ? Lang.t(DEATH) : name; }

        public double distance() {
            var p = MC.player;
            double dx = x + 0.5 - p.getX(), dy = y - p.getY(), dz = z + 0.5 - p.getZ();
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }
    }

    private static final Minecraft MC = Minecraft.getInstance();
    private static final String DEATH = "Death";
    private static final List<Point> ALL = new ArrayList<>();
    private static boolean loaded = false;
    private static Waypoints self;

    private final Setting.Slider scale = add(new Setting.Slider("Scale", 0.5, 2, 0.1, 1, "x"));
    private final Setting.Slider range = add(new Setting.Slider("Max Distance", 0, 10000, 100, 0, " blocks"));
    private final Setting.Bool edge = add(new Setting.Bool("Show Off Screen", true));
    private final Setting.Bool death = add(new Setting.Bool("Save Death Point", true));
    private int[] lastDeath = null;

    public Waypoints() {
        super("Waypoints", Category.VISUAL, "Punkty na mapie świata, klawisz zapisuje miejsce, gdzie stoisz");
        listed = false;
        self = this;
    }

    private static File file() { return new File(Files2.dir("waypoints"), "waypoints.txt"); }

    private static List<Point> all() {
        if (!loaded) {
            loaded = true;
            try {
                if (file().isFile()) for (String l : Files.readAllLines(file().toPath(), StandardCharsets.UTF_8)) {
                    String[] p = l.split("\t");
                    if (p.length >= 8) ALL.add(new Point(p[0], p[1], p[2], Integer.parseInt(p[3]), Integer.parseInt(p[4]), Integer.parseInt(p[5]), Math.floorMod(Integer.parseInt(p[6]), COLORS.length), p[7].equals("1")));
                }
            } catch (Exception e) {
                System.out.println("[Skip Client] Waypointy: " + e);
            }
        }
        return ALL;
    }

    public static void save() {
        StringBuilder s = new StringBuilder();
        for (Point p : all()) s.append(String.join("\t", p.place, p.dimension, p.name, "" + p.x, "" + p.y, "" + p.z, "" + p.color, p.shown ? "1" : "0")).append('\n');
        try {
            Files.writeString(file().toPath(), s.toString());
        } catch (Exception e) {
            System.out.println("[Skip Client] Waypointy: " + e);
        }
    }

    private static String place() {
        var server = MC.getSingleplayerServer();
        return server != null ? "world:" + server.getWorldData().getLevelName().replaceAll("\\s+", " ") : Config.server();
    }

    private static String dimension() { return MC.level.dimension().identifier().getPath(); }

    /** Punkty z tego miejsca, od najblizszego. */
    public static List<Point> here() {
        List<Point> l = new ArrayList<>();
        if (MC.level == null || MC.player == null) return l;
        String place = place(), dim = dimension();
        for (Point p : all()) if (p.place.equals(place) && p.dimension.equals(dim)) l.add(p);
        l.sort((a, b) -> Double.compare(a.distance(), b.distance()));
        return l;
    }

    public static Point add(String name) {
        if (MC.level == null || MC.player == null) return null;
        String n = name.replaceAll("[\\t\\r\\n]", " ").trim();
        int nr = here().size() + 1;
        Point p = new Point(place(), dimension(), n.isEmpty() ? "Point " + nr : n, (int) Math.floor(MC.player.getX()), (int) Math.floor(MC.player.getY()), (int) Math.floor(MC.player.getZ()), nr % COLORS.length, true);
        all().add(p);
        save();
        return p;
    }

    public static void remove(Point p) {
        all().remove(p);
        save();
    }

    /** Klawisz przy wlaczonym module zapisuje miejsce, przy wylaczonym go wlacza. */
    @Override
    protected void onKey() {
        if (!isEnabled()) setEnabled(true);
        else Notifier.push("Waypoint: " + add("").name, true);
    }

    @Override
    public void onTick() {
        if (!death.value || Combat.death == null || Combat.death == lastDeath || MC.level == null) return;
        lastDeath = Combat.death;
        String place = place();
        all().removeIf(p -> p.name.equals(DEATH) && p.place.equals(place));
        all().add(new Point(place, dimension(), DEATH, lastDeath[0], lastDeath[1], lastDeath[2], 0, true));
        save();
    }

    /** Miejsce punktu na ekranie: {x, y, 1 = z przodu / -1 = z tylu}. Kamera patrzy w strone (yaw, pitch), fov w pionie. */
    static double[] project(double dx, double dy, double dz, float yaw, float pitch, double fov, int w, int h) {
        double a = Math.toRadians(yaw), b = Math.toRadians(pitch), sa = Math.sin(a), ca = Math.cos(a), sb = Math.sin(b), cb = Math.cos(b);
        double front = -sa * cb * dx - sb * dy + ca * cb * dz, right = -ca * dx - sa * dz, up = -sa * sb * dx + cb * dy + ca * sb * dz;
        double k = h / 2.0 / Math.tan(Math.toRadians(fov) / 2) / Math.max(0.05, Math.abs(front));
        return new double[]{w / 2.0 + right * k, h / 2.0 - up * k, front > 0 ? 1 : -1};
    }

    @Override
    public void onRenderUnder(GuiGraphics g) {
        if (MC.player == null || MC.level == null || MC.options.hideGui) return;
        var cam = MC.gameRenderer.getMainCamera();
        int w = g.guiWidth(), h = g.guiHeight(), margin = 14;
        for (Point p : here()) {
            double d = p.distance();
            if (!p.shown || range.value > 0 && d > range.value) continue;
            double[] s = project(p.x + 0.5 - cam.position().x, p.y + 1.2 - cam.position().y, p.z + 0.5 - cam.position().z, cam.yRot(), cam.xRot(), Effects.lastFov, w, h);
            boolean out = s[2] < 0 || s[0] < margin || s[0] > w - margin || s[1] < margin || s[1] > h - margin;
            if (out && !edge.value) continue;
            if (out) { // znacznik na krawedzi, w strone punktu
                double x = (s[0] - w / 2.0) * s[2], y = (s[1] - h / 2.0) * s[2];
                if (s[2] < 0) y = Math.abs(y) + 1; // punkt za plecami pokazujemy na dole
                double k = Math.min((w / 2.0 - margin) / Math.max(1e-3, Math.abs(x)), (h / 2.0 - margin) / Math.max(1e-3, Math.abs(y)));
                s[0] = w / 2.0 + x * k;
                s[1] = h / 2.0 + y * k;
            }
            marker(g, p, (int) Math.round(s[0]), (int) Math.round(s[1]), d, out);
        }
    }

    private void marker(GuiGraphics g, Point p, int x, int y, double d, boolean out) {
        int c = COLORS[p.color];
        float s = scale.getf() * (out ? 0.8f : 1);
        String text = d < 1000 ? Math.round(d) + " m" : String.format(java.util.Locale.ROOT, "%.1f km", d / 1000);
        String label = p.label();
        int nw = Fonts.width(label), tw = Fonts.width(text), bw = Math.max(nw, tw) + 8;
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(s, s);
        Fonts.zoom(s);
        Draw.glow(g, 0, 0, 11, c, 0.6f);
        g.pose().pushMatrix();
        g.pose().rotate((float) Math.PI / 4);
        Draw.round(g, -5, -5, 10, 10, 2, 0xFF101018);
        Draw.round(g, -4, -4, 8, 8, 2, 0xFF000000 | c);
        g.pose().popMatrix();
        if (!out) {
            Draw.round(g, -bw / 2, -34, bw, 23, 5, 0x960B0B12);
            Fonts.draw(g, label, -nw / 2, -31, 0xFFFFFFFF, true);
            Fonts.draw(g, text, -tw / 2, -21, 0xFF000000 | Theme.lerp(c, 0xFFFFFF, 0.35f), true);
        }
        Fonts.zoom(1);
        g.pose().popMatrix();
    }

    /** Kropki na kompasie: kierunek w stopniach i kolor. */
    static List<float[]> compass() {
        List<float[]> l = new ArrayList<>();
        if (self == null || !self.isEnabled()) return l;
        for (Point p : here()) if (p.shown) l.add(new float[]{(float) Math.toDegrees(Math.atan2(-(p.x + 0.5 - MC.player.getX()), p.z + 0.5 - MC.player.getZ())), COLORS[p.color]});
        return l;
    }
}
