package com.skipclient.client;

/** Dwa kolory przewodnie, z ktorych korzysta GUI, HUD i kosmetyki. */
public class Theme {
    public static final String[] NAMES = {"Aurora", "Ocean", "Sunset", "Sakura", "Toxic", "Blood", "Gold", "Ice",
            "Mint", "Lava", "Candy", "Midnight", "Lagoon", "Rose", "Mono", "Chroma"};
    private static final int[][] C = {
            {0x7C5CFF, 0x22D3EE}, {0x2F80FF, 0x00E0C6}, {0xFF5F6D, 0xFFB347}, {0xFF6FB5, 0xB38BFF}, {0x3DDC84, 0xC6FF3D},
            {0xFF2D55, 0x8E1CFF}, {0xFFB800, 0xFF6A00}, {0xB8E8FF, 0x5B8CFF},
            {0x5EF2C1, 0x2FA8FF}, {0xFF3B1F, 0xFFC400}, {0xFF7AD9, 0x7ADFFF}, {0x3D4CFF, 0x9A3DFF}, {0x00E5A8, 0x0077FF}, {0xFF4D8D, 0xFFB3C7}, {0xF2F2F7, 0x8C8CA0}, {0, 0}};
    public static int index = 0;
    /** Wlasne kolory z modulu Custom Theme, -1 = zwykly motyw. */
    public static int customA = -1, customB = -1;

    public static int a() { return customA >= 0 ? customA : a(index); }
    public static int b() { return customB >= 0 ? customB : b(index); }
    public static int a(int i) { return i == C.length - 1 ? hsv(time(), 0.62f, 1f) : C[i][0]; }
    public static int b(int i) { return i == C.length - 1 ? hsv(time() + 0.28f, 0.62f, 1f) : C[i][1]; }

    /** Kolor miedzy a i b, t w zakresie 0..1. */
    public static int mix(float t) { return lerp(a(), b(), t); }

    private static float time() { return (com.skipclient.client.util.Zegar.ms() % 9000L) / 9000f; }

    public static int lerp(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int r = (int) (((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t);
        int g = (int) (((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t);
        int l = (int) ((a & 255) + ((b & 255) - (a & 255)) * t);
        return (r << 16) | (g << 8) | l;
    }

    public static int hsv(float h, float s, float v) {
        h = (h - (float) Math.floor(h)) * 6f;
        int i = (int) h;
        float f = h - i, p = v * (1 - s), q = v * (1 - s * f), t = v * (1 - s * (1 - f));
        float r = i == 0 || i == 5 ? v : i == 1 ? q : i == 4 ? t : p;
        float g = i == 1 || i == 2 ? v : i == 0 ? t : i == 3 ? q : p;
        float b = i == 3 || i == 4 ? v : i == 2 ? t : i == 5 ? q : p;
        return ((int) (r * 255) << 16) | ((int) (g * 255) << 8) | (int) (b * 255);
    }
}
