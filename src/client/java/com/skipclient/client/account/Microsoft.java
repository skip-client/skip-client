package com.skipclient.client.account;

import com.skipclient.client.util.Files2;
import com.skipclient.client.util.Json;
import com.skipclient.client.util.Net;
import net.minecraft.client.Minecraft;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Logowanie kontem Microsoft. Haslo wpisujesz tylko na stronie Microsoftu w swojej przegladarce, Skip Client dostaje jednorazowy kod.
 * Potrzebny jest wlasny numer aplikacji w pliku microsoft.txt (README, "Logowanie Microsoft").
 */
public final class Microsoft {
    /** Blad z gotowym tekstem dla gracza. */
    private static class Told extends IOException {
        Told(String key) { super(key); }
    }

    static String login = "https://login.microsoftonline.com/consumers/oauth2/v2.0", xbox = "https://user.auth.xboxlive.com", xsts = "https://xsts.auth.xboxlive.com", mc = "https://api.minecraftservices.com";
    static String clientId = null;
    private static volatile ServerSocket waiting;
    private static volatile Thread worker;

    private Microsoft() {}

    public static boolean busy() { return worker != null; }

    /** Pusty tekst, dopoki nikt nie wpisal numeru aplikacji. */
    private static String clientId() {
        if (clientId == null) {
            try (InputStream in = Microsoft.class.getResourceAsStream("/assets/skip-client/microsoft.txt"); BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                clientId = r.lines().map(String::trim).filter(l -> l.matches("[0-9a-fA-F-]{36}")).findFirst().orElse("");
            } catch (Exception e) {
                clientId = "";
            }
        }
        return clientId;
    }

    public static boolean available() { return !clientId().isEmpty(); }

    public static synchronized void login() {
        if (worker != null) return;
        if (!available()) {
            Accounts.note = "Microsoft sign-in is not turned on yet";
            return;
        }
        Accounts.note = "Sign in with Microsoft in your browser...";
        Thread t = new Thread(Microsoft::run, "skip-microsoft");
        t.setDaemon(true);
        worker = t;
        t.start();
    }

    public static synchronized void cancel() {
        ServerSocket s = waiting;
        worker = null;
        Accounts.note = "";
        try {
            if (s != null) s.close();
        } catch (IOException ignored) {
        }
    }

    private static String random(int bytes) {
        byte[] b = new byte[bytes];
        new SecureRandom().nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    private static String form(String... p) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < p.length; i += 2) b.append(i == 0 ? "" : "&").append(p[i]).append('=').append(URLEncoder.encode(p[i + 1], StandardCharsets.UTF_8));
        return b.toString();
    }

    private static void run() {
        Thread me = Thread.currentThread();
        try (ServerSocket s = new ServerSocket(0, 4, InetAddress.getLoopbackAddress())) {
            waiting = s;
            String verifier = random(48), state = random(24), back = "http://localhost:" + s.getLocalPort();
            String challenge = Base64.getUrlEncoder().withoutPadding().encodeToString(MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII)));
            Files2.browse(login + "/authorize?" + form("client_id", clientId(), "response_type", "code", "redirect_uri", back, "scope", "XboxLive.signin", "state", state,
                    "code_challenge", challenge, "code_challenge_method", "S256", "prompt", "select_account"));
            String code = code(s, state);
            if (worker != me) return;
            Accounts.note = "Checking your account...";

            Net.Answer a = Net.post(login + "/token", form("client_id", clientId(), "grant_type", "authorization_code", "code", code, "redirect_uri", back, "code_verifier", verifier, "scope", "XboxLive.signin"),
                    null, "application/x-www-form-urlencoded");
            if (a.code() != 200) throw new IOException("Microsoft " + a.code() + " " + Json.str(object(a.body()), "error"));
            String token = Json.str(object(a.body()), "access_token");

            a = Net.post(xbox + "/user/authenticate", "{\"Properties\":{\"AuthMethod\":\"RPS\",\"SiteName\":\"user.auth.xboxlive.com\",\"RpsTicket\":" + Json.quote("d=" + token)
                    + "},\"RelyingParty\":\"http://auth.xboxlive.com\",\"TokenType\":\"JWT\"}", null);
            if (a.code() != 200) throw new IOException("Xbox " + a.code());
            a = Net.post(xsts + "/xsts/authorize", "{\"Properties\":{\"SandboxId\":\"RETAIL\",\"UserTokens\":[" + Json.quote(Json.str(object(a.body()), "Token"))
                    + "]},\"RelyingParty\":\"rp://api.minecraftservices.com/\",\"TokenType\":\"JWT\"}", null);
            if (a.code() == 401) {
                String why = String.format("%.0f", object(a.body()).get("XErr") instanceof Double d ? d : 0);
                throw new Told(why.equals("2148916233") ? "This account has no Xbox profile yet, sign in once on minecraft.net" : why.equals("2148916238") ? "This account belongs to a child, a parent has to add it to a family" : "Xbox did not let this account in");
            }
            if (a.code() != 200) throw new IOException("XSTS " + a.code());
            Map<String, Object> x = object(a.body());
            String hash = x.get("DisplayClaims") instanceof Map<?, ?> d && d.get("xui") instanceof List<?> l && !l.isEmpty() ? Json.str(l.get(0), "uhs") : "";

            a = Net.post(mc + "/authentication/login_with_xbox", "{\"identityToken\":" + Json.quote("XBL3.0 x=" + hash + ";" + Json.str(x, "Token")) + "}", null);
            if (a.code() == 403) throw new Told("Mojang has not approved this app yet");
            if (a.code() != 200) throw new IOException("Minecraft " + a.code());
            Map<String, Object> m = object(a.body());
            String play = Json.str(m, "access_token");
            long until = com.skipclient.client.util.Zegar.ms() + (long) ((m.get("expires_in") instanceof Double d ? d : 3600) * 1000) - 60_000;

            a = Net.get(mc + "/minecraft/profile", play);
            if (a.code() == 404) throw new Told("This account does not own Minecraft Java");
            if (a.code() != 200) throw new IOException("Minecraft profile " + a.code());
            Map<String, Object> p = object(a.body());
            UUID id = UUID.fromString(Json.str(p, "id").replaceFirst("(\\w{8})(\\w{4})(\\w{4})(\\w{4})(\\w{12})", "$1-$2-$3-$4-$5"));
            String name = Json.str(p, "name");
            if (worker == me) Minecraft.getInstance().execute(() -> {
                Accounts.note = "";
                Accounts.signedIn(name, id, play, until);
            });
        } catch (Exception e) {
            if (worker == me) {
                Accounts.note = e instanceof Told ? e.getMessage() : "Sign-in failed, try again";
                System.out.println("[Skip Client] Logowanie: " + e); // bez tokenow: w wyjatkach sa tylko kody odpowiedzi
            }
        } finally {
            synchronized (Microsoft.class) {
                if (worker == me) worker = null;
            }
        }
    }

    private static Map<String, Object> object(String body) {
        try {
            return Json.object(body);
        } catch (IllegalArgumentException e) {
            return Map.of();
        }
    }

    /** Czeka, az przegladarka wroci na http://localhost z kodem. Obce wejscia (zly state) sa pomijane. */
    private static String code(ServerSocket server, String state) throws IOException {
        long end = com.skipclient.client.util.Zegar.ms() + 300_000;
        while (true) {
            server.setSoTimeout((int) Math.max(1, end - com.skipclient.client.util.Zegar.ms()));
            try (Socket c = server.accept()) {
                c.setSoTimeout(4000);
                BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.US_ASCII));
                String line = r.readLine();
                for (String h = line; h != null && !h.isEmpty(); ) h = r.readLine();
                String[] p = line == null ? new String[0] : line.split(" ");
                Map<String, String> q = new HashMap<>();
                int from = p.length > 1 ? p[1].indexOf('?') : -1;
                if (from >= 0) for (String kv : p[1].substring(from + 1).split("&")) {
                    int i = kv.indexOf('=');
                    if (i > 0) q.put(kv.substring(0, i), URLDecoder.decode(kv.substring(i + 1), StandardCharsets.UTF_8));
                }
                boolean ours = state.equals(q.get("state"));
                byte[] page = ("<!DOCTYPE html><meta charset=utf-8><title>Skip Client</title><body style='margin:0;height:100vh;display:grid;place-items:center;background:#1b1440;color:#fff3e2;font:600 24px system-ui'>"
                        + (ours && q.containsKey("code") ? "Gotowe, wróć do gry. / Done, go back to the game." : "Nie udało się. / That did not work.")).getBytes(StandardCharsets.UTF_8);
                c.getOutputStream().write(("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nCache-Control: no-store\r\nConnection: close\r\nContent-Length: " + page.length + "\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
                c.getOutputStream().write(page);
                c.getOutputStream().flush();
                if (!ours) continue;
                if (q.containsKey("code")) return q.get("code");
                throw new Told("access_denied".equals(q.get("error")) ? "Sign-in cancelled" : "Sign-in failed, try again");
            } catch (SocketTimeoutException e) {
                if (com.skipclient.client.util.Zegar.ms() >= end) throw new Told("No answer from the browser, try again");
            }
        }
    }
}
