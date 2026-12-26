package com.skipclient.client;

import com.skipclient.client.mc.Game;
import com.skipclient.client.mc.Keys;
import com.skipclient.client.module.HudWidget;
import com.skipclient.client.module.Module;
import com.skipclient.client.module.Notifier;
import com.skipclient.client.module.Setting;
import com.skipclient.client.music.MusicPlayer;
import com.skipclient.client.sky.SkyboxManager;
import com.skipclient.client.util.Files2;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Biezace ustawienia zapisuja sie same. Do tego dowolna liczba nazwanych configow
 * w .minecraft/skip-client/configs, gotowe zestawy i kody do wysylania znajomym.
 */
public class Config {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("skip-client.properties");
    private static final String CODE = "SKIP1:";
    private static boolean loaded = false;
    private static Properties defaults = new Properties();
    /** Ostatnio wczytany albo zapisany config, do podswietlenia w menu. */
    public static String active = "";
    private static String lastServer = "";

    /** Ostatni serwer, na ktorym grales, do przycisku na ekranie startowym. */
    public static String lastServer() { return lastServer; }

    /** Zestawy zmieniaja tylko to, co wymienione, a z HUD-u gasza tez to, co wlaczyly inne zestawy. Ulozenie HUD-u zostaje. */
    public static final Map<String, String[]> PRESETS = new LinkedHashMap<>();

    private static final String CALM = "Motion Blur=false;Ambient=false;Ambient Particles=false;Speed Lines=false;Beat FOV=false;Music Glow=false;Cinema Bars=false;Vignette=false;Custom Skybox=false;Weather Changer=false";
    private static final String FIGHT = "Toggle Sprint=true;CPS=true;Combo=true;Reach=true;Keystrokes=true;Armor=true;Potions=true;No Hurt Tilt=true;No View Bobbing=true;No FOV Effects=true;"
            + "Min Particles=true;Custom Crosshair=true;Hit Marker=true;Hit Sound=true;Low Health=true;Fullbright=true;Low Fire=true;Low Shield=true;Attack Cooldown=true;Durability Alert=true;" + CALM;
    private static final String NO_HUD = "FPS=false;Coordinates=false;Keystrokes=false;CPS=false;Combo=false;Reach=false;Ping=false;Active Modules=false;Compass=false;Armor=false;Potions=false";

    private static void put(String name, String... parts) { PRESETS.put(name, String.join(";", parts).split(";")); }

    static {
        put("PvP", FIGHT, "Item Counter=true;Attack Sounds=true;Kill Effect=true;Hurt Flash=true");
        put("Crystal PvP", FIGHT, "Item Counter=true;Item Counter.Totems=true;Item Counter.Crystals=true;Item Counter.Obsidian=true;Totem Pop=true;Totem Pop.Animation=Small;Totem Alert=true;Totem Pops=true;"
                + "Totem Sound=true;Item Cooldowns=true;Block Outline=true;Block Outline.Smooth Move=false;Ping=true");
        put("UHC", FIGHT, "Item Counter=true;Item Counter.Golden Apples=true;Item Counter.Arrows=true;Health=true;Saturation=true;Heartbeat=true;Food Alert=true;Nether Coords=true;Attack Sounds=true");
        put("BedWars", FIGHT, "Speed=true;Fall Distance=true;Block Info=true;Item Cooldowns=true;Kill Counter=true;Kill Sound=true;Block Outline=true;Players Online=true;Potion Alert=true");
        put("Practice", FIGHT, "Hit Stats=true;CPS Graph=true;Combo Sound=true;Miss Sound=true;Mouse Movement=true;1% Low FPS=true;Ping Graph=true");
        put("Max FPS", "Render Distance=true;Render Distance.Value=6;Simulation Distance=true;FPS Limit=true;FPS Limit.Value=260;VSync Off=true;Min Particles=true;Entity Distance=true;"
                + "No Entity Shadows=true;Clouds Off=true;No Biome Blend=true;Smooth Light Off=true;Background Limiter=true;Fast Leaves=true;Fast Transparency=true;No Chunk Fade=true;"
                + "Vignette Off=true;Weather Radius=true;Weather Radius.Value=3;Smart FPS=false;Trail=false;Jump Circles=false;" + CALM);
        put("Balanced FPS", "Render Distance=true;Render Distance.Value=10;Simulation Distance=true;Simulation Distance.Value=6;VSync Off=true;No Entity Shadows=true;Background Limiter=true;"
                + "Fast Leaves=true;No Chunk Fade=true;Smart FPS=true;Smooth Light Off=false;Clouds Off=false;Min Particles=false;Entity Distance=false;Motion Blur=false");
        put("Cinematic", "Motion Blur=true;Motion Blur.Mode=Hybrid;Motion Blur.Strength=1.4;Motion Blur.Quality=20;Motion Blur.Ghosting=0.45;Custom Skybox=true;Ambient=true;Ambient Particles=true;"
                + "World Time=true;World Time.Time=Sunset;Cinematic Camera=true;Cinema Bars=true;Vignette=true;Render Distance=false;Clouds Off=false;Smooth Light Off=false;" + NO_HUD);
        put("Streamer", "Keystrokes=true;CPS=true;FPS=true;Ping=true;Now Playing=true;Now Playing.Style=Wide;Watermark=true;Combo=true;Mouse Movement=true;Coordinates=false;Server IP=false;"
                + "Nether Coords=false;Last Death=false;Chunk=false;Biome=false;HUD Style=true;HUD Style.Text Color=Gradient");
        put("Aesthetic", "Custom Skybox=true;Ambient=true;Ambient Particles=true;Ambient Particles.Type=Petals;World Time=true;World Time.Time=Sunset;Wings=true;Halo=true;Trail=true;Trail.Type=Petals;"
                + "Jump Circles=true;Block Outline=true;Now Playing=true;Now Playing.Style=Cover;Hand Animations=true;HUD Style=true;HUD Style.Text Color=Gradient");
        put("Party", "Music Visualizer=true;Music Glow=true;Beat FOV=true;Now Playing=true;Now Playing.Style=Vinyl;Screen Frame=true;Headphones=true;Music Notes=true;Energy Rings=true;"
                + "Track Toast=true;_theme=Chroma");
        put("Clean", NO_HUD, "FPS=true;Now Playing=false;Hit Particles=false;Kill Effect=false;Jump Circles=false;Screen Frame=false;Watermark=false;HUD Style=true;HUD Style.Background=0", CALM);
    }

    // ---------- zamiana ustawien na tekst i z powrotem ----------

    private static Properties snapshot() {
        Properties p = new Properties();
        for (Module m : SkipClientClient.MODULES.getModules()) {
            p.setProperty(m.name, String.valueOf(m.isEnabled()));
            p.setProperty(m.name + ".key", String.valueOf(m.key));
            for (Setting s : m.getSettings()) if (!(s instanceof Setting.Action)) p.setProperty(m.name + "." + s.name, s.save());
        }
        p.setProperty("_keys", Keys.KIND);
        p.setProperty("_theme", Theme.NAMES[Theme.index]);
        p.setProperty("_sky", SkyboxManager.selected);
        return p;
    }

    /** full = brakujace wpisy wracaja do domyslnych, inaczej zostaja jak byly. */
    private static void apply(Properties p, boolean full) {
        Properties d = full ? defaults : snapshot();
        String theme = p.getProperty("_theme", d.getProperty("_theme"));
        for (int i = 0; i < Theme.NAMES.length; i++) if (Theme.NAMES[i].equals(theme)) Theme.index = i;
        SkyboxManager.selected = p.getProperty("_sky", d.getProperty("_sky"));
        boolean keys = Keys.KIND.equals(p.getProperty("_keys", "glfw")); // config z innej wersji gry: klawisze maja tam inne numery, wiec zostaja nasze
        for (Module m : SkipClientClient.MODULES.getModules()) {
            for (Setting s : m.getSettings()) {
                String k = m.name + "." + s.name, v = p.getProperty(k, d.getProperty(k));
                if (v != null) s.load(v);
            }
            try {
                m.key = Integer.parseInt((keys ? p : d).getProperty(m.name + ".key", d.getProperty(m.name + ".key", "0")));
            } catch (NumberFormatException e) {
                m.key = 0;
            }
            m.setEnabled(Boolean.parseBoolean(p.getProperty(m.name, d.getProperty(m.name))));
            if (m.isEnabled()) m.onSettingChanged();
        }
        Notifier.ENTRIES.clear();
    }

    private static Properties parse(String text) throws Exception {
        Properties p = new Properties();
        p.load(new StringReader(text));
        return p;
    }

    private static void write(Path file, Properties p) {
        try {
            StringWriter w = new StringWriter();
            p.store(w, "Skip Client");
            Files.writeString(file, w.toString());
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ---------- zapis automatyczny ----------

    public static void load() {
        defaults = snapshot();
        Properties p = new Properties();
        try {
            if (Files.exists(FILE)) p = parse(Files.readString(FILE));
        } catch (Exception e) {
            e.printStackTrace();
        }
        MusicPlayer.INSTANCE.load(p);
        active = p.getProperty("_config", "");
        lastServer = p.getProperty("_server", "");
        for (int i = 0; i < Lang.CODES.length; i++) if (Lang.CODES[i].equals(p.getProperty("_lang", "auto"))) Lang.index = i;
        apply(p, true);
        loaded = true;
    }

    public static void save() {
        if (!loaded) return;
        Properties p = snapshot();
        p.setProperty("_config", active);
        p.setProperty("_server", lastServer);
        p.setProperty("_lang", Lang.CODES[Lang.index]);
        MusicPlayer.INSTANCE.save(p);
        write(FILE, p);
    }

    /** Przy wyjsciu z gry: zapis, potem powrot do oryginalnych ustawien Minecrafta. */
    public static void shutdown() {
        save();
        loaded = false;
        for (Module m : SkipClientClient.MODULES.getModules()) if (m.isEnabled()) m.setEnabled(false);
        Minecraft.getInstance().options.save();
    }

    // ---------- nazwane configi ----------

    public static File dir() { return Files2.dir("configs"); }

    public static List<String> list() {
        File[] f = dir().listFiles((d, n) -> n.endsWith(".cfg"));
        List<String> l = new ArrayList<>();
        if (f == null) return l;
        Arrays.sort(f, Comparator.comparingLong(File::lastModified).reversed());
        for (File x : f) l.add(x.getName().substring(0, x.getName().length() - 4));
        return l;
    }

    private static Path path(String name) { return dir().toPath().resolve(name + ".cfg"); }

    /** Tylko litery, cyfry, spacje, - i _, zeby nazwa byla poprawnym plikiem na kazdym systemie. */
    public static String clean(String name) {
        String s = name.replaceAll("[^\\p{L}\\p{N} _-]", "").trim();
        try {
            path(s);
        } catch (java.nio.file.InvalidPathException e) { // system bez obslugi polskich znakow w nazwach
            s = s.replaceAll("[^ -~]", "").trim();
        }
        return s.length() > 24 ? s.substring(0, 24).trim() : s;
    }

    private static String free(String name) {
        String n = name;
        for (int i = 2; Files.exists(path(n)); i++) n = name + " " + i;
        return n;
    }

    public static void create(String name) {
        String n = clean(name);
        store(free(n.isEmpty() ? "Config" : n));
    }

    public static void store(String name) {
        write(path(name), snapshot());
        active = name;
        save();
        Notifier.push("Saved: " + name, true);
    }

    public static void use(String name) {
        try {
            remember();
            apply(parse(Files.readString(path(name))), true);
            active = name;
            save();
            Notifier.push("Loaded: " + name, true);
        } catch (Exception e) {
            Notifier.push("Can't load: " + name, false);
        }
    }

    public static void delete(String name) {
        try {
            Files.deleteIfExists(path(name));
        } catch (Exception e) {
            e.printStackTrace();
        }
        if (active.equals(name)) active = "";
        if (servers().values().remove(name)) saveServers();
    }

    // ---------- cofanie ----------

    private static Properties before = null;
    private static String beforeName = "";

    private static void remember() {
        before = snapshot();
        beforeName = active;
    }

    public static boolean canUndo() { return before != null; }

    /** Wraca do ustawien sprzed ostatniego wczytania configu, zestawu albo resetu. Drugie klikniecie ponawia. */
    public static void undo() {
        if (before == null) return;
        Properties p = before;
        String n = beforeName;
        remember();
        apply(p, true);
        active = n;
        save();
        Notifier.push("Undone", true);
    }

    // ---------- config dla serwera ----------

    private static Properties servers = null;

    private static Properties servers() {
        if (servers == null) {
            servers = new Properties();
            try {
                Path f = dir().toPath().resolve("servers.properties");
                if (Files.exists(f)) servers = parse(Files.readString(f));
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        return servers;
    }

    private static void saveServers() { write(dir().toPath().resolve("servers.properties"), servers()); }

    /** Adres serwera, na ktorym grasz, albo "singleplayer". Bez portu i wielkich liter. */
    public static String server() {
        String s = Game.server();
        return s == null ? "singleplayer" : s.toLowerCase(java.util.Locale.ROOT).replaceAll(":\\d+$", "").trim();
    }

    public static boolean isServerConfig(String name) { return name.equals(servers().getProperty(server())); }

    /** Przypina config do obecnego serwera albo go odpina. */
    public static boolean toggleServer(String name) {
        boolean on = !isServerConfig(name);
        if (on) servers().setProperty(server(), name); else servers().remove(server());
        saveServers();
        return on;
    }

    /** Po wejsciu na serwer wczytuje przypiety do niego config. */
    public static void joined() {
        String s = Game.server();
        if (s != null) {
            lastServer = s;
            save();
        }
        String n = servers().getProperty(server());
        if (n != null && !n.equals(active) && Files.exists(path(n))) use(n);
    }

    public static void preset(String name) {
        remember();
        Properties p = new Properties();
        Set<String> hud = new HashSet<>();
        for (Module m : SkipClientClient.MODULES.getModules()) if (m instanceof HudWidget) hud.add(m.name);
        hud.removeAll(Set.of("FPS", "Coordinates", "Keystrokes", "Now Playing", "Active Modules", "Notifications"));
        if (!name.endsWith("FPS")) for (String[] other : PRESETS.values()) for (String s : other) {
            if (s.endsWith("=true") && hud.contains(s.substring(0, s.length() - 5))) p.setProperty(s.substring(0, s.length() - 5), "false");
        }
        for (String s : PRESETS.get(name)) {
            int i = s.indexOf('=');
            p.setProperty(s.substring(0, i), s.substring(i + 1));
        }
        apply(p, false);
        for (Module m : SkipClientClient.MODULES.getModules()) if (m.isEnabled() && m instanceof HudWidget w) w.settle();
        active = "";
        save();
        Notifier.push("Preset: " + name, true);
    }

    public static void resetModule(Module m) {
        for (Setting s : m.getSettings()) {
            String v = defaults.getProperty(m.name + "." + s.name);
            if (v != null) s.load(v);
        }
        m.key = 0;
        m.onSettingChanged();
    }

    public static void reset() {
        remember();
        apply(new Properties(), true);
        active = "";
        save();
        Notifier.push("Default settings", true);
    }

    // ---------- kody do wysylania ----------

    /** Tylko roznice od ustawien domyslnych, spakowane do jednej linijki tekstu. */
    public static String export(String name) {
        try {
            Properties p = parse(Files.readString(path(name)));
            Properties diff = new Properties();
            diff.setProperty("_name", name);
            for (String k : p.stringPropertyNames()) if (!p.getProperty(k).equals(defaults.getProperty(k))) diff.setProperty(k, p.getProperty(k));
            StringWriter w = new StringWriter();
            diff.store(w, null);
            String s = String.join("\n", w.toString().lines().filter(l -> !l.startsWith("#")).sorted().toList());
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (GZIPOutputStream z = new GZIPOutputStream(out)) {
                z.write(s.getBytes(StandardCharsets.UTF_8));
            }
            return CODE + Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray());
        } catch (Exception e) {
            return "";
        }
    }

    /** Dodaje config z kodu do listy. Zwraca false, gdy to nie jest poprawny kod. */
    public static boolean paste(String code) {
        try {
            String c = code == null ? "" : code.replaceAll("\\s", "");
            if (!c.startsWith(CODE) || c.length() > 20000) return false;
            byte[] raw;
            try (GZIPInputStream z = new GZIPInputStream(new ByteArrayInputStream(Base64.getUrlDecoder().decode(c.substring(CODE.length()))))) {
                raw = z.readNBytes(1 << 17);
            }
            Properties p = parse(new String(raw, StandardCharsets.UTF_8));
            String n = clean(p.getProperty("_name", ""));
            p.remove("_name");
            // cudzy kod nie moze podlozyc wiadomosci ani komendy pod Twoj klawisz
            p.stringPropertyNames().stream().filter(k -> k.startsWith("Quick Chat")).forEach(p::remove);
            String name = free(n.isEmpty() ? "Imported" : n);
            write(path(name), p);
            Notifier.push("Imported: " + name, true);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
