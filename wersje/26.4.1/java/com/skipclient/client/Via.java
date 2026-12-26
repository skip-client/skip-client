package com.skipclient.client;

import com.skipclient.client.util.Files2;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;

import java.lang.reflect.Method;

/**
 * Wchodzenie na serwery w innych wersjach robi mod ViaFabricPlus. Skip Client go nie kopiuje, tylko otwiera jego wybor wersji.
 * Wywolania przez nazwe, wiec bez tego moda wszystko dziala normalnie. Na 26.4.1 ma inne nazwy niz na 1.21.11.
 */
public class Via {
    /** Czy na te wersje gry jest taki mod. */
    public static final boolean EXISTS = true;
    private static final String PAGE = "https://modrinth.com/mod/viafabricplus/versions?g=26.4.1&l=fabric";
    private static String version = "";
    private static long asked = 0;

    public static boolean installed() { return FabricLoader.getInstance().isModLoaded("viafabricplus"); }

    private static Object call(Object on, String name, Object... args) throws Exception {
        for (Method m : on.getClass().getMethods()) if (m.getName().equals(name) && m.getParameterCount() == args.length) return m.invoke(on, args);
        throw new NoSuchMethodException(name);
    }

    private static Object part(String name) throws Exception { return call(Class.forName("com.viaversion.viafabricplus.ViaFabricPlusImpl").getMethod("impl").invoke(null), name); }


    /** Wybrana wersja, np. "1.8.x", albo pusty tekst bez moda. */
    public static String version() {
        long now = System.currentTimeMillis();
        if (now - asked > 1000 && installed()) try {
            asked = now;
            version = String.valueOf(call(call(part("protocolTranslation"), "targetVersion"), "getName"));
        } catch (Throwable e) {
            version = "";
        }
        return version;
    }

    public static void open(Screen parent) {
        if (installed()) try {
            call(part("screens"), "openViaFabricPlusScreen", parent);
            return;
        } catch (Throwable e) {
            System.out.println("[Skip Client] ViaFabricPlus: " + e);
        }
        Files2.browse(PAGE);
    }
}
