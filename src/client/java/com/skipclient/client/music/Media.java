package com.skipclient.client.music;

/** To, co teraz gra, niezaleznie od zrodla. HUD, menu i klawisze korzystaja tylko z tej klasy. */
public class Media {
    private static final MusicPlayer MP3 = MusicPlayer.INSTANCE;
    private static final Spotify SPOTIFY = Spotify.INSTANCE;
    private static final float[] FAKE = new float[MusicPlayer.BANDS];
    /** Spotify nie oddaje dzwieku, wiec slupki przy nim sa tylko animacja. */
    public static boolean animateSpotify = true;
    private static boolean lastSpotify = false;

    /** Gra to, co jest wlaczone. Gdy oba stoja, zostaje ostatnio uzywane. */
    public static boolean isSpotify() {
        if (!SPOTIFY.ready()) return false;
        if (MP3.isPlaying()) lastSpotify = false;
        else if (SPOTIFY.playing || MP3.current() == null) lastSpotify = true;
        return lastSpotify;
    }

    private static boolean mp3Was = false, spotifyWas = false;
    private static long switched = 0;

    /** Dwie piosenki naraz to halas: gdy rusza jedno zrodlo, drugie staje. */
    public static void tick() {
        boolean m = MP3.isPlaying(), s = SPOTIFY.ready() && SPOTIFY.playing;
        long now = com.skipclient.client.util.Zegar.ms();
        if (m && s && now - switched > 2500) { // Spotify odpowiada z opoznieniem, stad przerwa
            switched = now;
            if (m != mp3Was) SPOTIFY.toggle(); else if (s != spotifyWas) MP3.togglePause();
        }
        mp3Was = m;
        spotifyWas = s;
    }

    public static boolean exists() { return isSpotify() || MP3.current() != null; }
    public static boolean isPlaying() { return isSpotify() ? SPOTIFY.playing : MP3.isPlaying(); }

    public static String title() {
        if (isSpotify()) return SPOTIFY.title;
        return MP3.current() == null ? "" : MP3.current().title;
    }

    public static String artist() {
        if (isSpotify()) return SPOTIFY.artist;
        return MP3.current() == null ? "" : MP3.current().artist;
    }

    public static long positionMs() { return isSpotify() ? SPOTIFY.positionMs() : MP3.positionMs(); }

    public static long durationMs() {
        if (isSpotify()) return SPOTIFY.durationMs;
        return MP3.current() == null || MP3.current().live ? 0 : MP3.current().durationMs;
    }

    public static float progress() {
        long d = durationMs();
        return d <= 0 ? 0 : Math.max(0, Math.min(1, (float) positionMs() / d));
    }

    public static void toggle() { if (isSpotify()) SPOTIFY.toggle(); else MP3.togglePause(); }
    public static void next() { if (isSpotify()) SPOTIFY.next(); else MP3.next(); }
    public static void previous() { if (isSpotify()) SPOTIFY.previous(); else MP3.previous(); }
    public static void seek(double f) { if (isSpotify()) SPOTIFY.seek(f); else MP3.seek(f); }

    public static float[] bands() {
        if (!isSpotify()) return MP3.bands;
        double t = com.skipclient.client.util.Zegar.ms() % 10000000L / 1000.0, beat = Math.pow(Math.max(0, Math.sin(t * Math.PI * 2)), 3);
        for (int i = 0; i < FAKE.length; i++) {
            double k = i / (double) FAKE.length;
            double v = SPOTIFY.playing && animateSpotify
                    ? (0.28 + 0.2 * Math.sin(t * (2.1 + k * 5) + i * 1.9) + 0.16 * Math.sin(t * (5.3 - k * 2) + i * 0.7) + 0.3 * beat * (1 - k)) * (1 - 0.45 * k) : 0;
            FAKE[i] += (float) ((Math.max(0, v) - FAKE[i]) * 0.18);
        }
        return FAKE;
    }

    public static float bass() {
        float[] b = bands();
        return (b[1] + b[2] + b[3] + b[4]) / 4;
    }
}
