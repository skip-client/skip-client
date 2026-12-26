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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Wklejane linki. YouTube i Spotify graja u siebie (przegladarka, aplikacja), a klient nimi steruje i pokazuje, co leci.
 * Linki do MP3 i radia graja prosto w kliencie.
 */
public class Links {
    public enum Kind { YOUTUBE, SPOTIFY, STREAM, SEARCH }

    public static class Link {
        public final String url;
        public volatile String title;

        Link(String url, String title) {
            this.url = url;
            this.title = title;
        }
    }

    private static final Pattern YOUTUBE = Pattern.compile("(?:youtube\\.com/(?:watch\\?(?:[^#]*&)?v=|shorts/|live/|embed/)|youtu\\.be/)([A-Za-z0-9_-]{11})");
    private static final Pattern PLAYLIST = Pattern.compile("youtube\\.com/.*[?&]list=([A-Za-z0-9_-]{10,60})");
    private static final Pattern SPOTIFY = Pattern.compile("open\\.spotify\\.com/(?:intl-[a-z]+/)?(track|album|playlist|artist|episode)/([A-Za-z0-9]{22})");
    private static final List<Link> saved = new ArrayList<>();
    private static boolean loaded = false;
    static java.util.function.Consumer<String> browser = Files2::browse;
    static String oembed = "https://www.youtube.com/oembed";

    private static File file() { return new File(Files2.dir("music"), "youtube.txt"); }

    public static List<Link> saved() {
        if (!loaded) {
            loaded = true;
            try {
                if (file().isFile()) for (String l : Files.readAllLines(file().toPath(), StandardCharsets.UTF_8)) {
                    String[] p = l.split("\t", 2);
                    if (p[0].startsWith("https://www.youtube.com/")) saved.add(new Link(p[0], p.length > 1 ? p[1] : p[0]));
                }
            } catch (Exception e) {
                System.out.println("[Skip Client] Linki: " + e);
            }
        }
        return saved;
    }

    private static void store() {
        StringBuilder s = new StringBuilder();
        for (Link l : saved) s.append(l.url).append('\t').append(l.title.replaceAll("\\s+", " ")).append('\n');
        try {
            Files.writeString(file().toPath(), s.toString());
        } catch (Exception e) {
            System.out.println("[Skip Client] Linki: " + e);
        }
    }

    public static void remove(Link l) {
        saved.remove(l);
        store();
    }

    /** Adresy skladane od nowa z samego numeru filmu, wiec do przegladarki nie trafi nic podejrzanego. */
    static String normal(String text) {
        Matcher m = YOUTUBE.matcher(text);
        if (m.find()) return "https://www.youtube.com/watch?v=" + m.group(1);
        m = PLAYLIST.matcher(text);
        if (m.find()) return "https://www.youtube.com/playlist?list=" + m.group(1);
        m = SPOTIFY.matcher(text);
        return m.find() ? "spotify:" + m.group(1) + ":" + m.group(2) : null;
    }

    public static Kind open(String input) {
        String text = input.trim(), known = normal(text);
        if (known != null && known.startsWith("spotify:")) {
            browser.accept(known);
            return Kind.SPOTIFY;
        }
        if (known != null) {
            play(add(known));
            return Kind.YOUTUBE;
        }
        if (text.matches("(?i)https?://\\S+")) {
            String name = text.replaceAll("[?#].*", "").replaceAll(".*/", "").replaceAll("(?i)\\.mp3$", "").replace("%20", " ").replace('_', ' ');
            Track t = new Track(text, name.isEmpty() ? "Link" : name, "Link", "");
            MusicPlayer.INSTANCE.play(t, 0);
            return Kind.STREAM;
        }
        browser.accept("https://www.youtube.com/results?search_query=" + URLEncoder.encode(text, StandardCharsets.UTF_8));
        return Kind.SEARCH;
    }

    private static Link add(String url) {
        for (Link l : saved()) if (l.url.equals(url)) return l;
        Link l = new Link(url, url.replace("https://www.youtube.com/", ""));
        saved.add(0, l);
        store();
        Tex.IO.execute(() -> {
            try {
                String t = Json.str(Json.object(Net.text(oembed + "?format=json&url=" + URLEncoder.encode(url, StandardCharsets.UTF_8))), "title");
                if (t.isEmpty()) return;
                l.title = t;
                net.minecraft.client.Minecraft.getInstance().execute(Links::store);
            } catch (Exception ignored) { // prywatny film albo brak sieci: zostaje sam adres
            }
        });
        return l;
    }

    public static void play(Link l) { browser.accept(l.url); }
}
