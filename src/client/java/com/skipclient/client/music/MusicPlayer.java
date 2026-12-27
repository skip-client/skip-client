package com.skipclient.client.music;

import com.skipclient.client.util.Files2;
import com.skipclient.client.util.Tex;
import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.SampleBuffer;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Random;

/**
 * Odtwarzacz MP3. Wrzucasz pliki do .minecraft/skip-client/music i sa na liscie bez restartu.
 * Wszystko poza samym dekodowaniem dzieje sie na watku gry.
 */
public class MusicPlayer {
    public static final MusicPlayer INSTANCE = new MusicPlayer();
    public static final int BANDS = 32;

    public final List<Track> tracks = new ArrayList<>();
    public final float[] bands = new float[BANDS];
    public volatile float volume = 0.5f;
    public boolean shuffle = false;
    /** 0 = bez powtarzania, 1 = cala lista, 2 = jeden utwor */
    public int repeat = 1;
    public volatile String error = "";

    /** Stacje, po ktorych chodza przyciski dalej i wstecz, gdy gra radio. */
    public List<Track> stations = List.of();
    private int retries = 0;
    private long startedAt = 0;
    private Track current;
    private Session session;
    private long resumeMs = 0;
    private String wanted = "";
    private int ticks = 0;
    private final Random random = new Random();

    private MusicPlayer() {}

    public static File dir() { return Files2.dir("music"); }

    public Track current() { return current; }
    public boolean isPlaying() { return session != null && !session.paused; }
    public long positionMs() { return session != null ? session.positionMs() : resumeMs; }

    public void tick() {
        if (ticks++ % 40 == 0) rescan();
        if (session != null && session.finished) {
            session = null;
            resumeMs = 0;
            if (current != null && current.live) { // radio samo sie nie konczy: zerwalo polaczenie
                if (com.skipclient.client.util.Zegar.ms() - startedAt > 60_000) retries = 0;
                if (retries++ < 3) start(current, 0); else error = current.station + ": no connection";
            } else if (error.isEmpty()) advance(1, true);
        }
        if (!isPlaying()) synchronized (bands) {
            for (int i = 0; i < BANDS; i++) bands[i] *= 0.8f;
        }
    }

    public void rescan() {
        File[] files = dir().listFiles((d, n) -> n.toLowerCase(Locale.ROOT).endsWith(".mp3"));
        if (files == null) files = new File[0];
        Arrays.sort(files, Comparator.comparing(f -> f.getName().toLowerCase(Locale.ROOT)));
        boolean same = files.length == tracks.size();
        for (int i = 0; same && i < files.length; i++) same = tracks.get(i).file.equals(files[i]);
        if (same) return;

        List<Track> old = new ArrayList<>(tracks);
        tracks.clear();
        for (File f : files) {
            Track t = null;
            for (Track o : old) if (o.file.equals(f)) t = o;
            if (t == null) {
                t = new Track(f);
                Tex.IO.execute(t::scan);
            }
            tracks.add(t);
        }
        if (current != null && !current.isStream() && !tracks.contains(current)) {
            stop();
            current = null;
            resumeMs = 0;
        }
        if (current == null && !tracks.isEmpty()) {
            current = tracks.get(0);
            for (Track t : tracks) if (t.key().equals(wanted)) current = t;
            if (!current.key().equals(wanted)) resumeMs = 0;
        }
    }

    public void play(Track t, long fromMs) {
        retries = 0;
        if (t.isStream()) Radio.clicked(t);
        start(t, fromMs);
    }

    private void start(Track t, long fromMs) {
        startedAt = com.skipclient.client.util.Zegar.ms();
        stop();
        error = "";
        current = t;
        session = new Session(t, Math.max(0, fromMs));
        session.start();
    }

    public void togglePause() {
        if (session != null && current.live) stop(); // wznowione radio ma grac to, co leci teraz, a nie to sprzed pauzy
        else if (session != null) session.setPaused(!session.paused);
        else if (current != null) play(current, current.live ? 0 : resumeMs);
    }

    public void seek(double fraction) {
        if (current == null || current.durationMs <= 0) return;
        long ms = (long) (current.durationMs * Math.max(0, Math.min(0.999, fraction)));
        boolean paused = session == null || session.paused;
        play(current, ms);
        if (paused) session.setPaused(true);
    }

    public void next() { advance(1, false); }

    public void previous() {
        if (positionMs() > 3000 && current != null && !current.isStream()) play(current, 0);
        else advance(-1, false);
    }

    private void advance(int dir, boolean auto) {
        List<Track> tracks = current != null && current.isStream() ? stations : this.tracks;
        if (tracks.isEmpty() || current != null && current.isStream() && (auto || !tracks.contains(current))) return;
        if (auto && repeat == 2 && current != null) {
            play(current, 0);
            return;
        }
        int i = tracks.indexOf(current), n = tracks.size();
        if (shuffle && n > 1) {
            int r = random.nextInt(n - 1);
            i = r >= i ? r + 1 : r;
        } else {
            i += dir;
            if (auto && i >= n && repeat == 0) return;
            i = Math.floorMod(i, n);
        }
        play(tracks.get(Math.min(i, n - 1)), 0);
    }

    private void stop() {
        if (session != null) {
            resumeMs = session.positionMs();
            session.kill();
        }
        session = null;
    }

    public void load(Properties p) {
        try {
            volume = Float.parseFloat(p.getProperty("_music.volume", "0.5"));
            repeat = Integer.parseInt(p.getProperty("_music.repeat", "1"));
            resumeMs = Long.parseLong(p.getProperty("_music.pos", "0"));
        } catch (NumberFormatException ignored) {
        }
        shuffle = Boolean.parseBoolean(p.getProperty("_music.shuffle", "false"));
        wanted = p.getProperty("_music.track", "");
        rescan();
    }

    public void save(Properties p) {
        p.setProperty("_music.volume", String.valueOf(volume));
        p.setProperty("_music.repeat", String.valueOf(repeat));
        p.setProperty("_music.shuffle", String.valueOf(shuffle));
        p.setProperty("_music.pos", String.valueOf(positionMs()));
        if (current != null) p.setProperty("_music.track", current.key());
    }

    public void shutdown() { stop(); }

    /** Jeden odtwarzany plik od podanego miejsca. */
    private class Session extends Thread {
        private final Track track;
        private final long startMs;
        private volatile boolean dead = false;
        volatile boolean paused = false, finished = false;
        private volatile SourceDataLine line;
        private final float[] window = new float[1024];
        private int filled = 0;

        Session(Track track, long startMs) {
            super("skip-music");
            setDaemon(true);
            this.track = track;
            this.startMs = startMs;
        }

        long positionMs() {
            SourceDataLine l = line;
            return startMs + (l == null ? 0 : l.getMicrosecondPosition() / 1000);
        }

        void setPaused(boolean p) {
            synchronized (this) {
                paused = p;
                SourceDataLine l = line;
                if (l != null) if (p) l.stop(); else l.start();
                notifyAll();
            }
        }

        void kill() {
            synchronized (this) {
                dead = true;
                notifyAll();
            }
            SourceDataLine l = line;
            if (l != null) {
                l.stop();
                l.flush();
            }
        }

        @Override
        public void run() {
            try (InputStream in = track.isStream() ? Stream.open(track) : new BufferedInputStream(new FileInputStream(track.file), 1 << 16)) {
                Bitstream bs = new Bitstream(in);
                Decoder decoder = new Decoder();
                double ms = 0;
                byte[] out = new byte[0];
                while (!dead) {
                    Header h = bs.readFrame();
                    if (h == null) break;
                    // przewijanie: same naglowki, bez dekodowania
                    if (ms + 200 < startMs && !track.live) {
                        ms += h.ms_per_frame();
                        bs.closeFrame();
                        continue;
                    }
                    SampleBuffer buf = (SampleBuffer) decoder.decodeFrame(h, bs);
                    ms += h.ms_per_frame();
                    int ch = buf.getChannelCount(), len = buf.getBufferLength();
                    short[] s = buf.getBuffer();
                    if (line == null) {
                        AudioFormat f = new AudioFormat(buf.getSampleFrequency(), 16, ch, true, false);
                        SourceDataLine l = AudioSystem.getSourceDataLine(f);
                        l.open(f, buf.getSampleFrequency() / 8 * ch * 2);
                        synchronized (this) {
                            line = l;
                            if (!paused) l.start();
                        }
                    }
                    synchronized (this) {
                        while (paused && !dead) wait();
                    }
                    if (dead) break;
                    analyse(s, len, ch, buf.getSampleFrequency());
                    if (out.length < len * 2) out = new byte[len * 2];
                    float v = volume * volume; // glosnosc odbierana przez ucho nie jest liniowa
                    for (int i = 0; i < len; i++) {
                        int x = (int) (s[i] * v);
                        out[i * 2] = (byte) x;
                        out[i * 2 + 1] = (byte) (x >> 8);
                    }
                    int off = 0;
                    while (off < len * 2 && !dead) {
                        int w = line.write(out, off, len * 2 - off);
                        off += w;
                        // zatrzymana linia oddaje mniej niz dostala: czekamy na wznowienie
                        if (off < len * 2) synchronized (this) {
                            if (paused && !dead) wait(); else if (w == 0 && !dead) wait(5);
                        }
                    }
                    bs.closeFrame();
                }
                if (line != null && !dead) line.drain();
            } catch (Throwable e) {
                if (!dead) error = track.label() + ": " + (e instanceof java.io.IOException && e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName());
            } finally {
                SourceDataLine l = line;
                if (l != null) l.close();
                finished = !dead;
            }
        }

        private void analyse(short[] s, int len, int ch, int rate) {
            for (int i = 0; i < len; i += ch) {
                window[filled++] = s[i] / 32768f;
                if (filled == window.length) {
                    filled = 0;
                    spectrum(window, rate);
                }
            }
        }
    }

    /** FFT 1024 probek podzielona na pasma rosnace logarytmicznie, 40 Hz - 14 kHz. */
    private void spectrum(float[] in, int rate) {
        int n = in.length;
        float[] re = new float[n], im = new float[n];
        for (int i = 0, j = 0; i < n; i++) {
            re[j] = in[i] * (0.5f - 0.5f * (float) Math.cos(2 * Math.PI * i / (n - 1)));
            int m = n >> 1;
            while (m >= 1 && j >= m) {
                j -= m;
                m >>= 1;
            }
            j += m;
        }
        for (int size = 2; size <= n; size <<= 1) {
            int half = size >> 1;
            for (int k = 0; k < half; k++) {
                float a = (float) (-2 * Math.PI * k / size), c = (float) Math.cos(a), d = (float) Math.sin(a);
                for (int i = k; i < n; i += size) {
                    int j = i + half;
                    float xr = re[j] * c - im[j] * d, xi = re[j] * d + im[j] * c;
                    re[j] = re[i] - xr;
                    im[j] = im[i] - xi;
                    re[i] += xr;
                    im[i] += xi;
                }
            }
        }
        synchronized (bands) {
            for (int b = 0; b < BANDS; b++) {
                double f0 = 40 * Math.pow(350, b / (double) BANDS), f1 = 40 * Math.pow(350, (b + 1) / (double) BANDS);
                int i0 = Math.max(1, (int) (f0 * n / rate)), i1 = Math.min(n / 2, Math.max(i0 + 1, (int) (f1 * n / rate)));
                float max = 0;
                for (int i = i0; i < i1; i++) max = Math.max(max, re[i] * re[i] + im[i] * im[i]);
                double db = 10 * Math.log10(max + 1e-9) + b * 0.35; // wysokie tony sa z natury cichsze
                float v = (float) Math.max(0, Math.min(1, (db - 6) / 42));
                bands[b] = v > bands[b] ? bands[b] + (v - bands[b]) * 0.7f : bands[b] * 0.84f + v * 0.16f;
            }
        }
    }
}
