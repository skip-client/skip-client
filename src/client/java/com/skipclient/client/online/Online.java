package com.skipclient.client.online;

import com.skipclient.client.cosmetic.Look;
import com.skipclient.client.module.Module;
import com.skipclient.client.module.Setting;
import com.skipclient.client.util.Json;
import com.skipclient.client.util.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.ProfileKeyPair;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.Signature;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Pokazuje kosmetyki i ikone innych graczy ze Skip Client. Wysyla nick, numer konta i wyglad na serwer z folderu "server",
 * nigdy haslo, token gry ani adres serwera, na ktorym grasz.
 */
public class Online extends Module {
    public enum State { OFF, NO_SERVER, CONNECTING, OK, NO_ACCOUNT, ERROR }

    /** Dowod, ze to Twoje konto: klucz, ktory gra dostaje od Mojangu do podpisywania czatu. */
    public interface Account {
        String id();
        String name();
        long expires();
        byte[] key();
        byte[] mojangSignature();
        byte[] sign(byte[] data) throws Exception;
    }

    private record Friend(String name, String raw, Look look) {}

    private static final Minecraft MC = Minecraft.getInstance();
    private static final long EVERY = 30_000;
    private static final Map<UUID, Friend> FRIENDS = new ConcurrentHashMap<>();
    /** Na serwerach offline gracz ma inny numer niz u Mojangu, wtedy szukamy po nicku. */
    private static final Map<String, UUID> BY_NAME = new ConcurrentHashMap<>();
    private static Online self;
    static volatile State state = State.OFF;
    static volatile String error = "";

    private final Setting.Bool others = add(new Setting.Bool("Show Others Cosmetics", true));
    private final Setting.Slider distance = add(new Setting.Slider("Max Distance", 8, 128, 8, 64, " blocks"));
    private final Setting.Bool above = add(new Setting.Bool("Icon Above Head", true));
    private final Setting.Bool tab = add(new Setting.Bool("Icon In Tab List", true));
    private final Setting.Text server = add(new Setting.Text("Own Server", ""));

    private volatile Thread worker;
    private final Object bell = new Object();
    private volatile String wanted = "";
    private String builtIn = null;
    private int ticks = 0;

    public Online() {
        super("Skip Online", Category.COSMETIC, "Widzisz kosmetyki i ikonę innych graczy ze Skip Client, a oni Twoje");
        listed = false;
        self = this;
        add(new Setting.Action("Reconnect", this::restart));
    }

    // ---------- dla reszty klienta ----------

    public static State state() { return state; }
    public static String error() { return error; }
    public static int count() { return FRIENDS.size() + (state == State.OK ? 1 : 0); }
    public static boolean aboveHead() { return self != null && self.isEnabled() && self.above.value; }
    public static boolean inTab() { return self != null && self.isEnabled() && self.tab.value; }

    private static Friend friend(UUID id, String name) {
        if (id == null || self == null || !self.isEnabled()) return null;
        Friend f = FRIENDS.get(id);
        if (f == null && id.version() != 4 && name != null) {
            UUID real = BY_NAME.get(name.toLowerCase(Locale.ROOT));
            f = real == null ? null : FRIENDS.get(real);
        }
        return f;
    }

    /** Wyglad innego gracza albo null, gdy nie gra na Skip Client. */
    public static Look look(UUID id, String name) {
        Friend f = friend(id, name);
        return f == null ? null : f.look;
    }

    public static boolean shows(AbstractClientPlayer p) {
        double d = self == null ? 0 : self.distance.value;
        return self != null && self.isEnabled() && self.others.value && !p.isInvisible() && p.distanceToSqr(MC.player) < d * d;
    }

    /** Inne konto w grze to inny dowod dla serwera, wiec logujemy sie od nowa. */
    public static void accountChanged() { if (self != null && self.isEnabled()) self.restart(); }

    // ---------- petla ----------

    /** Adres z ustawien albo wpisany na stale w pliku online.txt. */
    String address() {
        String s = server.value.trim();
        if (s.isEmpty()) {
            if (builtIn == null) builtIn = readBuiltIn();
            s = builtIn;
        }
        if (s.isEmpty()) return "";
        if (!s.contains("://")) s = "https://" + s;
        s = s.replaceAll("/+$", "");
        // bez szyfrowania tylko na wlasnym komputerze, do testow
        return s.startsWith("https://") || s.matches("http://(localhost|127\\.0\\.0\\.1)(:\\d+)?") ? s : "";
    }

    private static String readBuiltIn() {
        try (InputStream in = Online.class.getResourceAsStream("/assets/skip-client/online.txt"); BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            return r.lines().map(String::trim).filter(l -> !l.isEmpty() && !l.startsWith("#")).findFirst().orElse("");
        } catch (Exception e) {
            return "";
        }
    }

    @Override protected void onEnable() { restart(); }

    @Override
    protected void onDisable() {
        stop();
        state = State.OFF;
    }

    private synchronized void restart() {
        stop();
        if (!isEnabled()) return;
        wanted = Look.MINE.encode();
        String address = address();
        state = address.isEmpty() ? State.NO_SERVER : State.CONNECTING;
        if (address.isEmpty()) return;
        worker = new Thread(() -> loop(address), "skip-online");
        worker.setDaemon(true);
        worker.start();
    }

    private synchronized void stop() {
        Thread t = worker;
        worker = null;
        if (t != null) t.interrupt();
        FRIENDS.clear();
        BY_NAME.clear();
    }

    @Override
    public void onTick() {
        Look.trails();
        if (ticks++ % 40 != 0) return;
        String now = Look.MINE.encode();
        if (now.equals(wanted)) return;
        wanted = now;
        synchronized (bell) {
            bell.notifyAll(); // zmiana stroju leci od razu, nie po 30 sekundach
        }
    }

    /** Wolane tez przy wyjsciu z gry. */
    @Override
    public void onSettingChanged() {
        if (isEnabled() && !address().equals(connected)) restart();
    }

    private volatile String connected = "";

    private boolean alive() { return Thread.currentThread() == worker; }

    private void loop(String address) {
        connected = address;
        String token = null, since = "", sent = null;
        long wait = 0;
        while (alive()) {
            try {
                if (token == null) {
                    Account me = account();
                    if (me == null) {
                        state = State.NO_ACCOUNT;
                        return;
                    }
                    token = login(address, me);
                    sent = null;
                }
                String look = wanted;
                Net.Answer a = Net.post(address + "/sync", "{\"since\":" + Json.quote(since) + (look.equals(sent) ? "" : ",\"look\":" + Json.quote(look)) + "}", token);
                if (!alive()) return;
                if (a.code() == 401) {
                    token = null;
                    continue;
                }
                if (a.code() == 200) {
                    since = receive(a.body());
                    sent = look;
                    state = State.OK;
                    error = "";
                    wait = EVERY;
                } else if (a.code() == 429) wait = 3000;
                else throw new IOException(Json.str(Json.object(a.body()), "error") + " " + a.code());
                long end = System.currentTimeMillis() + wait;
                synchronized (bell) {
                    while (alive() && System.currentTimeMillis() < end && (a.code() != 200 || wanted.equals(sent))) bell.wait(Math.max(1, end - System.currentTimeMillis()));
                }
                if (a.code() == 200 && wait == EVERY && !wanted.equals(sent)) Thread.sleep(2000); // suwak przesuwany w menu nie robi setki zapytan
            } catch (InterruptedException e) {
                break;
            } catch (Exception e) {
                if (!alive()) break;
                state = State.ERROR;
                error = e.getMessage() == null ? e.toString() : e.getMessage();
                try {
                    Thread.sleep(wait = Math.min(120_000, Math.max(8000, wait * 2)));
                } catch (InterruptedException x) {
                    break;
                }
            }
        }
        if (token != null) try {
            Net.post(address + "/leave", "{}", token);
        } catch (Exception ignored) {
        }
    }

    static Account testAccount = null;

    private static Account account() throws Exception {
        if (testAccount != null) return testAccount;
        ProfileKeyPair k = MC.getProfileKeyPairManager().prepareKeyPair().get(30, TimeUnit.SECONDS).orElse(null);
        if (k == null || MC.getUser().getProfileId() == null) return null;
        var data = k.publicKey().data();
        return new Account() {
            @Override public String id() { return MC.getUser().getProfileId().toString(); }
            @Override public String name() { return MC.getUser().getName(); }
            @Override public long expires() { return data.expiresAt().toEpochMilli(); }
            @Override public byte[] key() { return data.key().getEncoded(); }
            @Override public byte[] mojangSignature() { return data.keySignature(); }

            @Override
            public byte[] sign(byte[] bytes) throws Exception {
                Signature s = Signature.getInstance("SHA256withRSA");
                s.initSign(k.privateKey());
                s.update(bytes);
                return s.sign();
            }
        };
    }

    private static String login(String address, Account me) throws Exception {
        String nonce = Json.str(Json.object(Net.text(address + "/nonce")), "nonce"), host = URI.create(address).getAuthority();
        Base64.Encoder b = Base64.getEncoder();
        String body = "{\"id\":" + Json.quote(me.id()) + ",\"name\":" + Json.quote(me.name()) + ",\"expires\":" + me.expires() + ",\"key\":\"" + b.encodeToString(me.key())
                + "\",\"mojang\":\"" + b.encodeToString(me.mojangSignature()) + "\",\"nonce\":" + Json.quote(nonce)
                + ",\"sign\":\"" + b.encodeToString(me.sign(("skip-client login\n" + host + "\n" + nonce).getBytes(StandardCharsets.UTF_8))) + "\"}";
        Net.Answer a = Net.post(address + "/login", body, null);
        if (a.code() != 200) throw new IOException(Json.str(Json.object(a.body()), "error") + " " + a.code());
        return Json.str(Json.object(a.body()), "token");
    }

    private static String receive(String body) {
        Map<String, Object> o = Json.object(body);
        if (!(o.get("players") instanceof List<?> list)) throw new IllegalArgumentException("Nieznana odpowiedz");
        Map<UUID, Friend> now = new HashMap<>(Boolean.TRUE.equals(o.get("full")) ? Map.of() : FRIENDS);
        for (Object p : list) {
            UUID id;
            try {
                id = UUID.fromString(Json.str(p, "id"));
            } catch (IllegalArgumentException e) {
                continue;
            }
            if (!Json.str(p, "off").isEmpty()) {
                now.remove(id);
                continue;
            }
            String raw = Json.str(p, "look"), name = Json.str(p, "name");
            Friend old = now.get(id);
            if (raw.length() < 3000) now.put(id, new Friend(name, raw, old != null && old.raw.equals(raw) ? old.look : Look.decode(raw)));
        }
        FRIENDS.keySet().retainAll(now.keySet());
        FRIENDS.putAll(now);
        BY_NAME.clear();
        FRIENDS.forEach((id, f) -> { if (!f.name.isEmpty()) BY_NAME.put(f.name.toLowerCase(Locale.ROOT), id); });
        return Json.str(o, "since");
    }
}
