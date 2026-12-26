package com.skipclient.client;

import com.skipclient.client.gui.MainMenuScreen;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Umowa ze Skip Launcherem, dwa male pliki w folderze skip-client:
 * wejdz.txt (launcher -> gra): adres serwera i czas klikniecia, czytany raz po starcie,
 * czas.txt (gra -> launcher): ile sekund w sumie grasz i ostatni serwer.
 */
public class LauncherLink {
    private static final long FRESH = 20 * 60_000L;
    private static boolean checked = false;
    private static double seconds = 0;
    private static long last = 0, saved = 0;

    private static Path file(String name) { return FabricLoader.getInstance().getGameDir().resolve("skip-client").resolve(name); }

    static void start() {
        last = saved = System.nanoTime();
        try {
            for (String l : Files.readAllLines(file("czas.txt"))) if (l.startsWith("sekundy=")) seconds = Long.parseLong(l.substring(8).trim());
        } catch (IOException | NumberFormatException ignored) {
        }
    }

    static void tick(Minecraft mc) {
        long now = System.nanoTime();
        double d = (now - last) / 1e9;
        last = now;
        if (d < 60) seconds += d; // dluzsza przerwa to uspiony komputer
        if (now - saved > 60_000_000_000L) save();
        if (!checked && mc.getOverlay() == null && (mc.screen instanceof TitleScreen || mc.screen instanceof MainMenuScreen)) {
            checked = true;
            join(mc);
        }
    }

    static void save() {
        saved = System.nanoTime();
        try {
            Files.createDirectories(file("czas.txt").getParent());
            Files.write(file("czas.txt"), List.of("sekundy=" + (long) seconds, "serwer=" + Config.lastServer()));
        } catch (IOException e) {
            System.out.println("[Skip Client] czas.txt: " + e);
        }
    }

    /** Wchodzi na serwer wybrany w launcherze. Karteczka znika od razu, wiec nastepne odpalenie jest juz zwykle. */
    public static boolean join(Minecraft mc) {
        try {
            Path f = file("wejdz.txt");
            if (!Files.exists(f)) return false;
            List<String> l = Files.readAllLines(f);
            Files.delete(f);
            String address = l.get(0).trim();
            if (Math.abs(System.currentTimeMillis() - Long.parseLong(l.get(1).trim())) > FRESH) return false;
            if (address.isEmpty() || address.length() > 210 || address.chars().anyMatch(c -> c <= ' ')) return false;
            ConnectScreen.startConnecting(mc.screen, mc, ServerAddress.parseString(address), new ServerData(address, address, ServerData.Type.OTHER), false, null);
            return true;
        } catch (IOException | RuntimeException e) {
            System.out.println("[Skip Client] wejdz.txt: " + e);
            return false;
        }
    }
}
