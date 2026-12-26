package com.skipclient.client.music;

import com.skipclient.client.util.Net;

import java.io.BufferedInputStream;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Muzyka z internetu: radio albo link do pliku MP3. Radio co chwile wtraca w dzwiek tytul piosenki, tu jest wycinany. */
class Stream extends InputStream {
    private static final Pattern LINK = Pattern.compile("https?://[^\\s\"'<>]+");
    private static final Pattern TITLE = Pattern.compile("StreamTitle='(.*?)';");

    private final Track track;
    private final Closeable connection;
    private final InputStream in;
    private final int every;
    private int left;

    private Stream(Track track, Closeable connection, InputStream in, int every) {
        this.track = track;
        this.connection = connection;
        this.every = left = every;
        this.in = in;
    }

    private static int number(String s) {
        try {
            return s == null ? 0 : Math.max(0, Integer.parseInt(s.trim()));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Stare serwery radiowe odpowiadaja "ICY 200 OK" zamiast HTTP. Java tego nie rozumie, wiec rozmawiamy z nimi sami. */
    private static Stream old(Track track, URI u) throws IOException {
        Socket s = new Socket();
        try {
            s.connect(new InetSocketAddress(u.getHost(), u.getPort() < 0 ? 80 : u.getPort()), 6000);
            s.setSoTimeout(10000);
            String path = u.getRawPath() == null || u.getRawPath().isEmpty() ? "/" : u.getRawPath();
            s.getOutputStream().write(("GET " + path + (u.getRawQuery() == null ? "" : "?" + u.getRawQuery()) + " HTTP/1.0\r\nHost: " + u.getAuthority()
                    + "\r\nUser-Agent: " + Net.AGENT + "\r\nIcy-MetaData: 1\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
            InputStream in = new BufferedInputStream(s.getInputStream(), 1 << 15);
            int every = 0;
            String line = line(in);
            if (!line.contains(" 200")) throw new IOException(line);
            while (!(line = line(in)).isEmpty()) if (line.toLowerCase(Locale.ROOT).startsWith("icy-metaint:")) every = number(line.substring(12));
            track.live = true;
            return new Stream(track, s, in, every);
        } catch (IOException e) {
            s.close();
            throw e;
        }
    }

    private static String line(InputStream in) throws IOException {
        StringBuilder b = new StringBuilder();
        for (int c; (c = in.read()) != '\n'; ) {
            if (c < 0 || b.length() > 4000) throw new IOException("Zla odpowiedz serwera");
            if (c != '\r') b.append((char) c);
        }
        return b.toString();
    }

    static Stream open(Track track) throws IOException {
        String address = track.url;
        for (int i = 0; i < 4; i++) {
            HttpURLConnection c = Net.open(address, "Icy-MetaData", "1");
            int code = c.getResponseCode();
            if (code < 0 && address.toLowerCase(Locale.ROOT).startsWith("http://")) {
                c.disconnect();
                return old(track, URI.create(address));
            }
            if (code >= 400) throw new IOException("HTTP " + code);
            String type = String.valueOf(c.getContentType()).toLowerCase(Locale.ROOT), path = address.toLowerCase(Locale.ROOT).replaceAll("[?#].*", "");
            if (type.contains("mpegurl") || type.contains("scpls") || path.matches(".*\\.(m3u8?|pls)")) { // lista z adresem w srodku
                String list = new String(c.getInputStream().readNBytes(100_000), StandardCharsets.UTF_8);
                c.disconnect();
                Matcher m = LINK.matcher(list);
                if (list.contains("#EXT-X-") || !m.find()) throw new IOException("Ten format radia nie jest obslugiwany");
                address = m.group();
                continue;
            }
            if (type.contains("text/") || type.contains("aac") || type.contains("ogg") || type.contains("flac")) throw new IOException("To nie jest MP3 (" + type.split(";")[0] + ")");
            track.live = c.getContentLengthLong() <= 0;
            return new Stream(track, c::disconnect, new BufferedInputStream(c.getInputStream(), 1 << 15), number(c.getHeaderField("icy-metaint")));
        }
        throw new IOException("Lista prowadzi w kolko");
    }

    private void meta() throws IOException {
        int n = in.read() * 16;
        left = every;
        if (n <= 0) return;
        byte[] b = in.readNBytes(n);
        String s;
        try {
            s = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(b)).toString();
        } catch (CharacterCodingException e) {
            s = new String(b, StandardCharsets.ISO_8859_1);
        }
        Matcher m = TITLE.matcher(s);
        if (m.find()) track.nowPlaying(m.group(1).trim());
    }

    @Override
    public int read() throws IOException {
        byte[] one = new byte[1];
        return read(one, 0, 1) < 0 ? -1 : one[0] & 255;
    }

    @Override
    public int read(byte[] b, int off, int len) throws IOException {
        if (every > 0 && left == 0) meta();
        int n = in.read(b, off, every > 0 ? Math.min(len, left) : len);
        if (n > 0 && every > 0) left -= n;
        return n;
    }

    @Override public void close() throws IOException { connection.close(); }
}
