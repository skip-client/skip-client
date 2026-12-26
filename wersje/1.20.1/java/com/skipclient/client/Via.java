package com.skipclient.client;

import com.skipclient.client.util.Files2;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;

import java.lang.reflect.Method;

/**
 * Wchodzenie na serwery w innych wersjach robi mod ViaFabricPlus. Skip Client go nie kopiuje, tylko otwiera jego wybor wersji.
 * Wywolania przez nazwe, wiec bez tego moda wszystko dziala normalnie. Tak stara wersja ma jeszcze zupelnie inne nazwy.
 */
public class Via {
    /** Czy na te wersje gry jest taki mod. */
    public static final boolean EXISTS = true;
    private static final String PAGE = "https://modrinth.com/mod/viafabricplus/versions?g=1.20.1&l=fabric";
    private static String version = "";
    private static long asked = 0;

    public static boolean installed() { return FabricLoader.getInstance().isModLoaded("viafabricplus"); }

    private static Object call(Object on, String name, Object... args) throws Exception {
        for (Method m : on.getClass().getMethods()) if (m.getName().equals(name) && m.getParameterCount() == args.length) return m.invoke(on, args);
        throw new NoSuchMethodException(name);
    }


    /** Wybrana wersja, np. "1.8.x", albo pusty tekst bez moda. */
    public static String version() {
        long now = System.currentTimeMillis();
        if (now - asked > 1000 && installed()) try {
            asked = now;
            version = String.valueOf(call(Class.forName("de.florianmichael.viafabricplus.protocolhack.ProtocolHack").getMethod("getTargetVersion").invoke(null), "getName"));
        } catch (Throwable e) {
            version = "";
        }
        return version;
    }

    public static void open(Screen parent) {
        if (installed()) try {
            call(Class.forName("de.florianmichael.viafabricplus.screen.base.ProtocolSelectionScreen").getField("INSTANCE").get(null), "open", parent);
            return;
        } catch (Throwable e) {
            System.out.println("[Skip Client] ViaFabricPlus: " + e);
        }
        Files2.browse(PAGE);
    }
}
