package com.skipclient.client.util;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;

/** Proste zapytania HTTP. Zawsze poza watkiem gry. */
public class Net {
    public static final String AGENT = "SkipClient/" + com.skipclient.client.SkipClientClient.VERSION;

    /** Otwiera adres i idzie za przekierowaniami, takze z http na https. */
    public static HttpURLConnection open(String address, String... headers) throws IOException {
        for (int hop = 0; hop < 6; hop++) {
            URI u = URI.create(address);
            if (u.getScheme() == null || !u.getScheme().equalsIgnoreCase("http") && !u.getScheme().equalsIgnoreCase("https")) throw new IOException("Zly adres");
            HttpURLConnection c = (HttpURLConnection) u.toURL().openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(6000);
            c.setReadTimeout(10000);
            c.setRequestProperty("User-Agent", AGENT);
            for (int i = 0; i + 1 < headers.length; i += 2) c.setRequestProperty(headers[i], headers[i + 1]);
            int code = c.getResponseCode();
            if (code < 300 || code >= 400 || c.getHeaderField("Location") == null) return c;
            address = u.resolve(c.getHeaderField("Location").replace(" ", "%20")).toString();
            c.disconnect();
        }
        throw new IOException("Za duzo przekierowan");
    }

    public static byte[] bytes(String address, int max) throws IOException {
        HttpURLConnection c = open(address);
        try {
            if (c.getResponseCode() >= 400) throw new IOException("HTTP " + c.getResponseCode());
            try (InputStream in = c.getInputStream()) {
                return in.readNBytes(max);
            }
        } finally {
            c.disconnect();
        }
    }

    public static String text(String address) throws IOException { return new String(bytes(address, 4_000_000), StandardCharsets.UTF_8); }

    public record Answer(int code, String body) {}

    public static Answer post(String address, String body, String token) throws IOException { return send("POST", address, body, token, "application/json"); }
    public static Answer post(String address, String body, String token, String type) throws IOException { return send("POST", address, body, token, type); }
    public static Answer get(String address, String token) throws IOException { return send("GET", address, null, token, null); }

    private static Answer send(String method, String address, String body, String token, String type) throws IOException {
        HttpURLConnection c = (HttpURLConnection) URI.create(address).toURL().openConnection();
        try {
            c.setConnectTimeout(6000);
            c.setReadTimeout(10000);
            c.setRequestMethod(method);
            c.setDoOutput(body != null);
            c.setRequestProperty("User-Agent", AGENT);
            c.setRequestProperty("Accept", "application/json");
            if (type != null) c.setRequestProperty("Content-Type", type);
            if (token != null) c.setRequestProperty("Authorization", "Bearer " + token);
            if (body != null) c.getOutputStream().write(body.getBytes(StandardCharsets.UTF_8));
            int code = c.getResponseCode();
            try (InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream()) {
                return new Answer(code, in == null ? "" : new String(in.readNBytes(4_000_000), StandardCharsets.UTF_8));
            }
        } finally {
            c.disconnect();
        }
    }
}
