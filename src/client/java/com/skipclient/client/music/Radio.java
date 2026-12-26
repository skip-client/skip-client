package com.skipclient.client.music;

import com.skipclient.client.util.Files2;
import com.skipclient.client.util.Json;
import com.skipclient.client.util.Net;
import com.skipclient.client.util.Tex;

import java.io.File;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Stacje z otwartego katalogu radio-browser.info. Ulubione i ostatnio wklejone linki leza w skip-client/radio.txt. */
public class Radio {
    /** Kilka lustrzanych serwerow: gdy jeden nie odpowiada, pytamy nastepny. */
    static String[] servers = {"https://all.api.radio-browser.info", "https://de1.api.radio-browser.info", "https://nl1.api.radio-browser.info", "https://at1.api.radio-browser.info"};
    public static final String[] GENRES = {"pop", "rap", "rock", "dance", "lofi", "house", "80s", "metal"};

    public static volatile List<Track> found = List.of();
    public static volatile String status = "";
    private static final List<Track> favorites = new ArrayList<>();
    private static boolean loaded = false;
    private static volatile int asked = 0;

    private static File file() { return new File(Files2.dir("music"), "radio.txt"); }

    public static List<Track> favorites() {
        if (!loaded) {
            loaded = true;
            try {
                if (file().isFile()) for (String l : Files.readAllLines(file().toPath(), StandardCharsets.UTF_8)) {
                    String[] p = l.split("\t", -1);
                    if (p.length >= 4 && p[0].startsWith("http")) favorites.add(new Track(p[0], p[1], p[2], p[3]));
                }
            } catch (Exception e) {
                System.out.println("[Skip Client] Radio: " + e);
            }
        }
        return favorites;
    }

    public static boolean isFavorite(Track t) { return favorites().contains(t); }

    public static void toggleFavorite(Track t) {
        if (!favorites().remove(t)) favorites.add(t);
        StringBuilder s = new StringBuilder();
        for (Track f : favorites) s.append(String.join("\t", f.url, clean(f.station), clean(f.info), clean(f.picture))).append('\n');
        try {
            Files.writeString(file().toPath(), s.toString());
        } catch (Exception e) {
            System.out.println("[Skip Client] Radio: " + e);
        }
    }

    private static String clean(String s) { return s.replaceAll("[\\t\\r\\n]", " ").trim(); }

    /** Pusty tekst = najpopularniejsze w Twoim kraju. */
    public static void search(String text, boolean genre) {
        int mine = ++asked;
        status = "Searching...";
        Tex.IO.execute(() -> {
            String q = "/json/stations/search?codec=MP3&hidebroken=true&order=clickcount&reverse=true&limit=60&" + (text.isBlank()
                    ? "countrycode=" + country() : (genre ? "tag=" : "name=") + URLEncoder.encode(text.trim(), StandardCharsets.UTF_8));
            Exception last = null;
            for (String s : servers) try {
                List<Track> l = read(Net.text(s + q));
                if (mine != asked) return;
                found = l;
                status = l.isEmpty() ? "Nothing found" : "";
                return;
            } catch (Exception e) {
                last = e;
            }
            if (mine == asked) status = "No connection";
            System.out.println("[Skip Client] Radio: " + last);
        });
    }

    private static String country() {
        String c = Locale.getDefault().getCountry();
        return c.matches("[A-Z]{2}") ? c : "PL";
    }

    static List<Track> read(String json) {
        List<Track> l = new ArrayList<>();
        if (!(Json.parse(json) instanceof List<?> all)) return l;
        for (Object o : all) {
            String url = Json.str(o, "url_resolved"), name = clean(Json.str(o, "name"));
            if (url.isEmpty()) url = Json.str(o, "url");
            if (!url.startsWith("http") || name.isEmpty()) continue;
            Object rate = ((Map<?, ?>) o).get("bitrate");
            String info = Json.str(o, "countrycode") + (rate instanceof Double d && d > 0 ? "  " + d.intValue() + " kbps" : "");
            Track t = new Track(url, name, info.trim(), Json.str(o, "favicon"));
            t.id = Json.str(o, "stationuuid");
            if (!l.contains(t)) l.add(t);
        }
        return l;
    }

    /** Katalog prosi, zeby mu powiedziec, czego sie slucha: z tego uklada liste popularnych. */
    static void clicked(Track t) {
        if (!t.id.matches("[0-9a-fA-F-]{36}")) return;
        Tex.IO.execute(() -> {
            try {
                Net.text(servers[0] + "/json/url/" + t.id);
            } catch (Exception ignored) {
            }
        });
    }
}
