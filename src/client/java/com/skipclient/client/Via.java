package com.skipclient.client;

import com.skipclient.client.util.Files2;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;

import java.lang.reflect.Method;

/**
 * Wchodzenie na serwery w innych wersjach robi mod ViaFabricPlus. Skip Client go nie kopiuje, tylko otwiera jego wybor wersji.
 * Wywolania przez nazwe, wiec bez tego moda wszystko dziala normalnie.
 */
public class Via {
    /** Czy na te wersje gry jest taki mod. */
    public static final boolean EXISTS = true;
    private static final String PAGE = "https://modrinth.com/mod/viafabricplus/versions?g=1.21.11&l=fabric";
    private static String version = "";
    private static long asked = 0;

    public static boolean installed() { return FabricLoader.getInstance().isModLoaded("viafabricplus"); }

    private static Object call(String name, Object... args) throws Exception {
        Object via = Class.forName("com.viaversion.viafabricplus.ViaFabricPlus").getMethod("getImpl").invoke(null);
        for (Method m : Class.forName("com.viaversion.viafabricplus.api.ViaFabricPlusBase").getMethods()) {
            if (m.getName().equals(name) && m.getParameterCount() == args.length) return m.invoke(via, args);
        }
        throw new NoSuchMethodException(name);
    }

    /** Wybrana wersja, np. "1.8.x", albo pusty tekst bez moda. */
    public static String version() {
        long now = com.skipclient.client.util.Zegar.ms();
        if (now - asked > 1000 && installed()) try {
            asked = now;
            Object v = call("getTargetVersion");
            version = String.valueOf(v.getClass().getMethod("getName").invoke(v));
        } catch (Throwable e) {
            version = "";
        }
        return version;
    }

    public static void open(Screen parent) {
        if (installed()) try {
            call("openProtocolSelectionScreen", parent);
            return;
        } catch (Throwable e) {
            System.out.println("[Skip Client] ViaFabricPlus: " + e);
        }
        Files2.browse(PAGE);
    }
}
