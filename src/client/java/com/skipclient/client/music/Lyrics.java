package com.skipclient.client.music;

import com.skipclient.client.util.Tex;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Tekst piosenki z pliku .lrc polozonego obok MP3 (ta sama nazwa) albo "Wykonawca - Tytul.lrc". */
public class Lyrics {
    public record Line(long ms, String text) {}

    private static final Pattern TIME = Pattern.compile("\\[(\\d+):(\\d+)(?:[.:](\\d+))?]");
    private static String asked = "";
    private static volatile List<Line> lines = List.of();

    public static List<Line> get() {
        String name = Media.artist() + " - " + Media.title();
        Track t = Media.isSpotify() ? null : MusicPlayer.INSTANCE.current();
        String key = t == null || t.isStream() ? name : t.file.getName();
        if (!key.equals(asked)) {
            asked = key;
            lines = List.of();
            Tex.IO.execute(() -> {
                String own = t == null || t.isStream() ? name : key.substring(0, key.length() - 4);
                for (String n : new String[]{own, name}) {
                    File f = new File(MusicPlayer.dir(), n.replaceAll("[\\\\/:*?\"<>|]", "") + ".lrc");
                    if (!f.isFile()) continue;
                    try {
                        lines = parse(Files.readString(f.toPath(), StandardCharsets.UTF_8));
                        return;
                    } catch (Exception e) {
                        System.out.println("[Skip Client] Tekst " + f.getName() + ": " + e);
                    }
                }
            });
        }
        return lines;
    }

    static List<Line> parse(String s) {
        List<Line> l = new ArrayList<>();
        for (String row : s.split("\\R")) {
            Matcher m = TIME.matcher(row);
            List<Long> at = new ArrayList<>();
            int end = 0;
            while (m.find() && m.start() == end) {
                String f = m.group(3) == null ? "0" : m.group(3);
                at.add(Long.parseLong(m.group(1)) * 60000 + Long.parseLong(m.group(2)) * 1000 + (long) (Double.parseDouble("0." + f) * 1000));
                end = m.end();
            }
            for (long a : at) l.add(new Line(a, row.substring(end).trim()));
        }
        l.sort(Comparator.comparingLong(Line::ms));
        return l;
    }

    /** Numer aktualnej linijki albo -1 przed pierwsza. */
    public static int index(List<Line> l, long ms) {
        int i = -1;
        while (i + 1 < l.size() && l.get(i + 1).ms <= ms) i++;
        return i;
    }
}
