package com.skipclient.client.util;

import net.fabricmc.loader.api.FabricLoader;

import java.io.File;
import java.util.Locale;

/** Foldery klienta: .minecraft/skip-client/... */
public class Files2 {
    public static File dir(String name) {
        File f = new File(new File(FabricLoader.getInstance().getGameDir().toFile(), "skip-client"), name);
        f.mkdirs();
        return f;
    }

    /** Otwiera adres w przegladarce albo w aplikacji Spotify. Wolane tylko z adresami, ktore sami zlozylismy. */
    public static void browse(String url) {
        try {
            String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
            if (os.contains("win")) new ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", url).start();
            else new ProcessBuilder(os.contains("mac") ? "open" : "xdg-open", url).start();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void open(File dir) {
        try {
            String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
            String cmd = os.contains("win") ? "explorer" : os.contains("mac") ? "open" : "xdg-open";
            new ProcessBuilder(cmd, dir.getAbsolutePath()).start();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
