package com.skipclient.client.music;

import com.skipclient.client.util.Files2;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Base64;
import java.util.Locale;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Laczy sie z aplikacja Spotify albo YouTube w przegladarce, wlaczonymi na tym samym komputerze. Bez logowania, konta dewelopera i Premium.
 * Windows: systemowe sterowanie multimediami, Linux: playerctl, Mac: AppleScript.
 */
public class Spotify {
    public enum State { OFF, CONNECTING, NO_APP, OK, ERROR }

    public static final Spotify INSTANCE = new Spotify();

    public volatile State state = State.OFF;
    public volatile String error = "";
    public volatile String title = "", artist = "";
    public volatile boolean playing = false;
    public volatile long durationMs = 0;
    /** Zmienia sie z kazdym utworem i gdy doczyta sie okladka. */
    public volatile int coverVersion = 0;
    public volatile byte[] cover = null;
    /** Z czym sie laczyc: "spotify", "browser" (YouTube) albo "any". */
    public volatile String source = "spotify";
    private static final String BROWSERS = "firefox,chromium,chrome,google-chrome,brave,opera,vivaldi,edge,msedge,zen,librewolf,plasma-browser-integration";

    private volatile long posMs = 0, posAt = 0;
    private volatile boolean enabled = false;
    private Thread worker;
    private final LinkedBlockingQueue<String> commands = new LinkedBlockingQueue<>();

    private Spotify() {}

    public boolean ready() { return state == State.OK && !title.isEmpty(); }

    public long positionMs() {
        long p = posMs + (playing ? com.skipclient.client.util.Zegar.ms() - posAt : 0);
        return durationMs > 0 ? Math.min(p, durationMs) : p;
    }

    public void toggle() {
        posMs = positionMs();
        posAt = com.skipclient.client.util.Zegar.ms();
        playing = !playing; // od razu na ekranie, potwierdzenie przyjdzie za chwile
        commands.add("toggle");
    }

    public void next() { commands.add("next"); }
    public void previous() { commands.add("previous"); }

    public void seek(double fraction) {
        if (durationMs <= 0) return;
        posMs = (long) (durationMs * Math.max(0, Math.min(1, fraction)));
        posAt = com.skipclient.client.util.Zegar.ms();
        commands.add("seek:" + posMs);
    }

    public synchronized void connect() {
        enabled = true;
        if (worker != null && worker.isAlive()) return;
        state = State.CONNECTING;
        error = "";
        commands.clear();
        commands.add("status"); // pierwsze pytanie od razu
        worker = new Thread(this::loop, "skip-spotify");
        worker.setDaemon(true);
        worker.start();
    }

    public synchronized void disconnect() {
        enabled = false;
        commands.add("status");
        state = State.OFF;
        playing = false;
        title = artist = "";
        cover = null;
    }

    private void loop() {
        while (enabled) {
            try (Link link = open()) {
                while (enabled) {
                    String c = commands.poll(state == State.OK ? 1000 : 2500, TimeUnit.MILLISECONDS);
                    if (!enabled) break;
                    String[] p = (c == null ? "status" : c).split(":");
                    read(link.ask(p[0], source, p.length > 1 ? Long.parseLong(p[1]) : 0));
                    // po zmianie utworu odtwarzacz potrzebuje chwili, zeby podac nowy tytul
                    if (c != null && !c.equals("status")) {
                        Thread.sleep(250);
                        read(link.ask("status", source, 0));
                    }
                }
            } catch (InterruptedException e) {
                return;
            } catch (Exception e) {
                if (!enabled) break;
                state = State.ERROR;
                error = e.getMessage() == null ? e.toString() : e.getMessage();
                playing = false;
                try {
                    Thread.sleep(5000);
                } catch (InterruptedException x) {
                    return;
                }
            }
        }
        state = State.OFF;
    }

    /** Odpowiedz: OK, gra 0/1, pozycja, dlugosc, tytul, wykonawca, okladka. Teksty w base64. */
    void read(String line) throws IOException {
        if (!enabled) return;
        String[] p = line.split("\t", -1);
        if (p[0].equals("NONE")) {
            state = State.NO_APP;
            playing = false;
            title = artist = "";
            return;
        }
        if (p[0].equals("ERR") || p.length < 7) throw new IOException(p.length > 1 && p[0].equals("ERR") ? text(p[1]) : "Nieznana odpowiedz: " + line);
        String t = text(p[4]), a = text(p[5]);
        if (!t.equals(title) || !a.equals(artist)) {
            cover = null;
            coverVersion++;
        }
        playing = p[1].equals("1");
        posMs = Long.parseLong(p[2]);
        posAt = com.skipclient.client.util.Zegar.ms();
        durationMs = Long.parseLong(p[3]);
        title = t;
        artist = a;
        state = State.OK;
        if (p[6].length() > 1 && cover == null) {
            byte[] img = p[6].startsWith("http") || p[6].startsWith("file:") ? download(p[6]) : Base64.getDecoder().decode(p[6]);
            if (img != null) {
                cover = img;
                coverVersion++;
            }
        }
    }

    private static String text(String b64) { return new String(Base64.getDecoder().decode(b64), StandardCharsets.UTF_8); }
    private static String b64(String s) { return Base64.getEncoder().encodeToString(s.getBytes(StandardCharsets.UTF_8)); }

    private String failedCover = "";

    /** Okladki tylko z serwerow Spotify i YouTube albo z pliku, ktory podal odtwarzacz na tym komputerze. */
    private byte[] download(String address) {
        if (address.equals(failedCover)) return null;
        try {
            URI u = URI.create(address);
            if (u.getScheme().equals("file")) {
                Path f = Path.of(u);
                return Files.size(f) < 8_000_000 ? Files.readAllBytes(f) : null;
            }
            String host = u.getHost() == null ? "" : u.getHost().toLowerCase(Locale.ROOT);
            if (!u.getScheme().equals("https") || !(host.endsWith(".scdn.co") || host.endsWith(".spotifycdn.com") || host.endsWith(".ytimg.com"))) return null;
            HttpURLConnection c = (HttpURLConnection) u.toURL().openConnection();
            c.setConnectTimeout(4000);
            c.setReadTimeout(6000);
            try (InputStream in = c.getInputStream()) {
                return in.readNBytes(8_000_000);
            } finally {
                c.disconnect();
            }
        } catch (Exception e) {
            failedCover = address;
            return null;
        }
    }

    // ---------- systemy ----------

    interface Link extends AutoCloseable {
        String ask(String command, String source, long value) throws Exception;

        @Override default void close() {}
    }

    private Link open() throws Exception {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (os.contains("win")) return new Windows("powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-File");
        return os.contains("mac") ? Spotify::mac : Spotify::linux;
    }

    /** Jeden proces PowerShella przez cala gre: pytanie w jednej linii, odpowiedz w jednej linii. */
    static class Windows implements Link {
        private final Process process;
        private final OutputStream in;
        private final BufferedReader out;

        Windows(String... command) throws Exception {
            Path script = Files2.dir("spotify").toPath().resolve("spotify.ps1");
            try (InputStream s = Spotify.class.getResourceAsStream("/assets/skip-client/spotify/spotify.ps1")) {
                Files.copy(s, script, StandardCopyOption.REPLACE_EXISTING);
            }
            String[] all = java.util.Arrays.copyOf(command, command.length + 1);
            all[command.length] = script.toString();
            process = new ProcessBuilder(all).redirectError(new java.io.File("NUL")).start();
            in = process.getOutputStream();
            out = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8));
            String first = out.readLine();
            if (first == null || !first.equals("READY")) {
                close();
                throw new IOException(first != null && first.startsWith("ERR\t") ? text(first.substring(4)) : "Windows nie pozwolil uruchomic polaczenia");
            }
        }

        @Override
        public String ask(String command, String source, long value) throws Exception {
            in.write((command + " " + source + " " + value + "\n").getBytes(StandardCharsets.UTF_8));
            in.flush();
            String s = out.readLine();
            if (s == null) throw new IOException("Polaczenie przerwane");
            return s;
        }

        @Override
        public void close() {
            try {
                in.close(); // skrypt konczy sie sam, gdy zamknie sie wejscie
            } catch (IOException ignored) {
            }
            process.destroy();
        }
    }

    private static String run(int[] exit, String... command) throws Exception {
        Process p = new ProcessBuilder(command).redirectErrorStream(true).start();
        p.getOutputStream().close();
        String s = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        if (!p.waitFor(4, TimeUnit.SECONDS)) p.destroyForcibly();
        else exit[0] = p.exitValue();
        return s.endsWith("\n") ? s.substring(0, s.length() - 1) : s;
    }

    private static long number(String s) {
        try {
            return (long) Double.parseDouble(s.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String linux(String command, String source, long value) throws Exception {
        String player = switch (source) { case "browser" -> BROWSERS; case "any" -> "spotify,%any"; default -> "spotify"; };
        int[] exit = {1};
        try {
            switch (command) {
                case "toggle" -> run(exit, "playerctl", "-p", player, "play-pause");
                case "next", "previous" -> run(exit, "playerctl", "-p", player, command);
                case "seek" -> run(exit, "playerctl", "-p", player, "position", String.format(Locale.ROOT, "%.3f", value / 1000.0));
                default -> { }
            }
            String s = run(exit, "playerctl", "-p", player, "metadata", "--format",
                    "{{status}}\t{{position}}\t{{mpris:length}}\t{{title}}\t{{artist}}\t{{mpris:artUrl}}");
            String[] p = s.split("\t", -1);
            if (exit[0] != 0 || p.length < 6) return "NONE";
            return String.join("\t", "OK", p[0].equals("Playing") ? "1" : "0", String.valueOf(number(p[1]) / 1000), String.valueOf(number(p[2]) / 1000),
                    b64(p[3]), b64(p[4]), p[5].isEmpty() ? "-" : p[5]);
        } catch (IOException e) {
            throw new IOException("Zainstaluj playerctl: sudo pacman -S playerctl");
        }
    }

    private static String mac(String command, String source, long value) throws Exception {
        if (source.equals("browser")) throw new IOException("Mac: only Spotify");
        String tell = "if application \"Spotify\" is running then tell application \"Spotify\"\n";
        int[] exit = {1};
        String action = switch (command) {
            case "toggle" -> "playpause";
            case "next" -> "next track";
            case "previous" -> "previous track";
            case "seek" -> "set player position to " + value / 1000;
            default -> null;
        };
        if (action != null) run(exit, "osascript", "-e", tell + action + "\nend tell\nend if");
        String s = run(exit, "osascript", "-e", tell + "set t to current track\nreturn (player state as string) & tab & (player position as string) & tab & "
                + "(duration of t as string) & tab & (name of t) & tab & (artist of t) & tab & (artwork url of t)\nend tell\nend if");
        String[] p = s.split("\t", -1);
        if (exit[0] != 0 || p.length < 6) return "NONE";
        double sec = 0;
        try {
            sec = Double.parseDouble(p[1].trim().replace(',', '.'));
        } catch (NumberFormatException ignored) {
        }
        return String.join("\t", "OK", p[0].equals("playing") ? "1" : "0", String.valueOf((long) (sec * 1000)), String.valueOf(number(p[2])), b64(p[3]), b64(p[4]),
                p[5].isEmpty() ? "-" : p[5].trim());
    }
}
