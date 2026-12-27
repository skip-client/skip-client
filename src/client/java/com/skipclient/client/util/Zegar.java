package com.skipclient.client.util;

/** Zegar do krecenia filmu: czas idzie klatka po klatce, a nie tak szybko, jak nadaza serwer. */
public class Zegar {
    public static long film = -1;
    private static long MS, NS;
    public static void start() { MS = System.currentTimeMillis(); NS = System.nanoTime(); film = 0; }
    public static long ms() { return film < 0 ? System.currentTimeMillis() : MS + film / 1_000_000; }
    public static long ns() { return film < 0 ? System.nanoTime() : NS + film; }
}
