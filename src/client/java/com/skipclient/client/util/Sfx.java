package com.skipclient.client.util;

import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.SampleBuffer;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Krotkie dzwieki: 22 gotowe i wlasne pliki MP3 albo WAV z .minecraft/skip-client/sounds.
 * Wszystko miesza jeden watek na jednej otwartej linii, dlatego trafienie slychac od razu i bez trzaskow.
 */
public class Sfx {
    public static final List<String> BUILT_IN = List.of("Ding", "Pop", "Bonk", "Coin", "Laser", "Punch", "Click", "Bell", "Glass", "8bit", "Bass",
            "Sword", "Boom", "Win", "Heartbeat", "Airhorn", "Slash", "Bubble", "Magic", "Squeak", "Fail", "Tick");
    private static final int RATE = 44100, CHUNK = 441, MAX_SECONDS = 15, MAX_VOICES = 12;

    /** Mono, 44,1 kHz. */
    private record Clip(float[] data, long stamp) {}

    private static class Voice {
        final float[] data;
        final float volume, step;
        double pos = 0;

        Voice(float[] data, float volume, float step) {
            this.data = data;
            this.volume = volume;
            this.step = step;
        }
    }

    private static final Map<String, Clip> CACHE = new ConcurrentHashMap<>();
    private static final LinkedBlockingQueue<Voice> QUEUE = new LinkedBlockingQueue<>();
    private static Thread mixer;
    private static List<String> files = List.of();
    private static long scanned = 0;
    /** Glosnosc wszystkich dzwiekow klienta. */
    public static volatile float master = 1;

    public static File dir() { return Files2.dir("sounds"); }

    /** Gotowe dzwieki i pliki z folderu, do wyboru w ustawieniach. */
    public static List<String> names() {
        long now = com.skipclient.client.util.Zegar.ms();
        if (now - scanned > 2000) {
            scanned = now;
            String[] f = dir().list((d, n) -> n.toLowerCase(Locale.ROOT).matches(".*\\.(mp3|wav)"));
            if (f == null) f = new String[0];
            Arrays.sort(f);
            files = List.of(f);
        }
        List<String> l = new ArrayList<>(BUILT_IN);
        l.addAll(files);
        return l;
    }

    public static void play(String name, float volume, float pitch) {
        if (volume <= 0 || name == null || name.isEmpty() || name.equals("None")) return;
        Clip c = CACHE.get(name);
        long stamp = BUILT_IN.contains(name) ? 0 : new File(dir(), name).lastModified();
        if (c != null && c.stamp == stamp) {
            start(c, volume, pitch);
            return;
        }
        Tex.IO.execute(() -> {
            try {
                Clip fresh = new Clip(load(name), stamp);
                CACHE.put(name, fresh);
                start(fresh, volume, pitch);
            } catch (Throwable e) {
                CACHE.put(name, new Clip(new float[0], stamp));
                System.out.println("[Skip Client] Dzwiek " + name + ": " + e);
            }
        });
    }

    private static synchronized void start(Clip c, float volume, float pitch) {
        if (c.data.length == 0 || QUEUE.size() > MAX_VOICES) return;
        QUEUE.add(new Voice(c.data, volume * master, Math.max(0.25f, Math.min(4, pitch))));
        if (mixer == null || !mixer.isAlive()) {
            mixer = new Thread(Sfx::mix, "skip-sfx");
            mixer.setDaemon(true);
            mixer.start();
        }
    }

    private static void mix() {
        List<Voice> on = new ArrayList<>();
        AudioFormat f = new AudioFormat(RATE, 16, 2, true, false);
        try (SourceDataLine line = AudioSystem.getSourceDataLine(f)) {
            line.open(f, CHUNK * 4 * 4);
            line.start();
            float[] sum = new float[CHUNK];
            byte[] out = new byte[CHUNK * 4];
            while (true) {
                if (on.isEmpty()) {
                    Voice v = QUEUE.poll(8, TimeUnit.SECONDS);
                    if (v == null) return; // cisza: oddajemy karte dzwiekowa, nastepny dzwiek otworzy ja znowu
                    on.add(v);
                }
                QUEUE.drainTo(on);
                while (on.size() > MAX_VOICES) on.remove(0);
                Arrays.fill(sum, 0);
                for (Iterator<Voice> it = on.iterator(); it.hasNext(); ) {
                    Voice v = it.next();
                    for (int i = 0; i < CHUNK; i++) {
                        int p = (int) v.pos;
                        if (p + 1 >= v.data.length) {
                            it.remove();
                            break;
                        }
                        float t = (float) (v.pos - p);
                        sum[i] += (v.data[p] * (1 - t) + v.data[p + 1] * t) * v.volume;
                        v.pos += v.step;
                    }
                }
                for (int i = 0; i < CHUNK; i++) {
                    // lagodne ograniczenie: kilka dzwiekow naraz nie trzeszczy
                    float x = sum[i], a = Math.abs(x);
                    if (a > 0.8f) x = Math.signum(x) * (0.8f + 0.2f * (float) Math.tanh((a - 0.8f) * 5));
                    int s = (int) (x * 32767);
                    out[i * 4] = out[i * 4 + 2] = (byte) s;
                    out[i * 4 + 1] = out[i * 4 + 3] = (byte) (s >> 8);
                }
                line.write(out, 0, out.length);
            }
        } catch (Throwable e) {
            QUEUE.clear();
            System.out.println("[Skip Client] Brak wyjscia dzwieku: " + e);
        }
    }

    private static float[] load(String name) throws Exception {
        boolean own = !BUILT_IN.contains(name);
        InputStream raw = own ? new FileInputStream(new File(dir(), new File(name).getName()))
                : Sfx.class.getResourceAsStream("/assets/skip-client/sfx/" + name.toLowerCase(Locale.ROOT) + ".wav");
        try (InputStream in = new BufferedInputStream(raw)) {
            return own && name.toLowerCase(Locale.ROOT).endsWith(".mp3") ? mp3(in) : wav(in);
        }
    }

    private static float[] wav(InputStream in) throws Exception {
        try (AudioInputStream a = AudioSystem.getAudioInputStream(in)) {
            AudioFormat f = a.getFormat();
            AudioFormat pcm = new AudioFormat(f.getSampleRate(), 16, f.getChannels(), true, false);
            try (AudioInputStream p = f.matches(pcm) ? a : AudioSystem.getAudioInputStream(pcm, a)) {
                int ch = f.getChannels();
                byte[] b = p.readNBytes((int) f.getSampleRate() * MAX_SECONDS * ch * 2);
                float[] mono = new float[b.length / 2 / ch];
                for (int i = 0; i < mono.length; i++) {
                    int s = 0;
                    for (int c = 0; c < ch; c++) s += (short) ((b[(i * ch + c) * 2] & 255) | b[(i * ch + c) * 2 + 1] << 8);
                    mono[i] = s / 32768f / ch;
                }
                return resample(mono, f.getSampleRate());
            }
        }
    }

    private static float[] mp3(InputStream in) throws Exception {
        Bitstream bs = new Bitstream(in);
        Decoder d = new Decoder();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int rate = RATE, frames = 0;
        for (Header h; (h = bs.readFrame()) != null; bs.closeFrame()) {
            SampleBuffer s = (SampleBuffer) d.decodeFrame(h, bs);
            rate = s.getSampleFrequency();
            int ch = s.getChannelCount();
            for (int i = 0; i + ch <= s.getBufferLength(); i += ch) {
                int v = 0;
                for (int c = 0; c < ch; c++) v += s.getBuffer()[i + c];
                v /= ch;
                out.write(v);
                out.write(v >> 8);
                frames++;
            }
            if (frames > rate * MAX_SECONDS) break;
        }
        byte[] b = out.toByteArray();
        int from = 0; // MP3 zawsze zaczyna sie chwila ciszy: ucinamy ja, zeby dzwiek trafienia sie nie spoznial
        while (from + 1 < b.length && Math.abs((short) ((b[from] & 255) | b[from + 1] << 8)) < 200) from += 2;
        float[] mono = new float[(b.length - from) / 2];
        for (int i = 0; i < mono.length; i++) mono[i] = (short) ((b[from + i * 2] & 255) | b[from + i * 2 + 1] << 8) / 32768f;
        return resample(mono, rate);
    }

    private static float[] resample(float[] in, float rate) {
        if (Math.abs(rate - RATE) < 1 || in.length < 2) return in;
        float[] out = new float[(int) (in.length * (RATE / rate))];
        for (int i = 0; i < out.length; i++) {
            double p = i * (double) rate / RATE;
            int a = Math.min(in.length - 2, (int) p);
            float t = (float) Math.min(1, p - a);
            out[i] = in[a] * (1 - t) + in[a + 1] * t;
        }
        return out;
    }
}
