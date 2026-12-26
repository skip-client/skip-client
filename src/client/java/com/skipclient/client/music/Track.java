package com.skipclient.client.music;

import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Header;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

/** Plik MP3 razem z tytulem, wykonawca, dlugoscia i okladka z tagu ID3. */
public class Track {
    /** null dla radia i linkow. */
    public final File file;
    /** null dla plikow. */
    public final String url;
    /** Radio: nazwa stacji, kraj i jakosc, adres obrazka, numer w katalogu. */
    public String station = "", info = "", picture = "", id = "";
    /** Radio na zywo nie ma konca ani przewijania. */
    public volatile boolean live = false;
    public volatile String title, artist = "";
    public volatile long durationMs = 0;
    public volatile boolean scanned = false;

    public Track(File file) {
        this.file = file;
        this.url = null;
        String n = file.getName();
        this.title = n.substring(0, n.length() - 4);
    }

    public Track(String url, String station, String info, String picture) {
        this.file = null;
        this.url = url;
        this.title = this.station = station;
        this.info = info;
        this.picture = picture;
        this.scanned = true;
    }

    public boolean isStream() { return url != null; }
    /** Nazwa w zapisie ustawien. */
    String key() { return url != null ? url : file.getName(); }

    @Override public boolean equals(Object o) { return o instanceof Track t && t.key().equals(key()); }
    @Override public int hashCode() { return key().hashCode(); }

    /** Radio podalo, co teraz leci: "Wykonawca - Tytul". */
    void nowPlaying(String s) {
        int i = s.indexOf(" - ");
        artist = i > 0 ? s.substring(0, i).trim() : station;
        title = s.isEmpty() ? station : i > 0 ? s.substring(i + 3).trim() : s;
    }

    public String label() { return artist.isEmpty() ? title : artist + " - " + title; }

    public void scan() {
        try {
            readTag(false);
        } catch (Exception ignored) {
        }
        try (InputStream in = new BufferedInputStream(new FileInputStream(file))) {
            Bitstream bs = new Bitstream(in);
            Header h = bs.readFrame();
            if (h != null) durationMs = (long) h.total_ms((int) Math.min(Integer.MAX_VALUE, file.length()));
            bs.close();
        } catch (Exception ignored) {
        }
        scanned = true;
    }

    public byte[] cover() {
        try {
            if (isStream()) return picture.startsWith("http") ? com.skipclient.client.util.Net.bytes(picture, 4_000_000) : null;
            return readTag(true);
        } catch (Exception e) {
            return null;
        }
    }

    private byte[] readTag(boolean wantCover) throws Exception {
        try (InputStream in = new BufferedInputStream(new FileInputStream(file))) {
            byte[] h = in.readNBytes(10);
            if (h.length < 10 || h[0] != 'I' || h[1] != 'D' || h[2] != '3') return null;
            int ver = h[3];
            if (ver < 3) return null;
            byte[] d = in.readNBytes(syncsafe(h, 6));
            int pos = 0;
            if ((h[5] & 0x40) != 0) pos = ver == 4 ? syncsafe(d, 0) : be(d, 0) + 4;
            while (pos + 10 <= d.length && d[pos] != 0) {
                String id = new String(d, pos, 4, StandardCharsets.ISO_8859_1);
                int size = ver == 4 ? syncsafe(d, pos + 4) : be(d, pos + 4);
                int s = pos + 10;
                if (size <= 0 || s + size > d.length) break;
                if (wantCover) {
                    if (id.equals("APIC")) return picture(d, s, size);
                } else if (id.equals("TIT2")) {
                    String t = text(d, s, size);
                    if (!t.isEmpty()) title = t;
                } else if (id.equals("TPE1")) {
                    artist = text(d, s, size);
                }
                pos = s + size;
            }
        }
        return null;
    }

    private static byte[] picture(byte[] d, int s, int size) {
        int end = s + size, enc = d[s], p = s + 1;
        while (p < end && d[p] != 0) p++;
        p += 2; // zero po typie MIME + rodzaj obrazka
        if (enc == 1 || enc == 2) {
            while (p + 1 < end && (d[p] != 0 || d[p + 1] != 0)) p += 2;
            p += 2;
        } else {
            while (p < end && d[p] != 0) p++;
            p++;
        }
        return p >= end ? null : java.util.Arrays.copyOfRange(d, p, end);
    }

    private static String text(byte[] d, int s, int size) {
        Charset c = switch (d[s]) {
            case 1 -> StandardCharsets.UTF_16;
            case 2 -> StandardCharsets.UTF_16BE;
            case 3 -> StandardCharsets.UTF_8;
            default -> StandardCharsets.ISO_8859_1;
        };
        String t = new String(d, s + 1, size - 1, c);
        int z = t.indexOf('\0');
        return (z >= 0 ? t.substring(0, z) : t).trim();
    }

    private static int syncsafe(byte[] b, int o) {
        return (b[o] & 127) << 21 | (b[o + 1] & 127) << 14 | (b[o + 2] & 127) << 7 | (b[o + 3] & 127);
    }

    private static int be(byte[] b, int o) {
        return (b[o] & 255) << 24 | (b[o + 1] & 255) << 16 | (b[o + 2] & 255) << 8 | (b[o + 3] & 255);
    }
}
